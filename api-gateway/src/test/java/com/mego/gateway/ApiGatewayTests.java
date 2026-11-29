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
                .header(JwtAuthenticationGlobalFilter.HEADER_USER_ROLE, "ADMIN")
                .header(JwtAuthenticationGlobalFilter.HEADER_PARTNER_ID, "888888")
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
        assertThat(forwardedHeaders.get().getFirst(JwtAuthenticationGlobalFilter.HEADER_PARTNER_ID)).isNull();
        assertThat(forwardedHeaders.get().getFirst(JwtAuthenticationGlobalFilter.HEADER_USER_EMAIL)).isEqualTo("customer77@mego.vn");
        assertThat(forwardedHeaders.get().getFirst(JwtAuthenticationGlobalFilter.HEADER_INTERNAL_TOKEN)).isNull();
        assertThat(forwardedHeaders.get().getFirst(JwtAuthenticationGlobalFilter.HEADER_REQUEST_ID)).isNotBlank();
        assertThat(exchange.getResponse().getHeaders().getFirst(JwtAuthenticationGlobalFilter.HEADER_REQUEST_ID))
                .isEqualTo(forwardedHeaders.get().getFirst(JwtAuthenticationGlobalFilter.HEADER_REQUEST_ID));
    }

    @Test
    void shouldEnforceRoleBasedAccessControlOnChatAndVectorSyncEndpoints() {
        String customerToken = buildToken(10L, "customer@mego.vn", "CUSTOMER");
        String partnerToken = buildPartnerToken(20L, "partner@mego.vn", 205L);
        String adminToken = buildToken(1L, "admin@mego.vn", "ADMIN");

        // 1. /api/chat/book -> 401 no token, 403 PARTNER/ADMIN, allowed CUSTOMER
        assertStatus(MockServerHttpRequest.post("/api/chat/book").build(), HttpStatus.UNAUTHORIZED);
        assertStatus(MockServerHttpRequest.post("/api/chat/book")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + partnerToken).build(), HttpStatus.FORBIDDEN);
        assertStatus(MockServerHttpRequest.post("/api/chat/book")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken).build(), HttpStatus.FORBIDDEN);
        assertAllowed(MockServerHttpRequest.post("/api/chat/book")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken).build());

        // 2. /api/hotels/vector-search/sync -> 401 no token, 403 CUSTOMER/PARTNER, allowed ADMIN
        assertStatus(MockServerHttpRequest.post("/api/hotels/vector-search/sync").build(), HttpStatus.UNAUTHORIZED);
        assertStatus(MockServerHttpRequest.post("/api/hotels/vector-search/sync")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken).build(), HttpStatus.FORBIDDEN);
        assertStatus(MockServerHttpRequest.post("/api/hotels/vector-search/sync")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + partnerToken).build(), HttpStatus.FORBIDDEN);
        assertAllowed(MockServerHttpRequest.post("/api/hotels/vector-search/sync")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken).build());

        // 3. /api/chat/customer/** -> allowed anonymous (spoofed headers stripped), allowed CUSTOMER, 403 PARTNER/ADMIN
        AtomicReference<HttpHeaders> anonHeaders = new AtomicReference<>();
        MockServerWebExchange anonCustomerChat = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/chat/customer")
                        .header(JwtAuthenticationGlobalFilter.HEADER_USER_ID, "1")
                        .header(JwtAuthenticationGlobalFilter.HEADER_USER_ROLE, "ADMIN")
                        .header(JwtAuthenticationGlobalFilter.HEADER_PARTNER_ID, "99")
                        .build());
        jwtFilter.filter(anonCustomerChat, ex -> {
            anonHeaders.set(ex.getRequest().getHeaders());
            return Mono.empty();
        }).block();
        assertThat(anonHeaders.get()).isNotNull();
        assertThat(anonHeaders.get().getFirst(JwtAuthenticationGlobalFilter.HEADER_USER_ID)).isNull();
        assertThat(anonHeaders.get().getFirst(JwtAuthenticationGlobalFilter.HEADER_USER_ROLE)).isNull();
        assertThat(anonHeaders.get().getFirst(JwtAuthenticationGlobalFilter.HEADER_PARTNER_ID)).isNull();

        assertAllowed(MockServerHttpRequest.post("/api/chat/customer/message")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken).build());
        assertStatus(MockServerHttpRequest.post("/api/chat/customer/message")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + partnerToken).build(), HttpStatus.FORBIDDEN);
        assertStatus(MockServerHttpRequest.post("/api/chat/customer/message")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken).build(), HttpStatus.FORBIDDEN);

        // 4. /api/chat/partner/** -> 401 no token, 403 CUSTOMER/ADMIN, allowed PARTNER with X-Partner-Id attached
        assertStatus(MockServerHttpRequest.post("/api/chat/partner").build(), HttpStatus.UNAUTHORIZED);
        assertStatus(MockServerHttpRequest.post("/api/chat/partner")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken).build(), HttpStatus.FORBIDDEN);
        assertStatus(MockServerHttpRequest.post("/api/chat/partner")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken).build(), HttpStatus.FORBIDDEN);

        AtomicReference<HttpHeaders> partnerHeaders = new AtomicReference<>();
        MockServerWebExchange partnerChatEx = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/chat/partner/ask")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + partnerToken)
                        .header(JwtAuthenticationGlobalFilter.HEADER_PARTNER_ID, "999999")
                        .build());
        jwtFilter.filter(partnerChatEx, ex -> {
            partnerHeaders.set(ex.getRequest().getHeaders());
            return Mono.empty();
        }).block();
        assertThat(partnerHeaders.get()).isNotNull();
        assertThat(partnerHeaders.get().getFirst(JwtAuthenticationGlobalFilter.HEADER_USER_ID)).isEqualTo("20");
        assertThat(partnerHeaders.get().getFirst(JwtAuthenticationGlobalFilter.HEADER_USER_ROLE)).isEqualTo("PARTNER");
        assertThat(partnerHeaders.get().getFirst(JwtAuthenticationGlobalFilter.HEADER_PARTNER_ID)).isEqualTo("205");

        // 5. /api/chat/admin/** -> 401 no token, 403 CUSTOMER/PARTNER, allowed ADMIN
        assertStatus(MockServerHttpRequest.post("/api/chat/admin").build(), HttpStatus.UNAUTHORIZED);
        assertStatus(MockServerHttpRequest.post("/api/chat/admin")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken).build(), HttpStatus.FORBIDDEN);
        assertStatus(MockServerHttpRequest.post("/api/chat/admin")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + partnerToken).build(), HttpStatus.FORBIDDEN);
        assertAllowed(MockServerHttpRequest.post("/api/chat/admin/insights")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken).build());
    }

    private void assertStatus(MockServerHttpRequest request, HttpStatus expectedStatus) {
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        AtomicBoolean passed = new AtomicBoolean(false);
        jwtFilter.filter(exchange, ex -> {
            passed.set(true);
            return Mono.empty();
        }).block();
        assertThat(passed.get()).isFalse();
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(expectedStatus);
    }

    private void assertAllowed(MockServerHttpRequest request) {
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        AtomicBoolean passed = new AtomicBoolean(false);
        jwtFilter.filter(exchange, ex -> {
            passed.set(true);
            return Mono.empty();
        }).block();
        assertThat(passed.get()).isTrue();
    }

    private String buildPartnerToken(Long userId, String email, Long partnerId) {
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .setSubject(String.valueOf(userId))
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 60000))
                .claim("userId", userId)
                .claim("partnerId", partnerId)
                .claim("email", email)
                .claim("role", "PARTNER")
                .claim("authorities", "ROLE_PARTNER")
                .signWith(key)
                .compact();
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
