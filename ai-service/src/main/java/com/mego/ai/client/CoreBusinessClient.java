package com.mego.ai.client;



import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mego.ai.service.*;
import com.mego.ai.config.*;
import com.mego.ai.dto.*;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.timelimiter.TimeLimiter;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

/**
 * HTTP Client nội bộ gọi sang `core-business-service` (`/internal/api/**`).
 * - Tích hợp Resilience4j (`CircuitBreaker`, `Retry`, `TimeLimiter`) bảo vệ mọi lời gọi REST liên service.
 * - Đính kèm header bảo mật `X-Internal-Token` và chuyển tiếp `X-Request-Id` xuyên suốt để truy vết log (Distributed Tracing).
 * - Có Safe Fallback khi `core-business-service` quá tải, mở mạch (Circuit Open) hoặc timeout.
 */
@Component
@Slf4j
public class CoreBusinessClient {

    public static final String INTERNAL_TOKEN_HEADER = "X-Internal-Token";
    public static final String USER_ID_HEADER = "X-User-Id";
    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    public static final String MDC_REQUEST_ID_KEY = "requestId";

    @Value("${ai.core.base-url:http://localhost:8081}")
    private String coreBaseUrl = "http://localhost:8081";

    @Value("${ai.core.internal-token:mego-internal-service-secret-token-2026}")
    private String internalToken = "mego-internal-service-secret-token-2026";

    @Value("${ai.core.connect-timeout-ms:2500}")
    private int connectTimeoutMs = 2500;

    @Value("${ai.core.read-timeout-ms:4000}")
    private int readTimeoutMs = 4000;

    @Value("${ai.resilience.retry-max-attempts:2}")
    private int retryMaxAttempts = 2;

    @Value("${ai.resilience.retry-wait-ms:150}")
    private long retryWaitMs = 150;

    @Value("${ai.resilience.failure-rate-threshold:50}")
    private float failureRateThreshold = 50.0f;

    @Value("${ai.resilience.wait-open-seconds:15}")
    private long waitOpenSeconds = 15;

    private RestTemplate restTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    private CircuitBreaker circuitBreaker;
    private Retry retry;
    private TimeLimiter timeLimiter;
    private final ExecutorService timeLimiterExecutor = Executors.newVirtualThreadPerTaskExecutor();

    /**
     * Khởi tạo mặc định RestTemplate và các bộ bảo vệ Resilience4j cho CoreBusinessClient.
     */
    public CoreBusinessClient() {
        this.restTemplate = createRestTemplate(2500, 4000);
        initResilienceComponents();
    }

    /**
     * Khởi tạo lại RestTemplate và cấu hình Resilience4j theo tham số cấu hình Spring sau khi nạp bean.
     */
    @PostConstruct
    void init() {
        this.restTemplate = createRestTemplate(connectTimeoutMs, readTimeoutMs);
        initResilienceComponents();
    }

    /**
     * Thiết lập cấu hình CircuitBreaker, Retry và TimeLimiter để chống lỗi dây chuyền khi gọi sang Core.
     */
    public void initResilienceComponents() {
        CircuitBreakerConfig cbConfig = CircuitBreakerConfig.custom()
                .failureRateThreshold(failureRateThreshold)
                .slidingWindowSize(6)
                .minimumNumberOfCalls(3)
                .waitDurationInOpenState(Duration.ofSeconds(Math.max(1, waitOpenSeconds)))
                .permittedNumberOfCallsInHalfOpenState(2)
                .ignoreException(throwable ->
                        hasCause(throwable, HttpClientErrorException.class)
                                || hasCause(throwable, IllegalArgumentException.class)
                                || hasCause(throwable, ResponseStatusException.class))
                .build();
        this.circuitBreaker = CircuitBreaker.of("coreBusinessService", cbConfig);

        RetryConfig retryConfig = RetryConfig.custom()
                .maxAttempts(Math.max(1, retryMaxAttempts))
                .waitDuration(Duration.ofMillis(Math.max(10, retryWaitMs)))
                .retryOnException(throwable ->
                        !hasCause(throwable, HttpClientErrorException.class)
                                && !hasCause(throwable, IllegalArgumentException.class)
                                && !hasCause(throwable, ResponseStatusException.class))
                .build();
        this.retry = Retry.of("coreBusinessService", retryConfig);

        TimeLimiterConfig tlConfig = TimeLimiterConfig.custom()
                .timeoutDuration(Duration.ofMillis(Math.max(500, readTimeoutMs + 500L)))
                .cancelRunningFuture(true)
                .build();
        this.timeLimiter = TimeLimiter.of("coreBusinessService", tlConfig);
    }

    /**
     * Trả về đối tượng CircuitBreaker hiện tại để kiểm tra trạng thái đóng/mở mạch.
     */
    public CircuitBreaker getCircuitBreaker() {
        return circuitBreaker;
    }

    /**
     * Gán đối tượng RestTemplate tùy chỉnh (hỗ trợ kiểm thử tích hợp/mock).
     */
    public void setRestTemplate(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    /**
     * Cập nhật địa chỉ URL gốc của core-business-service.
     */
    public void setCoreBaseUrl(String coreBaseUrl) {
        this.coreBaseUrl = coreBaseUrl;
    }

    /**
     * Cập nhật khóa xác thực nội bộ (X-Internal-Token) khi gọi sang Core.
     */
    public void setInternalToken(String internalToken) {
        this.internalToken = internalToken;
    }

    /**
     * Cập nhật thời gian chờ đọc (read timeout) và khởi tạo lại bộ giới hạn thời gian Resilience4j.
     */
    public void setReadTimeoutMs(int readTimeoutMs) {
        this.readTimeoutMs = readTimeoutMs;
        initResilienceComponents();
    }

    /**
     * Tạo đối tượng RestTemplate với cấu hình thời gian chờ kết nối và đọc dữ liệu.
     */
    private RestTemplate createRestTemplate(int connectMs, int readMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Math.max(200, connectMs));
        factory.setReadTimeout(Math.max(200, readMs));
        return new RestTemplate(factory);
    }

    /**
     * Xây dựng bộ HTTP Header nội bộ chứa X-Internal-Token và mã truy vết X-Request-Id từ MDC.
     */
    public HttpHeaders buildInternalHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set(INTERNAL_TOKEN_HEADER, internalToken);
        String requestId = MDC.get(MDC_REQUEST_ID_KEY);
        if (requestId == null || requestId.isBlank()) {
            requestId = UUID.randomUUID().toString();
        }
        headers.set(REQUEST_ID_HEADER, requestId);
        return headers;
    }

    /**
     * Thực thi lời gọi HTTP bất đồng bộ trên Virtual Thread được bọc bởi TimeLimiter, CircuitBreaker và Retry.
     */
    private <T> T executeWithResilience(Callable<T> action) throws Exception {
        String currentReqId = MDC.get(MDC_REQUEST_ID_KEY);
        Supplier<CompletableFuture<T>> futureSupplier = () -> CompletableFuture.supplyAsync(() -> {
            if (currentReqId != null) {
                MDC.put(MDC_REQUEST_ID_KEY, currentReqId);
            }
            try {
                return action.call();
            } catch (RuntimeException re) {
                throw re;
            } catch (Exception e) {
                throw new RuntimeException(e);
            } finally {
                MDC.remove(MDC_REQUEST_ID_KEY);
            }
        }, timeLimiterExecutor);

        Callable<T> timeLimited = TimeLimiter.decorateFutureSupplier(timeLimiter, futureSupplier);
        Callable<T> circuitProtected = CircuitBreaker.decorateCallable(circuitBreaker, timeLimited);
        Callable<T> retried = Retry.decorateCallable(retry, circuitProtected);
        return retried.call();
    }

    /**
     * Lấy toàn bộ danh sách khách sạn đang hoạt động và đã được duyệt từ API nội bộ của Core.
     */
    public List<CoreHotelDto> fetchAllHotels() {
        String url = coreBaseUrl + "/internal/api/hotels";
        try {
            return executeWithResilience(() -> {
                HttpEntity<Void> entity = new HttpEntity<>(buildInternalHeaders());
                ResponseEntity<String> response = restTemplate.exchange(
                        url,
                        HttpMethod.GET,
                        entity,
                        String.class
                );
                String body = response.getBody();
                if (body == null || body.isBlank()) {
                    return List.of();
                }
                return objectMapper.readValue(body, new TypeReference<List<CoreHotelDto>>() {});
            });
        } catch (Exception ex) {
            log.warn("[CoreBusinessClient] Resilience4j fallback cho GET {} (cbState={}): {}",
                    url, circuitBreaker.getState(), ex.getMessage());
            return List.of();
        }
    }

    /**
     * Lấy thông tin chi tiết của một khách sạn theo ID từ Core để cập nhật chỉ mục Vector.
     */
    public Optional<CoreHotelDto> fetchHotelById(Long hotelId) {
        String url = coreBaseUrl + "/internal/api/hotels/" + hotelId;
        try {
            return executeWithResilience(() -> {
                HttpEntity<Void> entity = new HttpEntity<>(buildInternalHeaders());
                ResponseEntity<String> response = restTemplate.exchange(
                        url,
                        HttpMethod.GET,
                        entity,
                        String.class
                );
                String body = response.getBody();
                if (body == null || body.isBlank()) {
                    return Optional.empty();
                }
                return Optional.ofNullable(objectMapper.readValue(body, CoreHotelDto.class));
            });
        } catch (Exception ex) {
            if (hasCause(ex, HttpClientErrorException.NotFound.class)) {
                return Optional.empty();
            }
            log.warn("[CoreBusinessClient] Lỗi gọi GET {} từ Core (cbState={}): {}",
                    url, circuitBreaker.getState(), ex.getMessage());
            throw new IllegalStateException("Core service unavailable when fetching hotel " + hotelId, ex);
        }
    }

    /**
     * Lấy dữ liệu tồn kho phòng trống và giá thực tế theo thời gian thực cho danh sách khách sạn từ Core.
     */
    public CoreRealtimeContextResponse fetchRealtimeContext(CoreRealtimeContextRequest request) {
        String url = coreBaseUrl + "/internal/api/hotels/realtime-context";
        try {
            return executeWithResilience(() -> {
                String reqJson = objectMapper.writeValueAsString(request != null ? request : new CoreRealtimeContextRequest());
                HttpEntity<String> entity = new HttpEntity<>(reqJson, buildInternalHeaders());
                ResponseEntity<String> response = restTemplate.exchange(
                        url,
                        HttpMethod.POST,
                        entity,
                        String.class
                );
                String body = response.getBody();
                if (body != null && !body.isBlank()) {
                    return objectMapper.readValue(body, CoreRealtimeContextResponse.class);
                }
                return CoreRealtimeContextResponse.builder()
                        .verifiedContext("")
                        .hotels(List.of())
                        .fallback(true)
                        .build();
            });
        } catch (Exception ex) {
            log.warn("[CoreBusinessClient] Resilience4j fallback cho realtime-context (cbState={}): {}",
                    circuitBreaker.getState(), ex.getMessage());
            return CoreRealtimeContextResponse.builder()
                    .verifiedContext("")
                    .hotels(List.of())
                    .fallback(true)
                    .build();
        }
    }

    /**
     * Gọi {@code POST /internal/api/partners/{partnerId}/chat-context} được bảo vệ bởi Resilience4j
     * ({@code CircuitBreaker} + {@code Retry} + {@code TimeLimiter}) và header {@code X-Internal-Token}.
     */
    public CorePartnerChatContextResponse fetchPartnerChatContext(
            Long partnerId,
            CoreChatContextFilterRequest request
    ) {
        if (partnerId == null || partnerId <= 0) {
            return CorePartnerChatContextResponse.builder()
                    .partnerId(partnerId)
                    .verifiedContext("")
                    .fallback(true)
                    .build();
        }
        String url = coreBaseUrl + "/internal/api/partners/" + partnerId + "/chat-context";
        CoreChatContextFilterRequest effectiveReq = request != null ? request : new CoreChatContextFilterRequest();
        try {
            return executeWithResilience(() -> {
                String reqJson = objectMapper.writeValueAsString(effectiveReq);
                HttpEntity<String> entity = new HttpEntity<>(reqJson, buildInternalHeaders());
                ResponseEntity<String> response = restTemplate.exchange(
                        url,
                        HttpMethod.POST,
                        entity,
                        String.class
                );
                String body = response.getBody();
                if (body != null && !body.isBlank()) {
                    return objectMapper.readValue(body, CorePartnerChatContextResponse.class);
                }
                return CorePartnerChatContextResponse.builder()
                        .partnerId(partnerId)
                        .verifiedContext("")
                        .fallback(true)
                        .build();
            });
        } catch (Exception ex) {
            log.warn("[CoreBusinessClient] Resilience4j fallback cho partner chat-context partnerId={} (cbState={}): {}",
                    partnerId, circuitBreaker.getState(), ex.getMessage());
            return CorePartnerChatContextResponse.builder()
                    .partnerId(partnerId)
                    .verifiedContext("")
                    .fallback(true)
                    .build();
        }
    }

    /**
     * Gọi {@code POST /internal/api/admin/chat-context} được bảo vệ bởi Resilience4j
     * ({@code CircuitBreaker} + {@code Retry} + {@code TimeLimiter}) và header {@code X-Internal-Token}.
     */
    public CoreAdminChatContextResponse fetchAdminChatContext(CoreChatContextFilterRequest request) {
        String url = coreBaseUrl + "/internal/api/admin/chat-context";
        CoreChatContextFilterRequest effectiveReq = request != null ? request : new CoreChatContextFilterRequest();
        try {
            return executeWithResilience(() -> {
                String reqJson = objectMapper.writeValueAsString(effectiveReq);
                HttpEntity<String> entity = new HttpEntity<>(reqJson, buildInternalHeaders());
                ResponseEntity<String> response = restTemplate.exchange(
                        url,
                        HttpMethod.POST,
                        entity,
                        String.class
                );
                String body = response.getBody();
                if (body != null && !body.isBlank()) {
                    return objectMapper.readValue(body, CoreAdminChatContextResponse.class);
                }
                return CoreAdminChatContextResponse.builder()
                        .verifiedContext("")
                        .fallback(true)
                        .build();
            });
        } catch (Exception ex) {
            log.warn("[CoreBusinessClient] Resilience4j fallback cho admin chat-context (cbState={}): {}",
                    circuitBreaker.getState(), ex.getMessage());
            return CoreAdminChatContextResponse.builder()
                    .verifiedContext("")
                    .fallback(true)
                    .build();
        }
    }

    /**
     * Gửi yêu cầu tạo đơn đặt phòng nhanh từ khung chat sang Core kèm header định danh X-User-Id.
     */
    public ChatBookingResponseDto createChatBooking(ChatBookingRequestDto request, Long userIdFromGatewayHeader) {
        String url = coreBaseUrl + "/internal/api/bookings/chat-book";
        try {
            return executeWithResilience(() -> {
                HttpHeaders headers = buildInternalHeaders();
                if (userIdFromGatewayHeader != null) {
                    headers.set(USER_ID_HEADER, String.valueOf(userIdFromGatewayHeader));
                }
                String reqJson = objectMapper.writeValueAsString(request);
                HttpEntity<String> entity = new HttpEntity<>(reqJson, headers);
                ResponseEntity<String> response = restTemplate.exchange(
                        url,
                        HttpMethod.POST,
                        entity,
                        String.class
                );
                String body = response.getBody();
                return (body != null && !body.isBlank())
                        ? objectMapper.readValue(body, ChatBookingResponseDto.class)
                        : null;
            });
        } catch (Exception ex) {
            HttpClientErrorException clientErr = findCause(ex, HttpClientErrorException.class);
            if (clientErr != null) {
                String friendlyMessage = extractMessageFromClientError(clientErr);
                throw new ResponseStatusException(clientErr.getStatusCode(), friendlyMessage, clientErr);
            }
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Hệ thống đặt phòng hiện đang bận, vui lòng thử lại sau giây lát.",
                    ex
            );
        }
    }

    /**
     * Trích xuất thông báo lỗi thân thiện bằng tiếng Việt từ phản hồi lỗi HTTP 4xx của dịch vụ Core.
     */
    private String extractMessageFromClientError(HttpClientErrorException clientErr) {
        String body = clientErr.getResponseBodyAsString();
        if (body != null && !body.isBlank()) {
            try {
                JsonNode root = new ObjectMapper().readTree(body);
                if (root.hasNonNull("message") && !root.get("message").asText().isBlank()) {
                    return root.get("message").asText();
                }
                if (root.hasNonNull("error") && !root.get("error").asText().isBlank()) {
                    return root.get("error").asText();
                }
            } catch (Exception ignored) {
            }
        }
        return "Không thể hoàn tất đặt phòng. Vui lòng kiểm tra lại thông tin.";
    }

    /**
     * Duyệt chuỗi nguyên nhân ngoại lệ (cause chain) để tìm ngoại lệ con thuộc kiểu chỉ định.
     */
    private <E extends Throwable> E findCause(Throwable t, Class<E> target) {
        Throwable curr = t;
        while (curr != null) {
            if (target.isInstance(curr)) {
                return target.cast(curr);
            }
            curr = curr.getCause();
        }
        return null;
    }

    /**
     * Kiểm tra một ngoại lệ có bắt nguồn từ lớp ngoại lệ mục tiêu hay không.
     */
    private boolean hasCause(Throwable t, Class<? extends Throwable> target) {
        return findCause(t, target) != null;
    }
}
