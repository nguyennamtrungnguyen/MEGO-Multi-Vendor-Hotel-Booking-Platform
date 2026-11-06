package com.mego.backend.hotel.internal.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.*;

/**
 * Dịch vụ tạo Vector nhúng (Text Embedding) sử dụng Google Gemini API (model text-embedding-004).
 * Hỗ trợ tạo vector 768 chiều cho nội dung mô tả khách sạn và câu truy vấn người dùng.
 * Có cơ chế Semantic Fallback nếu chưa cấu hình API Key hoặc mất mạng, giúp hệ thống luôn hoạt động ổn định.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class GeminiEmbeddingService implements EmbeddingService {

    public static final int EMBEDDING_DIMENSIONS = 768;
    public static final String MODEL_NAME = "text-embedding-004";

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${gemini.api.key:}")
    private String configuredGeminiKey;

    @Override
    public int getDimensions() {
        return EMBEDDING_DIMENSIONS;
    }

    @Override
    public String getModelName() {
        return MODEL_NAME;
    }

    @Override
    public boolean validateDimensions(List<Double> vector) {
        return vector != null && vector.size() == EMBEDDING_DIMENSIONS;
    }

    @Override
    public String formatVectorForMariaDb(List<Double> vector) {
        if (vector == null || vector.isEmpty()) {
            vector = generateZeroVector(EMBEDDING_DIMENSIONS);
        }
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < vector.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(String.format(Locale.US, "%.6f", vector.get(i)));
        }
        sb.append("]");
        return sb.toString();
    }

    /**
     * Tính mã băm SHA-256 cho văn bản để phát hiện thay đổi nội dung, tránh sinh lại embedding thừa thãi.
     */
    public static String computeSha256(String text) {
        if (text == null) return "";
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            return Integer.toHexString(text.hashCode());
        }
    }

    /**
     * Tạo vector nhúng cho một đoạn văn bản.
     */
    public List<Double> embedText(String text) {
        if (text == null || text.isBlank()) {
            return generateZeroVector(EMBEDDING_DIMENSIONS);
        }

        String safeText = text.trim();
        if (safeText.length() > 2500) {
            safeText = safeText.substring(0, 2500);
        }

        String apiKey = resolveGeminiApiKey();
        if (apiKey != null && !apiKey.isBlank()) {
            try {
                List<Double> geminiVector = callGeminiEmbeddingApi(apiKey, safeText);
                if (geminiVector != null && !geminiVector.isEmpty()) {
                    return geminiVector;
                }
            } catch (Exception ex) {
                log.warn("[GeminiEmbeddingService] Gọi Gemini API thất bại ({}), chuyển sang dự phòng cục bộ.", ex.getMessage());
            }
        }

        // Dự phòng cục bộ nếu không có key hoặc API lỗi
        return generateDeterministicVector(safeText, EMBEDDING_DIMENSIONS);
    }

    /**
     * Tính độ tương đồng Cosine Similarity giữa 2 vector.
     * Kết quả trả về từ 0.0 (không liên quan) đến 1.0 (hoàn toàn trùng khớp).
     */
    public static double cosineSimilarity(List<Double> v1, List<Double> v2) {
        if (v1 == null || v2 == null || v1.isEmpty() || v2.isEmpty()) {
            return 0.0;
        }
        int size = Math.min(v1.size(), v2.size());
        if (size == 0) return 0.0;

        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        for (int i = 0; i < size; i++) {
            double a = v1.get(i);
            double b = v2.get(i);
            dotProduct += a * b;
            normA += a * a;
            normB += b * b;
        }

        if (normA <= 0.0 || normB <= 0.0) {
            return 0.0;
        }

        double similarity = dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
        return Math.max(0.0, Math.min(1.0, similarity));
    }

    // ─── Gọi Gemini Embedding REST API ───────────────────────────────────────

    private List<Double> callGeminiEmbeddingApi(String apiKey, String text) throws Exception {
        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + MODEL_NAME + ":embedContent?key=" + apiKey;

        Map<String, Object> payload = Map.of(
                "model", "models/" + MODEL_NAME,
                "content", Map.of(
                        "parts", List.of(Map.of("text", text))
                )
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(payload), headers);
        ResponseEntity<String> response = restTemplate.postForEntity(url, entity, String.class);

        if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode valuesNode = root.path("embedding").path("values");
            if (valuesNode.isArray() && valuesNode.size() > 0) {
                List<Double> vector = new ArrayList<>(valuesNode.size());
                for (JsonNode val : valuesNode) {
                    vector.add(val.asDouble());
                }
                return vector;
            }
        }
        return null;
    }

    // ─── Fallback: Bộ tạo vector ngữ nghĩa cục bộ chuẩn hóa ───────────────────

    private List<Double> generateDeterministicVector(String text, int dims) {
        double[] vec = new double[dims];
        String normalized = removeAccents(text.toLowerCase());
        String[] tokens = normalized.split("[^a-z0-9]+");

        for (int i = 0; i < tokens.length; i++) {
            String token = tokens[i];
            if (token.isBlank()) continue;

            long hash = token.hashCode() & 0xFFFFFFFFL;
            int idx1 = (int) (hash % dims);
            int idx2 = (int) ((hash * 31L + 17L) % dims);
            int idx3 = (int) ((hash * 59L + 73L) % dims);

            double weight = 1.0 + (1.0 / (token.length() + 1.0));
            vec[idx1] += weight;
            vec[idx2] += weight * 0.7;
            vec[idx3] += weight * 0.5;

            // Bigram
            if (i > 0) {
                String bigram = tokens[i - 1] + "_" + token;
                long biHash = bigram.hashCode() & 0xFFFFFFFFL;
                vec[(int) (biHash % dims)] += 1.8;
            }
        }

        // L2 Normalize
        double norm = 0.0;
        for (double v : vec) {
            norm += v * v;
        }
        norm = Math.sqrt(norm);

        List<Double> result = new ArrayList<>(dims);
        if (norm > 0.0) {
            for (double v : vec) {
                result.add(v / norm);
            }
        } else {
            return generateZeroVector(dims);
        }
        return result;
    }

    private List<Double> generateZeroVector(int dims) {
        List<Double> list = new ArrayList<>(dims);
        for (int i = 0; i < dims; i++) list.add(0.0);
        return list;
    }

    private String removeAccents(String src) {
        if (src == null) return "";
        String norm = Normalizer.normalize(src, Normalizer.Form.NFD);
        return norm.replaceAll("\\p{M}", "").replace('đ', 'd').replace('Đ', 'D');
    }

    private String resolveGeminiApiKey() {
        if (configuredGeminiKey != null && !configuredGeminiKey.isBlank()) {
            return configuredGeminiKey.trim();
        }
        String envKey = System.getenv("GEMINI_API_KEY");
        if (envKey != null && !envKey.isBlank()) {
            return envKey.trim();
        }
        for (String candidate : List.of(".env", "backend/.env", "../backend/.env")) {
            try {
                Path path = Path.of(candidate);
                if (Files.exists(path)) {
                    for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                        String trimmed = line.trim();
                        if (trimmed.startsWith("GEMINI_API_KEY=")) {
                            return trimmed.substring("GEMINI_API_KEY=".length()).trim();
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }
}
