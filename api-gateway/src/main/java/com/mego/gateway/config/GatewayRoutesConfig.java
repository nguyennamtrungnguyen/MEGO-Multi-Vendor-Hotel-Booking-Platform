package com.mego.gateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsWebFilter;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * Cấu hình định tuyến (Routing) và CORS tập trung tại API Gateway.
 * Lưu ý: Tuyệt đối KHÔNG định tuyến {@code /internal/**} ra ngoài.
 */
@Configuration
public class GatewayRoutesConfig {

    @Value("${services.core.uri:http://localhost:8081}")
    private String coreServiceUri;

    @Value("${services.ai.uri:http://localhost:8082}")
    private String aiServiceUri;

    @Value("${services.tracking.uri:http://localhost:8083}")
    private String trackingServiceUri;

    @Value("${app.cors.allowed-origins:http://localhost:3000,http://localhost:5173,http://localhost:4200,http://localhost:80}")
    private String[] allowedOrigins;

    /**
     * Khai báo bảng định tuyến (RouteLocator) phân luồng request từ cổng 8080 về đúng microservice nội bộ
     * theo thứ tự ưu tiên: AI Chat & Vector Search (:8082) -> Tracking (:8083) -> Core Business & Uploads (:8081).
     */
    @Bean
    public RouteLocator customRouteLocator(RouteLocatorBuilder builder) {
        return builder.routes()
                .route("ai-service-chat", r -> r
                        .path("/api/chat", "/api/chat/**")
                        .filters(f -> f.dedupeResponseHeader(
                                "Access-Control-Allow-Origin Access-Control-Allow-Credentials",
                                "RETAIN_FIRST"))
                        .uri(aiServiceUri))
                .route("ai-service-vector-search", r -> r
                        .path("/api/hotels/vector-search", "/api/hotels/vector-search/**")
                        .filters(f -> f.dedupeResponseHeader(
                                "Access-Control-Allow-Origin Access-Control-Allow-Credentials",
                                "RETAIN_FIRST"))
                        .uri(aiServiceUri))
                .route("tracking-service-api", r -> r
                        .path("/api/tracking/**")
                        .filters(f -> f.dedupeResponseHeader(
                                "Access-Control-Allow-Origin Access-Control-Allow-Credentials",
                                "RETAIN_FIRST"))
                        .uri(trackingServiceUri))
                .route("core-business-api", r -> r
                        .path("/api/**")
                        .filters(f -> f.dedupeResponseHeader(
                                "Access-Control-Allow-Origin Access-Control-Allow-Credentials",
                                "RETAIN_FIRST"))
                        .uri(coreServiceUri))
                .route("core-business-uploads", r -> r
                        .path("/uploads/**")
                        .uri(coreServiceUri))
                .build();
    }

    /**
     * Cấu hình bộ lọc CORS tập trung duy nhất tại tầng biên Gateway cho phép Frontend truy cập API hợp lệ.
     */
    @Bean
    public CorsWebFilter corsWebFilter() {
        CorsConfiguration corsConfig = new CorsConfiguration();
        corsConfig.setAllowedOrigins(Arrays.asList(allowedOrigins));
        corsConfig.setMaxAge(3600L);
        corsConfig.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        corsConfig.setAllowedHeaders(List.of(
                "Authorization", "Content-Type", "Accept",
                "X-Requested-With", "Cache-Control", "X-Anonymous-Id", "X-Session-Id", "X-Request-Id"
        ));
        corsConfig.setExposedHeaders(List.of("Authorization", "X-Request-Id"));
        corsConfig.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", corsConfig);
        return new CorsWebFilter(source);
    }
}
