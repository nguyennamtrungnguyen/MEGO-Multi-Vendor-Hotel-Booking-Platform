package com.mego.ai.rag;

import com.mego.ai.chat.ChatBookingRequestDto;
import com.mego.ai.chat.ChatBookingResponseDto;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Optional;

/**
 * HTTP Client nội bộ gọi sang `core-business-service` (`/internal/api/**`).
 * - Đính kèm header `X-Internal-Token` từ biến môi trường.
 * - Cấu hình connectTimeout & readTimeout chặt chẽ.
 * - Có fallback an toàn khi `core-business-service` chậm hoặc lỗi, chống treo luồng AI.
 */
@Component
@Slf4j
public class CoreBusinessClient {

    public static final String INTERNAL_TOKEN_HEADER = "X-Internal-Token";
    public static final String USER_ID_HEADER = "X-User-Id";

    @Value("${ai.core.base-url:http://localhost:8081}")
    private String coreBaseUrl;

    @Value("${ai.core.internal-token:mego-internal-service-secret-token-2026}")
    private String internalToken;

    @Value("${ai.core.connect-timeout-ms:2500}")
    private int connectTimeoutMs;

    @Value("${ai.core.read-timeout-ms:4000}")
    private int readTimeoutMs;

    private RestTemplate restTemplate;

    public CoreBusinessClient() {
        this.restTemplate = createRestTemplate(2500, 4000);
    }

    @PostConstruct
    void init() {
        this.restTemplate = createRestTemplate(connectTimeoutMs, readTimeoutMs);
    }

    public void setRestTemplate(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public void setCoreBaseUrl(String coreBaseUrl) {
        this.coreBaseUrl = coreBaseUrl;
    }

    public void setInternalToken(String internalToken) {
        this.internalToken = internalToken;
    }

    private RestTemplate createRestTemplate(int connectMs, int readMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Math.max(500, connectMs));
        factory.setReadTimeout(Math.max(500, readMs));
        return new RestTemplate(factory);
    }

    private HttpHeaders buildInternalHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set(INTERNAL_TOKEN_HEADER, internalToken);
        return headers;
    }

    public List<CoreHotelDto> fetchAllHotels() {
        String url = coreBaseUrl + "/internal/api/hotels";
        try {
            HttpEntity<Void> entity = new HttpEntity<>(buildInternalHeaders());
            ResponseEntity<List<CoreHotelDto>> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    entity,
                    new ParameterizedTypeReference<>() {}
            );
            return response.getBody() != null ? response.getBody() : List.of();
        } catch (Exception ex) {
            log.warn("[CoreBusinessClient] Không thể lấy danh sách khách sạn từ Core ({}): {}", url, ex.getMessage());
            return List.of();
        }
    }

    public Optional<CoreHotelDto> fetchHotelById(Long hotelId) {
        String url = coreBaseUrl + "/internal/api/hotels/" + hotelId;
        try {
            HttpEntity<Void> entity = new HttpEntity<>(buildInternalHeaders());
            ResponseEntity<CoreHotelDto> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    entity,
                    CoreHotelDto.class
            );
            return Optional.ofNullable(response.getBody());
        } catch (HttpClientErrorException.NotFound nf) {
            return Optional.empty();
        } catch (Exception ex) {
            log.warn("[CoreBusinessClient] Lỗi gọi GET {} từ Core: {}", url, ex.getMessage());
            throw new IllegalStateException("Core service unavailable when fetching hotel " + hotelId, ex);
        }
    }

    public CoreRealtimeContextResponse fetchRealtimeContext(CoreRealtimeContextRequest request) {
        String url = coreBaseUrl + "/internal/api/hotels/realtime-context";
        try {
            HttpEntity<CoreRealtimeContextRequest> entity = new HttpEntity<>(request, buildInternalHeaders());
            ResponseEntity<CoreRealtimeContextResponse> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    entity,
                    CoreRealtimeContextResponse.class
            );
            if (response.getBody() != null) {
                return response.getBody();
            }
        } catch (Exception ex) {
            log.warn("[CoreBusinessClient] Timeout/lỗi khi lấy realtime-context từ Core ({}), chuyển sang chế độ fallback an toàn.", ex.getMessage());
        }
        return CoreRealtimeContextResponse.builder()
                .verifiedContext("")
                .hotels(List.of())
                .fallback(true)
                .build();
    }

    public ChatBookingResponseDto createChatBooking(ChatBookingRequestDto request, Long userIdFromGatewayHeader) {
        String url = coreBaseUrl + "/internal/api/bookings/chat-book";
        HttpHeaders headers = buildInternalHeaders();
        if (userIdFromGatewayHeader != null) {
            headers.set(USER_ID_HEADER, String.valueOf(userIdFromGatewayHeader));
        }

        HttpEntity<ChatBookingRequestDto> entity = new HttpEntity<>(request, headers);
        ResponseEntity<ChatBookingResponseDto> response = restTemplate.exchange(
                url,
                HttpMethod.POST,
                entity,
                ChatBookingResponseDto.class
        );
        return response.getBody();
    }
}

