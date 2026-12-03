package com.mego.ai.repository;



import com.mego.ai.client.*;
import com.mego.ai.service.*;
import com.mego.ai.entity.*;
import com.mego.ai.dto.*;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.*;

/**
 * DAO thao tác trực tiếp với bảng `hotel_vector_chunks` trên PostgreSQL + pgvector.
 * Sử dụng toán tử khoảng cách Cosine `<=>` của pgvector (`1 - (embedding <=> CAST(? AS vector))`).
 * Tự động hỗ trợ fallback Cosine Similarity trên bộ nhớ khi chạy unit/integration test với H2.
 */
@Repository
@RequiredArgsConstructor
@Slf4j
public class PgHotelVectorDao {

    private final JdbcTemplate jdbcTemplate;
    private final GeminiEmbeddingClient embeddingClient;

    /**
     * Khởi tạo extension pgvector, bảng hotel_vector_chunks và chỉ mục tìm kiếm nhanh HNSW nếu chưa tồn tại.
     */
    @PostConstruct
    public void ensurePgVectorSchema() {
        try {
            jdbcTemplate.execute("CREATE EXTENSION IF NOT EXISTS vector");
            jdbcTemplate.execute("""
                    CREATE TABLE IF NOT EXISTS hotel_vector_chunks (
                        id BIGSERIAL PRIMARY KEY,
                        hotel_id BIGINT NOT NULL,
                        chunk_type VARCHAR(64) NOT NULL,
                        content_hash VARCHAR(64) NOT NULL,
                        content_text TEXT NOT NULL,
                        embedding vector(768) NOT NULL,
                        hotel_name VARCHAR(255),
                        hotel_slug VARCHAR(255),
                        city VARCHAR(120),
                        star_rating INT DEFAULT 5,
                        min_price NUMERIC(15, 2),
                        updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                        CONSTRAINT uq_hotel_chunk_type UNIQUE (hotel_id, chunk_type)
                    )
                    """);
            jdbcTemplate.execute("CREATE INDEX IF NOT EXISTS idx_hotel_vector_chunks_hotel_id ON hotel_vector_chunks(hotel_id)");
            jdbcTemplate.execute("CREATE INDEX IF NOT EXISTS idx_hotel_vector_chunks_embedding_hnsw ON hotel_vector_chunks USING hnsw (embedding vector_cosine_ops)");
        } catch (Exception ex) {
            log.debug("[PgHotelVectorDao] Bỏ qua khởi tạo DDL pgvector (môi trường H2 test hoặc đã khởi tạo): {}", ex.getMessage());
        }
    }

    public record VectorChunkSearchResult(
            Long hotelId,
            String chunkType,
            String contentText,
            String hotelName,
            String hotelSlug,
            String city,
            int starRating,
            BigDecimal minPrice,
            double similarity
    ) {}

    /**
     * Đếm tổng số dòng vector chunk khách sạn hiện có trong bảng hotel_vector_chunks.
     */
    public long count() {
        try {
            Long cnt = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM hotel_vector_chunks", Long.class);
            return cnt != null ? cnt : 0L;
        } catch (Exception ex) {
            return 0L;
        }
    }

    /**
     * Truy vấn mã băm SHA-256 hiện tại của một chunk khách sạn để kiểm tra nội dung có bị thay đổi hay không.
     */
    public Optional<String> findContentHash(Long hotelId, String chunkType) {
        try {
            List<String> list = jdbcTemplate.query(
                    "SELECT content_hash FROM hotel_vector_chunks WHERE hotel_id = ? AND chunk_type = ?",
                    (rs, rowNum) -> rs.getString("content_hash"),
                    hotelId, chunkType
            );
            return list.stream().findFirst();
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    /**
     * Thêm mới hoặc cập nhật (UPSERT) một vector chunk 768 chiều của khách sạn vào PostgreSQL pgvector (có fallback H2).
     */
    public void upsertChunk(
            HotelChunkBuilder.HotelChunkPayload payload,
            List<Double> vector
    ) {
        String vectorLiteral = embeddingClient.formatVectorLiteral(vector);
        try {
            jdbcTemplate.update("""
                    INSERT INTO hotel_vector_chunks (
                        hotel_id, chunk_type, content_hash, content_text,
                        embedding, hotel_name, hotel_slug, city, star_rating, min_price, updated_at
                    ) VALUES (?, ?, ?, ?, CAST(? AS vector), ?, ?, ?, ?, ?, NOW())
                    ON CONFLICT (hotel_id, chunk_type) DO UPDATE SET
                        content_hash = EXCLUDED.content_hash,
                        content_text = EXCLUDED.content_text,
                        embedding = EXCLUDED.embedding,
                        hotel_name = EXCLUDED.hotel_name,
                        hotel_slug = EXCLUDED.hotel_slug,
                        city = EXCLUDED.city,
                        star_rating = EXCLUDED.star_rating,
                        min_price = EXCLUDED.min_price,
                        updated_at = NOW()
                    """,
                    payload.hotelId(),
                    payload.chunkType(),
                    payload.contentHash(),
                    payload.contentText(),
                    vectorLiteral,
                    payload.hotelName(),
                    payload.hotelSlug(),
                    payload.city(),
                    payload.starRating(),
                    payload.minPrice()
            );
        } catch (Exception pgEx) {
            // Fallback cho môi trường test H2 (không có kiểu `vector` và cú pháp ON CONFLICT của Postgres)
            int updated = jdbcTemplate.update("""
                    UPDATE hotel_vector_chunks
                    SET content_hash = ?, content_text = ?, embedding = ?,
                        hotel_name = ?, hotel_slug = ?, city = ?, star_rating = ?, min_price = ?, updated_at = CURRENT_TIMESTAMP
                    WHERE hotel_id = ? AND chunk_type = ?
                    """,
                    payload.contentHash(),
                    payload.contentText(),
                    vectorLiteral,
                    payload.hotelName(),
                    payload.hotelSlug(),
                    payload.city(),
                    payload.starRating(),
                    payload.minPrice(),
                    payload.hotelId(),
                    payload.chunkType()
            );
            if (updated == 0) {
                jdbcTemplate.update("""
                        INSERT INTO hotel_vector_chunks (
                            hotel_id, chunk_type, content_hash, content_text,
                            embedding, hotel_name, hotel_slug, city, star_rating, min_price, updated_at
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                        """,
                        payload.hotelId(),
                        payload.chunkType(),
                        payload.contentHash(),
                        payload.contentText(),
                        vectorLiteral,
                        payload.hotelName(),
                        payload.hotelSlug(),
                        payload.city(),
                        payload.starRating(),
                        payload.minPrice()
                );
            }
        }
    }

    /**
     * Xóa toàn bộ các vector chunk thuộc về một khách sạn theo hotelId.
     */
    public void deleteByHotelId(Long hotelId) {
        if (hotelId == null) return;
        jdbcTemplate.update("DELETE FROM hotel_vector_chunks WHERE hotel_id = ?", hotelId);
    }

    /**
     * Lấy danh sách ánh xạ (hotelId -> hotelSlug) của tất cả khách sạn đang lưu trong pgvector để đối chiếu đồng bộ.
     */
    public Map<Long, String> findHotelSlugMap() {
        try {
            Map<Long, String> map = new LinkedHashMap<>();
            jdbcTemplate.query(
                    "SELECT DISTINCT hotel_id, hotel_slug FROM hotel_vector_chunks",
                    rs -> {
                        map.put(rs.getLong("hotel_id"), rs.getString("hotel_slug"));
                    }
            );
            return map;
        } catch (Exception ex) {
            return Map.of();
        }
    }

    /**
     * Dọn dẹp các vector chunk của những khách sạn cũ không còn nằm trong danh sách khách sạn đang hoạt động trên Core.
     */
    public int deleteStaleHotelsNotIn(Set<Long> activeHotelIds) {
        if (activeHotelIds == null || activeHotelIds.isEmpty()) {
            return 0;
        }
        try {
            Map<Long, String> existing = findHotelSlugMap();
            int deleted = 0;
            for (Long id : existing.keySet()) {
                if (!activeHotelIds.contains(id)) {
                    deleteByHotelId(id);
                    deleted++;
                }
            }
            return deleted;
        } catch (Exception ex) {
            return 0;
        }
    }

    /**
     * Tìm kiếm các chunk có độ tương đồng Cosine cao nhất kết hợp lọc theo tên thành phố/điểm đến.
     */
    public List<VectorChunkSearchResult> searchSimilarByCity(
            List<Double> queryVector,
            String cityName,
            int limit,
            double minSimilarity
    ) {
        if (cityName == null || cityName.isBlank()) {
            return searchSimilar(queryVector, limit, minSimilarity);
        }
        String vectorLiteral = embeddingClient.formatVectorLiteral(queryVector);
        int safeLimit = Math.max(1, Math.min(limit, 100));
        String cityPattern = "%" + cityName.trim().toLowerCase(Locale.ROOT) + "%";

        try {
            return jdbcTemplate.query("""
                    SELECT hotel_id, chunk_type, content_text, hotel_name, hotel_slug,
                           city, star_rating, min_price,
                           1 - (embedding <=> CAST(? AS vector)) AS similarity
                    FROM hotel_vector_chunks
                    WHERE LOWER(COALESCE(city, '')) LIKE ?
                      AND 1 - (embedding <=> CAST(? AS vector)) >= ?
                    ORDER BY embedding <=> CAST(? AS vector) ASC
                    LIMIT ?
                    """,
                    (rs, rowNum) -> new VectorChunkSearchResult(
                            rs.getLong("hotel_id"),
                            rs.getString("chunk_type"),
                            rs.getString("content_text"),
                            rs.getString("hotel_name"),
                            rs.getString("hotel_slug"),
                            rs.getString("city"),
                            rs.getInt("star_rating"),
                            rs.getBigDecimal("min_price"),
                            rs.getDouble("similarity")
                    ),
                    vectorLiteral, cityPattern, vectorLiteral, minSimilarity, vectorLiteral, safeLimit
            );
        } catch (Exception ex) {
            return searchSimilar(queryVector, safeLimit, minSimilarity).stream()
                    .filter(r -> r.city() != null && r.city().toLowerCase(Locale.ROOT).contains(cityName.trim().toLowerCase(Locale.ROOT)))
                    .toList();
        }
    }

    /**
     * Tìm kiếm các chunk tương đồng ngữ nghĩa nhất trên toàn bộ bảng bằng toán tử khoảng cách Cosine (<=>) của pgvector.
     */
    public List<VectorChunkSearchResult> searchSimilar(List<Double> queryVector, int limit, double minSimilarity) {
        String vectorLiteral = embeddingClient.formatVectorLiteral(queryVector);
        int safeLimit = Math.max(1, Math.min(limit, 100));

        try {
            return jdbcTemplate.query("""
                    SELECT hotel_id, chunk_type, content_text, hotel_name, hotel_slug,
                           city, star_rating, min_price,
                           1 - (embedding <=> CAST(? AS vector)) AS similarity
                    FROM hotel_vector_chunks
                    WHERE 1 - (embedding <=> CAST(? AS vector)) >= ?
                    ORDER BY embedding <=> CAST(? AS vector) ASC
                    LIMIT ?
                    """,
                    (rs, rowNum) -> new VectorChunkSearchResult(
                            rs.getLong("hotel_id"),
                            rs.getString("chunk_type"),
                            rs.getString("content_text"),
                            rs.getString("hotel_name"),
                            rs.getString("hotel_slug"),
                            rs.getString("city"),
                            rs.getInt("star_rating"),
                            rs.getBigDecimal("min_price"),
                            rs.getDouble("similarity")
                    ),
                    vectorLiteral, vectorLiteral, minSimilarity, vectorLiteral, safeLimit
            );
        } catch (Exception ex) {
            // Fallback tính Cosine Similarity cho môi trường test H2
            List<VectorChunkSearchResult> all = jdbcTemplate.query("""
                    SELECT hotel_id, chunk_type, content_text, embedding, hotel_name, hotel_slug,
                           city, star_rating, min_price
                    FROM hotel_vector_chunks
                    """,
                    (rs, rowNum) -> {
                        List<Double> storedVec = embeddingClient.parseVectorLiteral(rs.getString("embedding"));
                        double sim = GeminiEmbeddingClient.cosineSimilarity(queryVector, storedVec);
                        return new VectorChunkSearchResult(
                                rs.getLong("hotel_id"),
                                rs.getString("chunk_type"),
                                rs.getString("content_text"),
                                rs.getString("hotel_name"),
                                rs.getString("hotel_slug"),
                                rs.getString("city"),
                                rs.getInt("star_rating"),
                                rs.getBigDecimal("min_price"),
                                sim
                        );
                    }
            );
            return all.stream()
                    .filter(r -> r.similarity() >= minSimilarity)
                    .sorted((a, b) -> Double.compare(b.similarity(), a.similarity()))
                    .limit(safeLimit)
                    .toList();
        }
    }

    /**
     * Lấy toàn bộ các chunk văn bản (hồ sơ, tiện nghi, phòng, chính sách) thuộc danh sách hotelIds chỉ định.
     */
    public List<VectorChunkSearchResult> findChunksByHotelIds(List<Long> hotelIds) {
        if (hotelIds == null || hotelIds.isEmpty()) {
            return findAllChunks(40);
        }
        String placeholders = String.join(",", Collections.nCopies(hotelIds.size(), "?"));
        String sql = "SELECT hotel_id, chunk_type, content_text, hotel_name, hotel_slug, city, star_rating, min_price " +
                "FROM hotel_vector_chunks WHERE hotel_id IN (" + placeholders + ") ORDER BY hotel_id ASC";
        return jdbcTemplate.query(sql, (rs, rowNum) -> new VectorChunkSearchResult(
                rs.getLong("hotel_id"),
                rs.getString("chunk_type"),
                rs.getString("content_text"),
                rs.getString("hotel_name"),
                rs.getString("hotel_slug"),
                rs.getString("city"),
                rs.getInt("star_rating"),
                rs.getBigDecimal("min_price"),
                1.0
        ), hotelIds.toArray());
    }

    /**
     * Lấy danh sách tối đa limit chunk khách sạn ưu tiên theo hạng sao cao nhất.
     */
    public List<VectorChunkSearchResult> findAllChunks(int limit) {
        return jdbcTemplate.query("""
                SELECT hotel_id, chunk_type, content_text, hotel_name, hotel_slug, city, star_rating, min_price
                FROM hotel_vector_chunks
                ORDER BY star_rating DESC, hotel_id ASC
                LIMIT ?
                """,
                (rs, rowNum) -> new VectorChunkSearchResult(
                        rs.getLong("hotel_id"),
                        rs.getString("chunk_type"),
                        rs.getString("content_text"),
                        rs.getString("hotel_name"),
                        rs.getString("hotel_slug"),
                        rs.getString("city"),
                        rs.getInt("star_rating"),
                        rs.getBigDecimal("min_price"),
                        1.0
                ),
                Math.max(1, limit)
        );
    }
}

