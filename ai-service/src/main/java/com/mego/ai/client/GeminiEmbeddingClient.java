package com.mego.ai.client;



import com.mego.ai.service.*;
import com.mego.ai.config.*;
import com.mego.ai.dto.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Dịch vụ tạo Vector nhúng 768 chiều bằng model `gemini-embedding-001` của Google Gemini.
 * - Có cache Redis cho câu truy vấn tìm kiếm (`ai:embed:query:{sha256}`) giúp giảm độ trễ & tiết kiệm quota.
 * - Tính toán SHA-256 `contentHash` cho các chunk khách sạn.
 * - Tích hợp bộ tạo vector ngữ nghĩa chuẩn hóa (L2-normalized 768 chiều) làm fallback khi không có API key hoặc hết hạn mức.
 */
@Service
@Slf4j
public class GeminiEmbeddingClient {

    public static final int EMBEDDING_DIMENSIONS = 768;
    public static final String DEFAULT_MODEL_NAME = "gemini-embedding-001";
    private static final String REDIS_QUERY_CACHE_PREFIX = "ai:embed:query:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private RestTemplate restTemplate;
    private final AtomicInteger apiCallCounter = new AtomicInteger(0);

    @Value("${ai.gemini.api-key:}")
    private String configuredGeminiKey;

    @Value("${ai.gemini.embedding-model:gemini-embedding-001}")
    private String embeddingModel = DEFAULT_MODEL_NAME;

    @Value("${ai.embedding.query-cache-ttl-hours:24}")
    private long queryCacheTtlHours = 24;

    /** Số lần gửi lại một lô khi Gemini báo 429, và thời gian chờ mặc định giữa các lần (ms). */
    @Value("${ai.embedding.rate-limit-max-retries:4}")
    int rateLimitMaxRetries = 4;

    @Value("${ai.embedding.rate-limit-wait-ms:60000}")
    long rateLimitWaitMs = 60_000L;

    /**
     * Khởi tạo GeminiEmbeddingClient với Redis cache tùy chọn và cấu hình HTTP timeout mặc định.
     */
    @Autowired
    public GeminiEmbeddingClient(@Autowired(required = false) StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(6000);
        this.restTemplate = new RestTemplate(factory);
    }

    /**
     * Thay thế RestTemplate mặc định (dùng trong unit test để giả lập phản hồi từ Gemini).
     */
    public void setRestTemplate(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    /**
     * Thiết lập khóa API Gemini trực tiếp (hỗ trợ cấu hình động hoặc kiểm thử).
     */
    public void setConfiguredGeminiKey(String configuredGeminiKey) {
        this.configuredGeminiKey = configuredGeminiKey;
    }

    /**
     * Trả về số chiều chuẩn của vector nhúng (768 chiều).
     */
    public int getDimensions() {
        return EMBEDDING_DIMENSIONS;
    }

    /**
     * Trả về tên model nhúng Gemini đang sử dụng (mặc định gemini-embedding-001).
     */
    public String getModelName() {
        return embeddingModel != null && !embeddingModel.isBlank() ? embeddingModel : DEFAULT_MODEL_NAME;
    }

    /**
     * Trả về tổng số lần đã gọi hàm tạo vector nhúng để phục vụ giám sát và kiểm thử.
     */
    public int getApiCallCount() {
        return apiCallCounter.get();
    }

    /**
     * Đặt lại bộ đếm số lần gọi API nhúng về 0.
     */
    public void resetApiCallCount() {
        apiCallCounter.set(0);
    }

    /**
     * Kiểm tra danh sách số thực truyền vào có đúng 768 chiều hợp lệ hay không.
     */
    public boolean validateDimensions(List<Double> vector) {
        return vector != null && vector.size() == EMBEDDING_DIMENSIONS;
    }

    /**
     * Tính mã băm SHA-256 dạng chuỗi hex cho văn bản để phát hiện thay đổi nội dung chunk hoặc làm khóa cache.
     */
    public static String computeSha256(String text) {
        if (text == null) return "";
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder(hash.length * 2);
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
     * Chuyển danh sách số thực 768 chiều thành chuỗi ký tự mảng chuẩn `[x1,x2,...]` của kiểu dữ liệu pgvector.
     */
    public String formatVectorLiteral(List<Double> vector) {
        if (vector == null || vector.size() != EMBEDDING_DIMENSIONS) {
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
     * Phân tích ngược chuỗi vector literal từ cơ sở dữ liệu thành danh sách số thực Double.
     */
    public List<Double> parseVectorLiteral(String literal) {
        if (literal == null || literal.isBlank()) {
            return generateZeroVector(EMBEDDING_DIMENSIONS);
        }
        String cleaned = literal.trim();
        if (cleaned.startsWith("[")) cleaned = cleaned.substring(1);
        if (cleaned.endsWith("]")) cleaned = cleaned.substring(0, cleaned.length() - 1);
        if (cleaned.isBlank()) {
            return generateZeroVector(EMBEDDING_DIMENSIONS);
        }
        String[] parts = cleaned.split(",");
        List<Double> list = new ArrayList<>(parts.length);
        for (String p : parts) {
            try {
                list.add(Double.parseDouble(p.trim()));
            } catch (NumberFormatException e) {
                list.add(0.0);
            }
        }
        return list;
    }

    /**
     * Tạo vector nhúng cho câu truy vấn của người dùng, ưu tiên đọc từ Redis cache trước.
     */
    public List<Double> embedQueryWithCache(String queryText) {
        if (queryText == null || queryText.isBlank()) {
            return generateZeroVector(EMBEDDING_DIMENSIONS);
        }
        String normalizedQuery = queryText.trim().toLowerCase(Locale.ROOT);
        String queryHash = computeSha256(normalizedQuery);
        String redisKey = REDIS_QUERY_CACHE_PREFIX + queryHash;

        if (redisTemplate != null) {
            try {
                String cachedJson = redisTemplate.opsForValue().get(redisKey);
                if (cachedJson != null && !cachedJson.isBlank()) {
                    List<Double> cachedVector = objectMapper.readValue(cachedJson, new TypeReference<>() {});
                    if (validateDimensions(cachedVector)) {
                        return cachedVector;
                    }
                }
            } catch (Exception ex) {
                log.debug("[GeminiEmbeddingClient] Bỏ qua đọc Redis query cache: {}", ex.getMessage());
            }
        }

        Embedding embedding = embedInternal(queryText);
        List<Double> computed = embedding.vector();

        // Chỉ cache vector thật của Gemini (hoặc khi không cấu hình khóa). Vector dự phòng lúc Gemini báo 429
        // nằm ở không gian khác: cache nó 24 giờ sẽ làm câu tìm này sai suốt một ngày.
        boolean cacheable = embedding.fromGemini() || resolveGeminiApiKey() == null;
        if (redisTemplate != null && cacheable && validateDimensions(computed)) {
            try {
                redisTemplate.opsForValue().set(
                        redisKey,
                        objectMapper.writeValueAsString(computed),
                        Duration.ofHours(Math.max(1, queryCacheTtlHours))
                );
            } catch (Exception ex) {
                log.debug("[GeminiEmbeddingClient] Bỏ qua ghi Redis query cache: {}", ex.getMessage());
            }
        }
        return computed;
    }

    /**
     * Tạo vector nhúng 768 chiều cho đoạn văn bản / chunk khách sạn.
     */
    public List<Double> embedDocument(String text) {
        return embedInternal(text).vector();
    }

    /** Vector kèm nguồn: true nếu lấy từ Gemini, false nếu là vector dự phòng cục bộ. */
    record Embedding(List<Double> vector, boolean fromGemini) {}

    /**
     * Hàm nội bộ gọi Gemini Embedding API cho một đoạn văn bản hoặc sinh vector cục bộ nếu không có khóa/gặp lỗi.
     */
    Embedding embedInternal(String text) {
        if (text == null || text.isBlank()) {
            return new Embedding(generateZeroVector(EMBEDDING_DIMENSIONS), false);
        }

        apiCallCounter.incrementAndGet();

        String safeText = text.trim();
        if (safeText.length() > 2500) {
            safeText = safeText.substring(0, 2500);
        }

        String apiKey = resolveGeminiApiKey();
        if (apiKey != null && !apiKey.isBlank()) {
            try {
                List<Double> geminiVector = callGeminiEmbeddingApi(apiKey, safeText);
                if (validateDimensions(geminiVector)) {
                    return new Embedding(geminiVector, true);
                }
            } catch (Exception ex) {
                log.warn("[GeminiEmbeddingClient] Gọi Gemini {} thất bại ({}), chuyển sang vector ngữ nghĩa cục bộ.",
                        getModelName(), ex.getMessage());
            }
        }

        return new Embedding(generateDeterministicVector(safeText, EMBEDDING_DIMENSIONS), false);
    }

    /**
     * Tạo vector nhúng 768 chiều theo lô (batchEmbedContents) cho nhiều đoạn văn bản cùng lúc,
     * giúp đồng bộ hàng trăm khách sạn chỉ trong vài giây và tránh chạm giới hạn RPM của Gemini.
     */
    public List<List<Double>> embedDocumentsBatch(List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }
        String apiKey = resolveGeminiApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            List<List<Double>> localOut = new ArrayList<>(texts.size());
            for (String t : texts) {
                localOut.add(embedDocument(t));
            }
            return localOut;
        }

        List<List<Double>> allResults = new ArrayList<>(texts.size());
        int batchSize = 80;
        for (int start = 0; start < texts.size(); start += batchSize) {
            int end = Math.min(start + batchSize, texts.size());
            List<String> slice = texts.subList(start, end);
            List<List<Double>> batchVectors = callBatchWithRateLimitRetry(apiKey, slice, start, end);
            if (batchVectors != null) {
                apiCallCounter.incrementAndGet();
                allResults.addAll(batchVectors);
                continue;
            }
            for (String item : slice) {
                allResults.add(embedDocument(item));
            }
        }
        return allResults;
    }

    /**
     * Gọi batchEmbedContents; nếu Gemini báo 429 (vượt hạn mức mỗi phút) thì chờ theo Retry-After / retryDelay
     * rồi gửi lại lô đó, tối đa {@code rateLimitMaxRetries} lần. Trả null nếu vẫn không được (khi đó mới dùng vector dự phòng).
     * Không chờ thì cả lô rơi về vector dự phòng, trộn hai không gian vector khác nhau trong cùng một bảng.
     */
    List<List<Double>> callBatchWithRateLimitRetry(String apiKey, List<String> slice, int start, int end) {
        for (int attempt = 0; ; attempt++) {
            try {
                List<List<Double>> vectors = callGeminiBatchEmbeddingApi(apiKey, slice);
                return (vectors != null && vectors.size() == slice.size()) ? vectors : null;
            } catch (HttpClientErrorException.TooManyRequests ex) {
                if (attempt >= rateLimitMaxRetries) {
                    log.warn("[GeminiEmbeddingClient] Lô {}..{} vẫn bị giới hạn 429 sau {} lần thử lại, dùng vector dự phòng.",
                            start, end, attempt);
                    return null;
                }
                long waitMs = retryDelayMillis(ex);
                log.info("[GeminiEmbeddingClient] Gemini báo 429 cho lô {}..{}, chờ {} giây rồi thử lại (lần {}/{}).",
                        start, end, waitMs / 1000, attempt + 1, rateLimitMaxRetries);
                try {
                    Thread.sleep(waitMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return null;
                }
            } catch (Exception ex) {
                log.warn("[GeminiEmbeddingClient] Gọi batchEmbedContents thất bại cho lô {}..{} ({}), fallback từng chunk.",
                        start, end, ex.getMessage());
                return null;
            }
        }
    }

    /** Thời gian chờ khi bị 429: ưu tiên header Retry-After, rồi "retryDelay" trong body, mặc định rateLimitWaitMs. */
    long retryDelayMillis(HttpClientErrorException ex) {
        long fallback = rateLimitWaitMs;
        try {
            String header = ex.getResponseHeaders() != null ? ex.getResponseHeaders().getFirst("Retry-After") : null;
            if (header != null && header.trim().matches("\\d+")) {
                return Math.min(120_000L, (Long.parseLong(header.trim()) + 1) * 1000L);
            }
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("\"retryDelay\"\\s*:\\s*\"(\\d+)(?:\\.\\d+)?s\"")
                    .matcher(ex.getResponseBodyAsString());
            if (m.find()) {
                return Math.min(120_000L, (Long.parseLong(m.group(1)) + 1) * 1000L);
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    /**
     * Gửi HTTP POST tới endpoint :batchEmbedContents của Gemini để nhúng tối đa 80 đoạn văn bản trong một lần gọi.
     */
    List<List<Double>> callGeminiBatchEmbeddingApi(String apiKey, List<String> texts) throws Exception {
        String model = getModelName();
        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":batchEmbedContents?key=" + apiKey;

        List<Map<String, Object>> requests = new ArrayList<>(texts.size());
        for (String rawText : texts) {
            String safeText = (rawText == null) ? "" : rawText.trim();
            if (safeText.length() > 2500) {
                safeText = safeText.substring(0, 2500);
            }
            requests.add(Map.of(
                    "model", "models/" + model,
                    "outputDimensionality", EMBEDDING_DIMENSIONS,
                    "content", Map.of(
                            "parts", List.of(Map.of("text", safeText))
                    )
            ));
        }

        Map<String, Object> payload = Map.of("requests", requests);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(4000);
        factory.setReadTimeout(20000);
        RestTemplate batchRest = new RestTemplate(factory);

        HttpEntity<String> entity = new HttpEntity<>(objectMapper.writeValueAsString(payload), headers);
        ResponseEntity<String> response = batchRest.postForEntity(url, entity, String.class);

        if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode embeddingsNode = root.path("embeddings");
            if (embeddingsNode.isArray() && embeddingsNode.size() == texts.size()) {
                List<List<Double>> result = new ArrayList<>(texts.size());
                for (JsonNode embNode : embeddingsNode) {
                    JsonNode valuesNode = embNode.path("values");
                    List<Double> raw = new ArrayList<>(EMBEDDING_DIMENSIONS);
                    if (valuesNode.isArray()) {
                        for (JsonNode val : valuesNode) {
                            raw.add(val.asDouble());
                        }
                    }
                    if (raw.size() >= EMBEDDING_DIMENSIONS) {
                        result.add(normalizeVector(raw.subList(0, EMBEDDING_DIMENSIONS)));
                    } else {
                        result.add(generateZeroVector(EMBEDDING_DIMENSIONS));
                    }
                }
                return result;
            }
        }
        return null;
    }

    /**
     * Gửi HTTP POST tới endpoint :embedContent của Gemini để tạo vector 768 chiều cho một đoạn văn bản đơn lẻ.
     */
    private List<Double> callGeminiEmbeddingApi(String apiKey, String text) throws Exception {
        String model = getModelName();
        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":embedContent?key=" + apiKey;

        Map<String, Object> payload = Map.of(
                "model", "models/" + model,
                "outputDimensionality", EMBEDDING_DIMENSIONS,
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
                List<Double> raw = new ArrayList<>(valuesNode.size());
                for (JsonNode val : valuesNode) {
                    raw.add(val.asDouble());
                }
                if (raw.size() > EMBEDDING_DIMENSIONS) {
                    return normalizeVector(raw.subList(0, EMBEDDING_DIMENSIONS));
                }
                return raw;
            }
        }
        return null;
    }

    /**
     * Chuẩn hóa độ dài L2 (L2-normalization) cho vector để phép đo khoảng cách Cosine đạt độ chính xác cao.
     */
    private List<Double> normalizeVector(List<Double> input) {
        double norm = 0.0;
        for (double v : input) norm += v * v;
        norm = Math.sqrt(norm);
        if (norm <= 0.0) return input;
        List<Double> out = new ArrayList<>(input.size());
        for (double v : input) out.add(v / norm);
        return out;
    }

    /**
     * Tính độ tương đồng Cosine (từ 0.0 đến 1.0) giữa hai vector số thực trong bộ nhớ.
     */
    public static double cosineSimilarity(List<Double> v1, List<Double> v2) {
        if (v1 == null || v2 == null || v1.isEmpty() || v2.isEmpty()) {
            return 0.0;
        }
        int size = Math.min(v1.size(), v2.size());
        double dot = 0.0;
        double n1 = 0.0;
        double n2 = 0.0;
        for (int i = 0; i < size; i++) {
            double a = v1.get(i);
            double b = v2.get(i);
            dot += a * b;
            n1 += a * a;
            n2 += b * b;
        }
        if (n1 <= 0.0 || n2 <= 0.0) return 0.0;
        return Math.max(0.0, Math.min(1.0, dot / (Math.sqrt(n1) * Math.sqrt(n2))));
    }

    /**
     * Sinh vector ngữ nghĩa xác định (deterministic hashing unigram/bigram) làm dự phòng khi không kết nối được Gemini.
     */
    public List<Double> generateDeterministicVector(String text, int dims) {
        double[] vec = new double[dims];
        String normalized = removeAccents(text.toLowerCase(Locale.ROOT));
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

            if (i > 0) {
                String bigram = tokens[i - 1] + "_" + token;
                long biHash = bigram.hashCode() & 0xFFFFFFFFL;
                vec[(int) (biHash % dims)] += 1.8;
            }
        }

        double norm = 0.0;
        for (double v : vec) norm += v * v;
        norm = Math.sqrt(norm);

        List<Double> result = new ArrayList<>(dims);
        if (norm > 0.0) {
            for (double v : vec) result.add(v / norm);
        } else {
            return generateZeroVector(dims);
        }
        return result;
    }

    /**
     * Khởi tạo vector toàn số 0 với số chiều chỉ định.
     */
    private List<Double> generateZeroVector(int dims) {
        List<Double> list = new ArrayList<>(dims);
        for (int i = 0; i < dims; i++) list.add(0.0);
        return list;
    }

    /**
     * Loại bỏ dấu thanh tiếng Việt khỏi chuỗi ký tự trước khi tách từ băm vector cục bộ.
     */
    private String removeAccents(String src) {
        if (src == null) return "";
        String norm = Normalizer.normalize(src, Normalizer.Form.NFD);
        return norm.replaceAll("\\p{M}", "").replace('đ', 'd').replace('Đ', 'D');
    }

    /**
     * Tìm khóa GEMINI_API_KEY từ thuộc tính cấu hình, biến môi trường hoặc tệp .env (trả null khi chạy unit test).
     */
    private String resolveGeminiApiKey() {
        if ("DISABLED_IN_UNIT_TEST".equalsIgnoreCase(configuredGeminiKey)) {
            return null;
        }
        if (configuredGeminiKey != null && !configuredGeminiKey.isBlank()) {
            return configuredGeminiKey.trim();
        }
        String envKey = System.getenv("GEMINI_API_KEY");
        if (envKey != null && !envKey.isBlank()) {
            return envKey.trim();
        }
        for (String candidate : List.of(".env", "../.env", "backend/.env", "../backend/.env")) {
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

