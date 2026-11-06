package com.mego.backend.hotel;

import com.mego.backend.hotel.internal.service.GeminiEmbeddingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Unit Tests - EmbeddingService & GeminiEmbeddingService")
class EmbeddingServiceTest {

    private GeminiEmbeddingService embeddingService;

    @BeforeEach
    void setUp() {
        embeddingService = new GeminiEmbeddingService(new RestTemplate());
    }

    @Test
    @DisplayName("1. Vector dimensions must be exactly 768 for Gemini text-embedding-004")
    void testDimensionsSpecification() {
        assertEquals(768, embeddingService.getDimensions());
        assertEquals("text-embedding-004", embeddingService.getModelName());
    }

    @Test
    @DisplayName("2. Dimension validation passes for 768-dim vector and fails for mismatched size")
    void testValidateDimensions() {
        List<Double> validVector = embeddingService.embedText("Khách sạn biển Đà Nẵng");
        assertNotNull(validVector);
        assertEquals(768, validVector.size());
        assertTrue(embeddingService.validateDimensions(validVector));

        assertFalse(embeddingService.validateDimensions(null));
        assertFalse(embeddingService.validateDimensions(List.of(0.1, 0.2, 0.3)));
    }

    @Test
    @DisplayName("3. Format vector for MariaDB outputs valid SQL vector literal [v1,v2,...]")
    void testFormatVectorForMariaDb() {
        List<Double> sample = List.of(0.1234567, -0.654321, 0.0);
        String formatted = embeddingService.formatVectorForMariaDb(sample);

        assertTrue(formatted.startsWith("["));
        assertTrue(formatted.endsWith("]"));
        assertTrue(formatted.contains("0.123457") || formatted.contains("0.123456"));
    }

    @Test
    @DisplayName("4. Content hash SHA-256 produces 64-character hex string and detects changes")
    void testContentHashSha256() {
        String content1 = "Khách sạn Sunrise Đà Nẵng 5 sao";
        String content2 = "Khách sạn Sunrise Đà Nẵng 5 sao";
        String content3 = "Khách sạn Sunrise Đà Nẵng 4 sao";

        String hash1 = GeminiEmbeddingService.computeSha256(content1);
        String hash2 = GeminiEmbeddingService.computeSha256(content2);
        String hash3 = GeminiEmbeddingService.computeSha256(content3);

        assertEquals(64, hash1.length());
        assertEquals(hash1, hash2, "Nội dung giống nhau phải cho ra cùng mã hash SHA-256");
        assertNotEquals(hash1, hash3, "Nội dung khác nhau phải cho ra mã hash khác nhau");
    }

    @Test
    @DisplayName("5. Cosine similarity calculates 1.0 for identical vectors and 0.0 for orthogonal")
    void testCosineSimilarityCalculation() {
        List<Double> v1 = List.of(1.0, 0.0, 0.0);
        List<Double> v2 = List.of(1.0, 0.0, 0.0);
        List<Double> v3 = List.of(0.0, 1.0, 0.0);

        double simIdentical = GeminiEmbeddingService.cosineSimilarity(v1, v2);
        double simOrthogonal = GeminiEmbeddingService.cosineSimilarity(v1, v3);

        assertEquals(1.0, simIdentical, 0.0001);
        assertEquals(0.0, simOrthogonal, 0.0001);
    }
}

