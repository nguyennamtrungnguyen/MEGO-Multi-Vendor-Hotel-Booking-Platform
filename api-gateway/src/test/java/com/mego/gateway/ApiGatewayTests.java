package com.mego.gateway;

import com.mego.gateway.security.JwtAuthenticationGlobalFilter;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiGatewayTests {

    private static final String TEST_SECRET = "test-only-jwt-secret-key-at-least-32-bytes-long-123456";

    @Autowired
    private JwtAuthenticationGlobalFilter jwtFilter;

    @Autowired
    private org.springframework.cloud.gateway.route.RouteLocator routeLocator;

    @Test
    void contextLoads() {
        assertThat(jwtFilter).isNotNull();
    }

    @Test
    void shouldRegisterAiServiceRoutesBeforeCoreRoute() {
        var routes = routeLocator.getRoutes().collectList().block();
        assertThat(routes).isNotNull();
        var routeIds = routes.stream().map(org.springframework.cloud.gateway.route.Route::getId).toList();
        assertThat(routeIds).containsSequence("ai-service-chat", "ai-service-vector-search", "tracking-service-api", "core-business-api");
    }

    @Test
    void shouldBlockInternalEndpointsWith403() {
        MockServerHttpRequest request = MockServerHttpRequest
                .get("/internal/api/hotels")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain chain = ex -> Mono.empty();
        jwtFilter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void shouldBlockChatBookWithoutToken() {
        MockServerHttpRequest request = MockServerHttpRequest
                .post("/api/chat/book")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain chain = ex -> Mono.empty();
        jwtFilter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldVerifyJwtStripSpoofedHeadersAndForwardUserIdAndRole() {
        String validToken = buildToken(77L, "customer77@mego.vn", "CUSTOMER");

        MockServerHttpRequest request = MockServerHttpRequest
                .post("/api/chat/book")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validToken)
                .header(JwtAuthenticationGlobalFilter.HEADER_USER_ID, "999999")
                .header(JwtAuthenticationGlobalFilter.HEADER_INTERNAL_TOKEN, "spoofed-token")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        AtomicReference<HttpHeaders> forwardedHeaders = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            forwardedHeaders.set(ex.getRequest().getHeaders());
            return Mono.empty();
        };

        jwtFilter.filter(exchange, chain).block();

        assertThat(forwardedHeaders.get()).isNotNull();
        assertThat(forwardedHeaders.get().getFirst(JwtAuthenticationGlobalFilter.HEADER_USER_ID)).isEqualTo("77");
        assertThat(forwardedHeaders.get().getFirst(JwtAuthenticationGlobalFilter.HEADER_USER_ROLE)).isEqualTo("CUSTOMER");
        assertThat(forwardedHeaders.get().getFirst(JwtAuthenticationGlobalFilter.HEADER_USER_EMAIL)).isEqualTo("customer77@mego.vn");
        assertThat(forwardedHeaders.get().getFirst(JwtAuthenticationGlobalFilter.HEADER_INTERNAL_TOKEN)).isNull();
        assertThat(forwardedHeaders.get().getFirst(JwtAuthenticationGlobalFilter.HEADER_REQUEST_ID)).isNotBlank();
        assertThat(exchange.getResponse().getHeaders().getFirst(JwtAuthenticationGlobalFilter.HEADER_REQUEST_ID))
                .isEqualTo(forwardedHeaders.get().getFirst(JwtAuthenticationGlobalFilter.HEADER_REQUEST_ID));
    }

    @Test
    void shouldRejectLegacyTokenWithoutUserIdClaim() {
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        String legacyToken = Jwts.builder()
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 60000))
                .claim("email", "old@mego.vn")
                .claim("authorities", "ROLE_CUSTOMER")
                .signWith(key)
                .compact();

        MockServerHttpRequest request = MockServerHttpRequest
                .get("/api/customer/profile")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + legacyToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain chain = ex -> Mono.empty();
        jwtFilter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldAllowAnonymousTrackingEventAndEnforceAdminOnTrackingStats() {
        // 1. Anonymous POST /api/tracking/events -> allowed
        AtomicBoolean passedChain = new AtomicBoolean(false);
        MockServerWebExchange anonExchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/tracking/events").build());
        jwtFilter.filter(anonExchange, ex -> {
            passedChain.set(true);
            return Mono.empty();
        }).block();
        assertThat(passedChain.get()).isTrue();

        // 2. CUSTOMER GET /api/tracking/stats/overview -> 403 Forbidden
        String customerToken = buildToken(42L, "customer@mego.vn", "CUSTOMER");
        MockServerWebExchange customerStatsEx = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/tracking/stats/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .build());
        jwtFilter.filter(customerStatsEx, ex -> Mono.empty()).block();
        assertThat(customerStatsEx.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // 3. ADMIN GET /api/tracking/stats/overview -> allowed
        String adminToken = buildToken(1L, "admin@mego.vn", "ADMIN");
        AtomicBoolean adminPassed = new AtomicBoolean(false);
        MockServerWebExchange adminStatsEx = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/tracking/stats/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .build());
        jwtFilter.filter(adminStatsEx, ex -> {
            adminPassed.set(true);
            return Mono.empty();
        }).block();
        assertThat(adminPassed.get()).isTrue();
    }

    private String buildToken(Long userId, String email, String role) {
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .setSubject(String.valueOf(userId))
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 60000))
                .claim("userId", userId)
                .claim("email", email)
                .claim("role", role)
                .claim("authorities", "ROLE_" + role)
                .signWith(key)
                .compact();
    }
}
