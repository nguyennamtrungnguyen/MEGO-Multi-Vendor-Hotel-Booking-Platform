package com.mego.gateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

/**
 * Global Filter xác thực JWT tập trung tại API Gateway:
 * <ul>
 *   <li>Chặn tuyệt đối mọi truy cập từ bên ngoài vào {@code /internal/**}.</li>
 *   <li>Loại bỏ (strip) các header nội bộ do client cố tình giả mạo ({@code X-User-Id}, {@code X-User-Role}, {@code X-User-Email}, {@code X-Internal-Token}).</li>
 *   <li>Verify JWT bằng {@code JWT_SECRET} dùng chung, trích xuất {@code userId}, {@code role}, {@code email} và gắn vào header gửi xuống service nội bộ.</li>
 *   <li>Kiểm tra phân quyền cho {@code /api/tracking/stats/**} (chỉ ADMIN) và {@code /api/tracking/users/{userId}/**} (chính chủ hoặc ADMIN).</li>
 * </ul>
 */
@Component
public class JwtAuthenticationGlobalFilter implements GlobalFilter, Ordered {

    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USER_ROLE = "X-User-Role";
    public static final String HEADER_USER_EMAIL = "X-User-Email";
    public static final String HEADER_INTERNAL_TOKEN = "X-Internal-Token";
    public static final String HEADER_REQUEST_ID = "X-Request-Id";

    @Value("${jwt.secret}")
    private String secretKey;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        HttpMethod method = request.getMethod();

        // 0. Gắn Correlation ID (X-Request-Id) xuyên suốt từ Gateway -> Service -> Response
        String existingReqId = request.getHeaders().getFirst(HEADER_REQUEST_ID);
        final String requestId = (existingReqId != null && !existingReqId.isBlank())
                ? existingReqId.trim()
                : java.util.UUID.randomUUID().toString();
        exchange.getResponse().getHeaders().set(HEADER_REQUEST_ID, requestId);

        // 1. Cho phép preflight OPTIONS đi qua để CorsWebFilter xử lý
        if (HttpMethod.OPTIONS.equals(method)) {
            return chain.filter(exchange);
        }

        // 2. Chặn tuyệt đối truy cập từ bên ngoài vào /internal/**
        if (path != null && (path.equals("/internal") || path.startsWith("/internal/"))) {
            return writeJsonError(exchange.getResponse(), HttpStatus.FORBIDDEN,
                    "Forbidden", "API nội bộ (/internal/**) không được phép truy cập qua Gateway");
        }

        // 3. Luôn loại bỏ các header định danh nội bộ từ phía client để chống spoofing, giữ/gắn X-Request-Id
        ServerHttpRequest sanitizedRequest = request.mutate()
                .headers(headers -> {
                    headers.remove(HEADER_USER_ID);
                    headers.remove(HEADER_USER_ROLE);
                    headers.remove(HEADER_USER_EMAIL);
                    headers.remove(HEADER_INTERNAL_TOKEN);
                    headers.set(HEADER_REQUEST_ID, requestId);
                })
                .build();

        String authHeader = sanitizedRequest.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

        // 4. Nếu client có gửi Bearer Token -> Verify ngay tại Gateway
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            try {
                SecretKey key = Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
                Claims claims = Jwts.parserBuilder()
                        .setSigningKey(key)
                        .build()
                        .parseClaimsJws(token)
                        .getBody();

                Long userId = extractUserId(claims.get("userId"));
                if (userId == null) {
                    return writeJsonError(exchange.getResponse(), HttpStatus.UNAUTHORIZED,
                            "Unauthorized", "Token phiên bản cũ thiếu thông tin định danh (userId), vui lòng đăng nhập lại");
                }

                String email = claims.get("email") != null ? String.valueOf(claims.get("email")) : "";
                String role = extractRole(claims);

                // Kiểm tra RBAC cho các API thống kê và lịch sử xem của tracking-service
                if (path != null && path.startsWith("/api/tracking/stats")) {
                    if (!"ADMIN".equalsIgnoreCase(role)) {
                        return writeJsonError(exchange.getResponse(), HttpStatus.FORBIDDEN,
                                "Forbidden", "Chỉ ADMIN mới có quyền truy cập thống kê hành vi người dùng");
                    }
                } else if (path != null && path.startsWith("/api/tracking/users/")) {
                    Long targetUserId = extractTargetUserIdFromTrackingPath(path);
                    if (targetUserId != null && !"ADMIN".equalsIgnoreCase(role) && !targetUserId.equals(userId)) {
                        return writeJsonError(exchange.getResponse(), HttpStatus.FORBIDDEN,
                                "Forbidden", "Chỉ chính chủ hoặc ADMIN mới được xem lịch sử hoạt động này");
                    }
                }

                ServerHttpRequest authenticatedRequest = sanitizedRequest.mutate()
                        .header(HEADER_USER_ID, String.valueOf(userId))
                        .header(HEADER_USER_ROLE, role)
                        .header(HEADER_USER_EMAIL, email)
                        .build();

                return chain.filter(exchange.mutate().request(authenticatedRequest).build());

            } catch (ExpiredJwtException e) {
                return writeJsonError(exchange.getResponse(), HttpStatus.UNAUTHORIZED,
                        "Unauthorized", "Token đã hết hạn, vui lòng đăng nhập lại");
            } catch (SignatureException | MalformedJwtException e) {
                return writeJsonError(exchange.getResponse(), HttpStatus.UNAUTHORIZED,
                        "Unauthorized", "Token không hợp lệ");
            } catch (Exception e) {
                return writeJsonError(exchange.getResponse(), HttpStatus.UNAUTHORIZED,
                        "Unauthorized", "Lỗi xác thực token tại Gateway");
            }
        }

        // 5. Không có Bearer Token -> kiểm tra xem endpoint có bắt buộc đăng nhập hay không
        if (isPublicOrOptionalAuthEndpoint(path, method)) {
            return chain.filter(exchange.mutate().request(sanitizedRequest).build());
        }

        return writeJsonError(exchange.getResponse(), HttpStatus.UNAUTHORIZED,
                "Unauthorized", "Vui lòng đăng nhập để thực hiện thao tác này");
    }

    private boolean isPublicOrOptionalAuthEndpoint(String path, HttpMethod method) {
        if (path == null) {
            return false;
        }
        // Đặt phòng qua chatbox, xem thống kê tracking và lịch sử xem của user bắt buộc phải có JWT
        if (path.equals("/api/chat/book")
                || path.startsWith("/api/chat/book/")
                || path.startsWith("/api/tracking/stats")
                || path.startsWith("/api/tracking/users/")) {
            return false;
        }
        if (path.startsWith("/actuator/")
                || path.startsWith("/uploads/")
                || path.startsWith("/api/auth/")
                || path.startsWith("/api/upload/")
                || path.equals("/api/chat")
                || path.startsWith("/api/chat/")
                || path.startsWith("/api/hotels/vector-search")
                || path.equals("/api/tracking/events")
                || path.startsWith("/api/tracking/events/")
                || path.startsWith("/api/customer/")
                || path.startsWith("/api/partner/")
                || path.startsWith("/api/admin/")) {
            return true;
        }
        if (HttpMethod.GET.equals(method)) {
            return path.startsWith("/api/public/")
                    || path.equals("/api/hotels")
                    || path.startsWith("/api/hotels/")
                    || path.equals("/api/destinations")
                    || path.startsWith("/api/destinations/")
                    || path.equals("/api/amenities")
                    || path.startsWith("/api/amenities/")
                    || path.equals("/api/room-types")
                    || path.startsWith("/api/room-types/");
        }
        return false;
    }

    private Long extractTargetUserIdFromTrackingPath(String path) {
        // /api/tracking/users/{userId}/recent-views
        String prefix = "/api/tracking/users/";
        if (!path.startsWith(prefix)) {
            return null;
        }
        String rest = path.substring(prefix.length());
        int slashIdx = rest.indexOf('/');
        String idSegment = slashIdx >= 0 ? rest.substring(0, slashIdx) : rest;
        try {
            return Long.parseLong(idSegment.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private Long extractUserId(Object rawUserId) {
        if (rawUserId instanceof Number number) {
            return number.longValue();
        }
        if (rawUserId instanceof String str && !str.isBlank()) {
            try {
                return Long.parseLong(str.trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }

    private String extractRole(Claims claims) {
        Object roleObj = claims.get("role");
        if (roleObj != null && !String.valueOf(roleObj).isBlank()) {
            String r = String.valueOf(roleObj).trim();
            return r.startsWith("ROLE_") ? r.substring(5) : r;
        }
        Object authObj = claims.get("authorities");
        if (authObj != null && !String.valueOf(authObj).isBlank()) {
            String first = String.valueOf(authObj).split(",")[0].trim();
            return first.startsWith("ROLE_") ? first.substring(5) : first;
        }
        return "CUSTOMER";
    }

    private Mono<Void> writeJsonError(ServerHttpResponse response,
                                      HttpStatus status,
                                      String error,
                                      String message) {
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = String.format(
                "{\"status\":%d,\"error\":\"%s\",\"message\":\"%s\"}",
                status.value(), error, message
        );
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
