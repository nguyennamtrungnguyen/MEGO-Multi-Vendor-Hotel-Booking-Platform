-- ============================================================================
-- MEGO - Multi-Vendor Hotel Booking Platform
-- Migration Script: Native MariaDB 11.7+ Vector Embeddings Table
-- ============================================================================

-- Bảng lưu trữ Vector Embeddings trực tiếp trong CSDL MariaDB với kiểu bản địa VECTOR(768)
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

-- Truy vấn mẫu: Tìm kiếm tương đồng ngữ nghĩa bằng hàm bản địa VEC_DISTANCE_COSINE
-- SELECT e.hotel_id, e.document_type, e.content,
--        (1.0 - VEC_DISTANCE_COSINE(e.embedding, VEC_FromText(:queryVectorText))) AS similarity
-- FROM hotel_embeddings e
-- JOIN hotel_hotels h ON e.hotel_id = h.id
-- WHERE h.active = 1 AND h.approval_status = 'APPROVED'
-- ORDER BY similarity DESC
-- LIMIT 10;

