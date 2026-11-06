package com.mego.backend.hotel;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Integration Tests - Native MariaDB 11.7 Vector Operations")
class MariaDbVectorIntegrationTest {

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        String dbUrl = System.getenv().getOrDefault(
                "SPRING_DATASOURCE_URL",
                "jdbc:mariadb://localhost:3306/mego_hotel_system?createDatabaseIfNotExist=true&useUnicode=true&characterEncoding=UTF-8&serverTimezone=UTC"
        );
        String username = System.getenv().getOrDefault("DB_USERNAME", "root");
        String password = System.getenv().getOrDefault("DB_PASSWORD", "sapassword");

        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName("org.mariadb.jdbc.Driver");
        dataSource.setUrl(dbUrl);
        dataSource.setUsername(username);
        dataSource.setPassword(password);

        jdbcTemplate = new JdbcTemplate(dataSource);

        // Đảm bảo bảng hotel_embeddings tồn tại trên database đang kết nối
        String ddl = """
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
        jdbcTemplate.execute(ddl);
    }

    @Test
    @DisplayName("1. MariaDB version must be 11.7+ with native VECTOR support")
    void testMariaDbVersionAndVectorSupport() {
        String version = jdbcTemplate.queryForObject("SELECT @@version", String.class);
        assertNotNull(version);
        System.out.println("[MariaDB Test] Đang chạy phiên bản MariaDB: " + version);

        // Kiểm tra khả năng hỗ trợ kiểu VECTOR bản địa
        assertDoesNotThrow(() -> {
            jdbcTemplate.execute("SELECT VEC_FromText('[0.5, 0.5]')");
        }, "MariaDB phải hỗ trợ kiểu dữ liệu bản địa Native VECTOR và hàm VEC_FromText");
    }

    @Test
    @DisplayName("2. Native SQL VEC_DISTANCE_COSINE produces exact cosine distance")
    void testVecDistanceCosine() {
        // Hai vector song song [1, 0] và [1, 0] có khoảng cách cosine = 0.0 (tương đồng = 1.0)
        Double distSame = jdbcTemplate.queryForObject(
                "SELECT VEC_DISTANCE_COSINE(VEC_FromText('[1.0, 0.0]'), VEC_FromText('[1.0, 0.0]'))",
                Double.class
        );
        assertNotNull(distSame);
        assertEquals(0.0, distSame, 0.0001);

        // Hai vector trực giao [1, 0] và [0, 1] có khoảng cách cosine = 1.0 (tương đồng = 0.0)
        Double distOrthogonal = jdbcTemplate.queryForObject(
                "SELECT VEC_DISTANCE_COSINE(VEC_FromText('[1.0, 0.0]'), VEC_FromText('[0.0, 1.0]'))",
                Double.class
        );
        assertNotNull(distOrthogonal);
        assertEquals(1.0, distOrthogonal, 0.0001);
    }

    @Test
    @DisplayName("3. Insert and retrieve native VECTOR(768) from hotel_embeddings table")
    void testNativeVectorInsertAndSearch() {
        // Tạo vector giả lập 768 chiều
        StringBuilder vecBuilder = new StringBuilder("[");
        for (int i = 0; i < 768; i++) {
            if (i > 0) vecBuilder.append(",");
            vecBuilder.append(i == 0 ? "0.99" : "0.01");
        }
        vecBuilder.append("]");
        String testVecStr = vecBuilder.toString();

        long testHotelId = 99999L;

        // Dọn dẹp trước nếu có
        jdbcTemplate.update("DELETE FROM hotel_embeddings WHERE hotel_id = ?", testHotelId);

        // Chèn vào bảng hotel_embeddings bằng kiểu Native VECTOR(768)
        String insertSql = """
            INSERT INTO hotel_embeddings (
                hotel_id, document_type, content, embedding, embedding_model,
                embedding_dimension, content_hash
            ) VALUES (?, ?, ?, VEC_FromText(?), ?, ?, ?)
            ON DUPLICATE KEY UPDATE
                content = VALUES(content),
                embedding = VALUES(embedding)
            """;

        int rows = jdbcTemplate.update(
                insertSql,
                testHotelId,
                "HOTEL_PROFILE",
                "Khách sạn kiểm thử Vector MariaDB 11.7",
                testVecStr,
                "text-embedding-004",
                768,
                "hash_test_999"
        );
        assertTrue(rows > 0);

        // Truy vấn độ tương đồng bằng VEC_DISTANCE_COSINE
        String searchSql = """
            SELECT hotel_id, document_type,
                   (1.0 - VEC_DISTANCE_COSINE(embedding, VEC_FromText(?))) AS similarity
            FROM hotel_embeddings
            WHERE hotel_id = ?
            """;

        List<Map<String, Object>> results = jdbcTemplate.queryForList(searchSql, testVecStr, testHotelId);
        assertFalse(results.isEmpty());
        Double similarity = ((Number) results.get(0).get("similarity")).doubleValue();

        // Vector tìm kiếm trùng khớp hoàn toàn nên similarity phải xấp xỉ 1.0
        assertTrue(similarity > 0.999, "Điểm tương đồng phải gần bằng 1.0");

        // Dọn dẹp sau khi kiểm thử
        jdbcTemplate.update("DELETE FROM hotel_embeddings WHERE hotel_id = ?", testHotelId);
    }
}
