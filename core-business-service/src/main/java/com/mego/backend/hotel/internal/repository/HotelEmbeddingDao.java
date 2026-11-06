package com.mego.backend.hotel.internal.repository;

import com.mego.backend.hotel.internal.service.EmbeddingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * DAO tương tác trực tiếp với bảng `hotel_embeddings` trong CSDL MariaDB.
 * Sử dụng kiểu dữ liệu bản địa Native MariaDB VECTOR(768) và hàm VEC_DISTANCE_COSINE, VEC_FromText.
 */
@Repository
@RequiredArgsConstructor
@Slf4j
public class HotelEmbeddingDao {

    private final JdbcTemplate jdbcTemplate;
    private final EmbeddingService embeddingService;

    public record VectorSearchResult(
            Long hotelId,
            String documentType,
            String content,
            double similarity
    ) {}

    /**
     * Đảm bảo bảng `hotel_embeddings` tồn tại với kiểu dữ liệu bản địa VECTOR và chỉ mục VECTOR KEY.
     */
    public void ensureTableExists() {
        try {
            String sql = """
                CREATE TABLE IF NOT EXISTS hotel_embeddings (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    hotel_id BIGINT NOT NULL,
                    content LONGTEXT NOT NULL,
                    embedding VECTOR(768) NOT NULL,
                    embedding_model VARCHAR(100) NOT NULL DEFAULT 'text-embedding-004',
                    embedding_dimension INT NOT NULL DEFAULT 768,
                    document_type VARCHAR(50) NOT NULL DEFAULT 'HOTEL_PROFILE',
                    content_hash VARCHAR(64) NOT NULL,
                    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
                    INDEX idx_hotel_embeddings_hotel_id (hotel_id),
                    INDEX idx_hotel_embeddings_doc_type (document_type),
                    INDEX idx_hotel_embeddings_content_hash (content_hash),
                    UNIQUE KEY uk_hotel_doc_type (hotel_id, document_type),
                    VECTOR KEY idx_hotel_embeddings_vector (embedding)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
                """;
            jdbcTemplate.execute(sql);
            log.info("[HotelEmbeddingDao] Bảng `hotel_embeddings` với Native VECTOR(768) đã sẵn sàng.");
        } catch (Exception ex) {
            log.warn("[HotelEmbeddingDao] Kiểm tra bảng `hotel_embeddings`: {}", ex.getMessage());
        }
    }

    /**
     * Thêm mới hoặc cập nhật bản ghi Vector nhúng vào MariaDB.
     */
    public void upsertEmbedding(
            Long hotelId,
            String documentType,
            String content,
            List<Double> vector,
            String modelName,
            int dimension,
            String contentHash
    ) {
        String vectorText = embeddingService.formatVectorForMariaDb(vector);

        String sql = """
            INSERT INTO hotel_embeddings (
                hotel_id, document_type, content, embedding, embedding_model,
                embedding_dimension, content_hash, created_at, updated_at
            )
            VALUES (?, ?, ?, VEC_FromText(?), ?, ?, ?, NOW(6), NOW(6))
            ON DUPLICATE KEY UPDATE
                content = VALUES(content),
                embedding = VALUES(embedding),
                embedding_model = VALUES(embedding_model),
                embedding_dimension = VALUES(embedding_dimension),
                content_hash = VALUES(content_hash),
                updated_at = NOW(6);
            """;

        jdbcTemplate.update(
                sql,
                hotelId,
                documentType,
                content,
                vectorText,
                modelName,
                dimension,
                contentHash
        );
    }

    /**
     * Lấy mã hash nội dung hiện tại để kiểm tra xem có cần tạo lại embedding hay không.
     */
    public Optional<String> findContentHash(Long hotelId, String documentType) {
        String sql = "SELECT content_hash FROM hotel_embeddings WHERE hotel_id = ? AND document_type = ?";
        List<String> list = jdbcTemplate.query(sql, (rs, rowNum) -> rs.getString("content_hash"), hotelId, documentType);
        return list.isEmpty() ? Optional.empty() : Optional.ofNullable(list.get(0));
    }

    /**
     * Xóa toàn bộ vector embeddings của một khách sạn khi khách sạn bị xóa.
     */
    public int deleteByHotelId(Long hotelId) {
        String sql = "DELETE FROM hotel_embeddings WHERE hotel_id = ?";
        return jdbcTemplate.update(sql, hotelId);
    }

    /**
     * Tìm kiếm các đoạn tài liệu tương đồng ngữ nghĩa nhất bằng hàm Native MariaDB `VEC_DISTANCE_COSINE`.
     * Cosine Similarity = 1.0 - VEC_DISTANCE_COSINE(embedding, query_vector).
     */
    public List<VectorSearchResult> searchSimilar(List<Double> queryVector, int limit, double minSimilarity) {
        String vectorText = embeddingService.formatVectorForMariaDb(queryVector);

        String sql = """
            SELECT e.hotel_id, e.document_type, e.content,
                   (1.0 - VEC_DISTANCE_COSINE(e.embedding, VEC_FromText(?))) AS similarity
            FROM hotel_embeddings e
            JOIN hotel_hotels h ON e.hotel_id = h.id
            WHERE h.active = 1 AND h.approval_status = 'APPROVED'
            HAVING similarity >= ?
            ORDER BY similarity DESC
            LIMIT ?
            """;

        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new VectorSearchResult(
                        rs.getLong("hotel_id"),
                        rs.getString("document_type"),
                        rs.getString("content"),
                        rs.getDouble("similarity")
                ),
                vectorText,
                minSimilarity,
                limit
        );
    }

    /**
     * Đếm tổng số bản ghi embeddings trong MariaDB.
     */
    public long count() {
        Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM hotel_embeddings", Long.class);
        return count != null ? count : 0L;
    }
}

