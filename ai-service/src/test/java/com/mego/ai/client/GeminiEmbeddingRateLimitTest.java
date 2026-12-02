package com.mego.ai.client;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Khi Gemini báo 429, lô phải được gửi lại thay vì rơi về vector dự phòng
 * (trộn hai không gian vector trong cùng một bảng làm tìm kiếm sai).
 */
class GeminiEmbeddingRateLimitTest {

    private static HttpClientErrorException tooMany(String body, String retryAfter) {
        HttpHeaders headers = new HttpHeaders();
        if (retryAfter != null) headers.add("Retry-After", retryAfter);
        return HttpClientErrorException.create(HttpStatus.TOO_MANY_REQUESTS, "Too Many Requests", headers,
                body.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
    }

    private static List<Double> unit(int hot) {
        List<Double> v = new ArrayList<>();
        for (int i = 0; i < GeminiEmbeddingClient.EMBEDDING_DIMENSIONS; i++) v.add(i == hot ? 1.0 : 0.0);
        return v;
    }

    /** Client giả: n lần đầu ném 429, sau đó trả vector "Gemini" (một chiều = 1 tại vị trí 7). */
    private static GeminiEmbeddingClient clientFailingFirst(int failures, AtomicInteger calls) {
        GeminiEmbeddingClient c = new GeminiEmbeddingClient(null) {
            @Override
            List<List<Double>> callGeminiBatchEmbeddingApi(String apiKey, List<String> texts) {
                if (calls.getAndIncrement() < failures) {
                    throw tooMany("{\"error\":{\"code\":429}}", null);
                }
                List<List<Double>> out = new ArrayList<>();
                for (int i = 0; i < texts.size(); i++) out.add(unit(7));
                return out;
            }
        };
        c.setConfiguredGeminiKey("test-key");
        c.rateLimitWaitMs = 0;
        return c;
    }

    @Test
    void batchIsRetriedAfter429InsteadOfFallingBack() {
        AtomicInteger calls = new AtomicInteger();
        GeminiEmbeddingClient c = clientFailingFirst(2, calls);

        List<List<Double>> out = c.embedDocumentsBatch(List.of("Đà Lạt đồi thông", "biển Nha Trang"));

        assertEquals(3, calls.get(), "2 lần 429 rồi lần thứ 3 thành công");
        assertEquals(2, out.size());
        out.forEach(v -> assertEquals(1.0, v.get(7), 1e-9, "phải là vector Gemini, không phải dự phòng"));
    }

    @Test
    void givesUpAfterMaxRetriesAndUsesFallback() {
        AtomicInteger calls = new AtomicInteger();
        GeminiEmbeddingClient c = clientFailingFirst(Integer.MAX_VALUE, calls);
        c.rateLimitMaxRetries = 2;

        assertNull(c.callBatchWithRateLimitRetry("test-key", List.of("x"), 0, 1));
        assertEquals(3, calls.get(), "1 lần đầu + 2 lần thử lại");
    }

    @Test
    void waitTimeComesFromRetryAfterOrRetryDelay() {
        GeminiEmbeddingClient c = new GeminiEmbeddingClient(null);
        c.rateLimitWaitMs = 60_000L;

        assertEquals(31_000L, c.retryDelayMillis(tooMany("{}", "30")));
        assertEquals(42_000L, c.retryDelayMillis(tooMany(
                "{\"error\":{\"details\":[{\"@type\":\"type.googleapis.com/google.rpc.RetryInfo\",\"retryDelay\":\"41s\"}]}}", null)));
        assertEquals(60_000L, c.retryDelayMillis(tooMany("{}", null)));
        assertEquals(120_000L, c.retryDelayMillis(tooMany("{}", "999")), "không chờ quá 2 phút");
    }
}
