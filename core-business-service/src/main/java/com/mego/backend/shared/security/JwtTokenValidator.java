package com.mego.backend.shared.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/**
 * Filter xác thực tập trung cho {@code core-business-service}:
 * <ol>
 *   <li>Với các đường dẫn {@code /internal/**}: bắt buộc kiểm tra header {@code X-Internal-Token}.</li>
 *   <li>Khi đi qua API Gateway: đọc trực tiếp {@code X-User-Id}, {@code X-User-Role}, {@code X-User-Email} đã được Gateway xác thực.</li>
 *   <li>Khi gọi trực tiếp trong test nội bộ: hỗ trợ fallback kiểm tra {@code Authorization: Bearer <jwt>}.</li>
 * </ol>
 */
@Component
public class JwtTokenValidator extends OncePerRequestFilter {

    @Value("${jwt.secret}")
    private String secretKey;

    @Value("${app.internal.token:}")
    private String internalToken;

    /**
     * Lọc mỗi HTTP request để thiết lập SecurityContext từ X-Internal-Token, bộ header của API Gateway hoặc Bearer JWT.
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        String path = request.getRequestURI();

        // 1. Bảo vệ nghiêm ngặt các API nội bộ (/internal/**) bằng X-Internal-Token
        if (path != null && path.startsWith("/internal/")) {
            String providedToken = request.getHeader(JWT_CONSTANT.HEADER_INTERNAL_TOKEN);
            if (!isValidInternalToken(providedToken)) {
                sendForbidden(response, "Truy cập nội bộ bị từ chối: X-Internal-Token không hợp lệ hoặc bị thiếu");
                return;
            }
            UsernamePasswordAuthenticationToken internalAuth = new UsernamePasswordAuthenticationToken(
                    "internal-service",
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_INTERNAL_SERVICE"))
            );
            SecurityContextHolder.getContext().setAuthentication(internalAuth);
            filterChain.doFilter(request, response);
            return;
        }

        // 2. Ưu tiên đọc thông tin định danh đã được API Gateway xác thực và chuyển xuống qua Header
        String gatewayUserId = request.getHeader(JWT_CONSTANT.HEADER_USER_ID);
        if (gatewayUserId != null && !gatewayUserId.isBlank()) {
            Long userId;
            try {
                userId = Long.parseLong(gatewayUserId.trim());
            } catch (NumberFormatException ex) {
                sendUnauthorized(response, "Header X-User-Id không hợp lệ");
                return;
            }

            String gatewayRole = request.getHeader(JWT_CONSTANT.HEADER_USER_ROLE);
            String gatewayEmail = request.getHeader(JWT_CONSTANT.HEADER_USER_EMAIL);
            String principal = (gatewayEmail != null && !gatewayEmail.isBlank())
                    ? gatewayEmail.trim()
                    : String.valueOf(userId);

            List<GrantedAuthority> authorities = buildAuthorities(gatewayRole);
            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(principal, null, authorities);
            authentication.setDetails(userId);
            SecurityContextHolder.getContext().setAuthentication(authentication);

            filterChain.doFilter(request, response);
            return;
        }

        // 3. Fallback: Kiểm tra trực tiếp JWT trong header Authorization (hỗ trợ test nội bộ)
        String authHeader = request.getHeader(JWT_CONSTANT.JWT_HEADER);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String jwt = authHeader.substring(7);
        try {
            SecretKey key = Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(key)
                    .build()
                    .parseClaimsJws(jwt)
                    .getBody();

            String email = claims.get("email") != null ? String.valueOf(claims.get("email")) : claims.getSubject();
            String authoritiesStr = claims.get("authorities") != null
                    ? String.valueOf(claims.get("authorities"))
                    : String.valueOf(claims.getOrDefault("role", "ROLE_CUSTOMER"));

            Long userId = extractUserId(claims.get("userId"));
            List<GrantedAuthority> auths = AuthorityUtils.commaSeparatedStringToAuthorityList(authoritiesStr);

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(email, null, auths);
            authentication.setDetails(userId);
            SecurityContextHolder.getContext().setAuthentication(authentication);

        } catch (ExpiredJwtException e) {
            sendUnauthorized(response, "Token đã hết hạn, vui lòng đăng nhập lại");
            return;
        } catch (SignatureException | MalformedJwtException e) {
            sendUnauthorized(response, "Token không hợp lệ");
            return;
        } catch (Exception e) {
            sendUnauthorized(response, "Lỗi xác thực token");
            return;
        }

        filterChain.doFilter(request, response);
    }

    /**
     * So sánh an toàn theo thời gian hằng số (constant-time) giữa khóa X-Internal-Token gửi lên và khóa cấu hình nội bộ.
     */
    private boolean isValidInternalToken(String providedToken) {
        if (internalToken == null || internalToken.isBlank() || providedToken == null || providedToken.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(
                internalToken.getBytes(StandardCharsets.UTF_8),
                providedToken.trim().getBytes(StandardCharsets.UTF_8)
        );
    }

    /**
     * Trích xuất an toàn mã số nguyên userId từ giá trị claim trong JWT.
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
     * Chuyển chuỗi role từ header X-User-Role thành danh sách quyền chuẩn của Spring Security (gồm cả dạng có và không có tiền tố ROLE_).
     */
    private List<GrantedAuthority> buildAuthorities(String roleHeader) {
        List<GrantedAuthority> list = new ArrayList<>();
        if (roleHeader == null || roleHeader.isBlank()) {
            list.add(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
            return list;
        }
        for (String part : roleHeader.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                if (trimmed.startsWith("ROLE_")) {
                    list.add(new SimpleGrantedAuthority(trimmed));
                    list.add(new SimpleGrantedAuthority(trimmed.substring(5)));
                } else {
                    list.add(new SimpleGrantedAuthority("ROLE_" + trimmed));
                    list.add(new SimpleGrantedAuthority(trimmed));
                }
            }
        }
        return list;
    }

    /**
     * Trả về phản hồi lỗi JSON mã HTTP 401 Unauthorized khi token hết hạn hoặc không hợp lệ.
     */
    private void sendUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(
                "{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"" + message + "\"}"
        );
    }

    /**
     * Trả về phản hồi lỗi JSON mã HTTP 403 Forbidden khi bị từ chối quyền gọi API nội bộ.
     */
    private void sendForbidden(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(
                "{\"status\":403,\"error\":\"Forbidden\",\"message\":\"" + message + "\"}"
        );
    }
}
