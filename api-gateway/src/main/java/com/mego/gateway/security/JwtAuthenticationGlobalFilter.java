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
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Global Filter xác thực JWT và phân quyền RBAC tập trung tại API Gateway:
 * <ul>
 *   <li>Chặn tuyệt đối mọi truy cập từ bên ngoài vào {@code /internal/**}.</li>
 *   <li>Loại bỏ (strip) mọi header định danh nội bộ do client gửi lên ({@code X-User-Id}, {@code X-User-Role}, {@code X-Partner-Id}, {@code X-User-Email}, {@code X-Internal-Token}).</li>
 *   <li>Verify JWT bằng {@code JWT_SECRET} dùng chung, trích xuất {@code userId}, {@code role}, {@code email} và gắn vào header gửi xuống service nội bộ.</li>
 *   <li>Với {@code PARTNER}, gắn thêm {@code X-Partner-Id} (lấy từ claim JWT hoặc truy vấn {@code core-business-service} nếu JWT chưa có).</li>
 *   <li>Thực thi phân quyền RBAC cho các route AI Chat, Vector Search Sync và Tracking (401 nếu chưa đăng nhập, 403 nếu sai role).</li>
 * </ul>
 */
@Component
public class JwtAuthenticationGlobalFilter implements GlobalFilter, Ordered {

    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USER_ROLE = "X-User-Role";
    public static final String HEADER_PARTNER_ID = "X-Partner-Id";
    public static final String HEADER_USER_EMAIL = "X-User-Email";
    public static final String HEADER_INTERNAL_TOKEN = "X-Internal-Token";
    public static final String HEADER_REQUEST_ID = "X-Request-Id";

    @Value("${jwt.secret}")
    private String secretKey;

    @Value("${services.core.uri:http://localhost:8081}")
    private String coreServiceUri = "http://localhost:8081";

    private final WebClient webClient = WebClient.builder().build();
    private final Map<Long, String> partnerIdCache = new ConcurrentHashMap<>();

    /**
     * Hàm lọc chính chạy cho mọi HTTP request đi qua Gateway:
     * gắn mã vết X-Request-Id, chặn /internal/**, xóa header giả mạo, xác thực JWT, kiểm tra RBAC và gắn X-User-* xuống dưới.
     */
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) { 
        //Mono: Đại diện cho một luồng dữ liệu có thể phát ra tối đa 1 giá trị.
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

        // 3. Luôn xóa mọi header định danh nội bộ từ phía client để chống spoofing
        ServerHttpRequest sanitizedRequest = request.mutate()
                .headers(headers -> {
                    headers.remove(HEADER_USER_ID);
                    headers.remove(HEADER_USER_ROLE);
                    headers.remove(HEADER_PARTNER_ID);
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

                // 4.1 Kiểm tra phân quyền RBAC theo đường dẫn (sai role -> 403 Forbidden)
                Mono<Void> rbacRejection = checkRoleAuthorization(exchange.getResponse(), path, role, userId);
                if (rbacRejection != null) {
                    return rbacRejection;
                }

                // 4.2 Nếu là PARTNER -> gắn thêm X-Partner-Id (từ JWT hoặc từ core-business-service)
                if (isPartnerRole(role)) {
                    Long claimPartnerId = extractPartnerIdFromClaims(claims);
                    return resolvePartnerId(userId, email, role, claimPartnerId, requestId)
                            .flatMap(partnerId -> {
                                ServerHttpRequest.Builder reqBuilder = sanitizedRequest.mutate()
                                        .header(HEADER_USER_ID, String.valueOf(userId))
                                        .header(HEADER_USER_ROLE, "PARTNER")
                                        .header(HEADER_USER_EMAIL, email);
                                if (partnerId != null && !partnerId.isBlank()) {
                                    reqBuilder.header(HEADER_PARTNER_ID, partnerId);
                                }
                                return chain.filter(exchange.mutate().request(reqBuilder.build()).build());
                            });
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

        // 5. Không có Bearer Token -> kiểm tra xem endpoint có cho phép khách chưa đăng nhập hay không
        if (isPublicOrOptionalAuthEndpoint(path, method)) {
            return chain.filter(exchange.mutate().request(sanitizedRequest).build());
        }

        return writeJsonError(exchange.getResponse(), HttpStatus.UNAUTHORIZED,
                "Unauthorized", "Vui lòng đăng nhập để thực hiện thao tác này");
    }

    /**
     * Kiểm tra phân quyền RBAC khi người dùng ĐÃ đăng nhập hợp lệ.
     * Trả về {@code null} nếu hợp lệ, hoặc {@link Mono} lỗi 403 Forbidden nếu sai role.
     */
    private Mono<Void> checkRoleAuthorization(ServerHttpResponse response, String path, String role, Long userId) {
        if (path == null) {
            return null;
        }

        // 1. /api/chat/book -> chỉ ROLE_CUSTOMER
        if (isPathMatch(path, "/api/chat/book")) {
            if (!isCustomerRole(role)) {
                return writeJsonError(response, HttpStatus.FORBIDDEN,
                        "Forbidden", "Chỉ khách hàng (ROLE_CUSTOMER) mới được phép đặt phòng qua chatbot");
            }
            return null;
        }

        // 2. /api/hotels/vector-search/sync -> chỉ ROLE_ADMIN
        if (isPathMatch(path, "/api/hotels/vector-search/sync")) {
            if (!isAdminRole(role)) {
                return writeJsonError(response, HttpStatus.FORBIDDEN,
                        "Forbidden", "Chỉ quản trị viên (ROLE_ADMIN) mới có quyền đồng bộ Vector Database");
            }
            return null;
        }

        // 3. /api/chat/customer/** -> chỉ ROLE_CUSTOMER (hoặc khách chưa đăng nhập ở nhánh không token)
        if (isPathMatch(path, "/api/chat/customer")) {
            if (!isCustomerRole(role)) {
                return writeJsonError(response, HttpStatus.FORBIDDEN,
                        "Forbidden", "Endpoint /api/chat/customer/** chỉ dành cho khách hàng (ROLE_CUSTOMER)");
            }
            return null;
        }

        // 4. /api/chat/partner/** -> chỉ ROLE_PARTNER
        if (isPathMatch(path, "/api/chat/partner")) {
            if (!isPartnerRole(role)) {
                return writeJsonError(response, HttpStatus.FORBIDDEN,
                        "Forbidden", "Chỉ đối tác (ROLE_PARTNER) mới có quyền truy cập trợ lý AI Partner");
            }
            return null;
        }

        // 5. /api/chat/admin/** -> chỉ ROLE_ADMIN
        if (isPathMatch(path, "/api/chat/admin")) {
            if (!isAdminRole(role)) {
                return writeJsonError(response, HttpStatus.FORBIDDEN,
                        "Forbidden", "Chỉ quản trị viên (ROLE_ADMIN) mới có quyền truy cập trợ lý AI Admin");
            }
            return null;
        }

        // 6. Các luật phân quyền hiện có của tracking-service
        if (path.startsWith("/api/tracking/stats")) {
            if (!isAdminRole(role)) {
                return writeJsonError(response, HttpStatus.FORBIDDEN,
                        "Forbidden", "Chỉ ADMIN mới có quyền truy cập thống kê hành vi người dùng");
            }
        } else if (path.startsWith("/api/tracking/users/")) {
            Long targetUserId = extractTargetUserIdFromTrackingPath(path);
            if (targetUserId != null && !isAdminRole(role) && !targetUserId.equals(userId)) {
                return writeJsonError(response, HttpStatus.FORBIDDEN,
                        "Forbidden", "Chỉ chính chủ hoặc ADMIN mới được xem lịch sử hoạt động này");
            }
        }

        return null;
    }

    /**
     * Kiểm tra danh sách các đường dẫn công khai hoặc không bắt buộc đăng nhập (khách vãng lai vẫn gọi được).
     */
    private boolean isPublicOrOptionalAuthEndpoint(String path, HttpMethod method) {
        if (path == null) {
            return false;
        }
        // Các endpoint bắt buộc đăng nhập (trả 401 nếu không có Bearer token):
        // - /api/chat/book
        // - /api/chat/partner/**
        // - /api/chat/admin/**
        // - /api/hotels/vector-search/sync
        // - /api/tracking/stats/** và /api/tracking/users/**
        if (isPathMatch(path, "/api/chat/book")
                || isPathMatch(path, "/api/chat/partner")
                || isPathMatch(path, "/api/chat/admin")
                || isPathMatch(path, "/api/hotels/vector-search/sync")
                || path.startsWith("/api/tracking/stats")
                || path.startsWith("/api/tracking/users/")) {
            return false;
        }
        // /api/chat, /api/chat/health, /api/chat/customer/** cho phép cả khách chưa đăng nhập (vãng lai)
        if (path.startsWith("/actuator/")
                || path.startsWith("/uploads/")
                || path.startsWith("/api/auth/")
                || path.startsWith("/api/upload/")
                || path.equals("/api/chat")
                || path.equals("/api/chat/health")
                || isPathMatch(path, "/api/chat/customer")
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

    /**
     * Kiểm tra đường dẫn request có khớp chính xác hoặc nằm bên trong tiền tố prefix hay không.
     */
    private boolean isPathMatch(String path, String prefix) {
        return path.equals(prefix) || path.startsWith(prefix + "/");
    }

    /**
     * Kiểm tra vai trò người dùng có phải là Khách hàng (CUSTOMER) hay không.
     */
    private boolean isCustomerRole(String role) {
        return "CUSTOMER".equalsIgnoreCase(role) || "ROLE_CUSTOMER".equalsIgnoreCase(role);
    }

    /**
     * Kiểm tra vai trò người dùng có phải là Đối tác hoặc Nhân viên đối tác (PARTNER / PARTNER_STAFF) hay không.
     */
    private boolean isPartnerRole(String role) {
        return "PARTNER".equalsIgnoreCase(role)
                || "ROLE_PARTNER".equalsIgnoreCase(role)
                || "PARTNER_STAFF".equalsIgnoreCase(role)
                || "ROLE_PARTNER_STAFF".equalsIgnoreCase(role);
    }

    /**
     * Kiểm tra vai trò người dùng có phải là Quản trị viên toàn sàn (ADMIN) hay không.
     */
    private boolean isAdminRole(String role) {
        return "ADMIN".equalsIgnoreCase(role) || "ROLE_ADMIN".equalsIgnoreCase(role);
    }

    /**
     * Trích xuất mã hồ sơ đối tác (partnerId / partnerProfileId) từ claims của JWT nếu có sẵn.
     */
    private Long extractPartnerIdFromClaims(Claims claims) {
        Long partnerId = extractUserId(claims.get("partnerId"));
        if (partnerId != null) {
            return partnerId;
        }
        return extractUserId(claims.get("partnerProfileId"));
    }

    /**
     * Lấy {@code partnerId} từ claim JWT nếu có; nếu chưa có thì gọi {@code GET /api/partner/me}
     * trên {@code core-business-service} (kèm cache theo {@code userId}) và fallback về {@code userId}
     * khi chạy độc lập trong môi trường test.
     */
    private Mono<String> resolvePartnerId(Long userId, String email, String role, Long claimPartnerId, String requestId) {
        if (claimPartnerId != null) {
            String val = String.valueOf(claimPartnerId);
            partnerIdCache.put(userId, val);
            return Mono.just(val);
        }
        String cached = partnerIdCache.get(userId);
        if (cached != null && !cached.isBlank()) {
            return Mono.just(cached);
        }
        String url = coreServiceUri + "/api/partner/me";
        return webClient.get()
                .uri(url)
                .header(HEADER_USER_ID, String.valueOf(userId))
                .header(HEADER_USER_ROLE, role)
                .header(HEADER_USER_EMAIL, email != null ? email : "")
                .header(HEADER_REQUEST_ID, requestId)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {})
                .timeout(Duration.ofMillis(1500))
                .mapNotNull(body -> {
                    Object profileId = body.get("partnerProfileId");
                    if (profileId == null) {
                        profileId = body.get("partnerId");
                    }
                    Long parsed = extractUserId(profileId);
                    if (parsed != null) {
                        String resolved = String.valueOf(parsed);
                        partnerIdCache.put(userId, resolved);
                        return resolved;
                    }
                    return null;
                })
                .defaultIfEmpty(String.valueOf(userId))
                .onErrorReturn(String.valueOf(userId));
    }

    /**
     * Bóc tách userId mục tiêu từ đường dẫn /api/tracking/users/{userId}/... để kiểm tra quyền chính chủ.
     */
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

    /**
     * Chuyển đổi an toàn giá trị userId từ kiểu Number hoặc String trong JWT claim sang kiểu Long.
     */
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

    /**
     * Đọc và chuẩn hóa tên vai trò (bỏ tiền tố ROLE_) từ claim 'role' hoặc 'authorities' trong JWT.
     */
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

    /**
     * Ghi phản hồi lỗi định dạng JSON chuẩn (401 Unauthorized / 403 Forbidden) trả trực tiếp về cho client.
     */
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

    /**
     * Thiết lập độ ưu tiên chạy rất sớm (-100) để lọc bảo mật trước khi chuyển tiếp request tới microservice.
     */
    @Override
    public int getOrder() {
        return -100;
    }
}
