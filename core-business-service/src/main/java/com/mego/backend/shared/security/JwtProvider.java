package com.mego.backend.shared.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;

/**
 * Tạo và parse JWT token cho hệ thống MeGo.
 * Secret key được inject từ biến môi trường {@code JWT_SECRET} qua {@code jwt.secret}.
 */
@Component
public class JwtProvider {

    @Value("${jwt.secret}")
    private String secretKey;

    @Value("${jwt.expiration-ms:86400000}")
    private long expirationMs;

    /**
     * Sinh JWT token đầy đủ thông tin định danh cho kiến trúc Microservices.
     * Payload chứa: userId, email, role, authorities, iat, exp.
     */
    public String generateToken(Authentication auth, Long userId, String role) {
        SecretKey key = Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
        String authorities = populateAuthorities(auth.getAuthorities());
        String resolvedRole = (role != null && !role.isBlank()) ? role : extractPrimaryRole(authorities);

        JwtBuilder builder = Jwts.builder()
                .setSubject(userId != null ? String.valueOf(userId) : auth.getName())
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + expirationMs))
                .claim("email", auth.getName())
                .claim("authorities", authorities)
                .claim("role", resolvedRole);

        if (userId != null) {
            builder.claim("userId", userId);
        }

        return builder.signWith(key).compact();
    }

    /**
     * Hàm nạp chồng sinh JWT token từ thông tin xác thực và userId (tự động lấy role chính từ authorities).
     */
    public String generateToken(Authentication auth, Long userId) {
        return generateToken(auth, userId, null);
    }

    /**
     * Hàm nạp chồng sinh JWT token trực tiếp từ đối tượng Authentication của Spring Security.
     */
    public String generateToken(Authentication auth) {
        Long userId = (auth.getDetails() instanceof Long id) ? id : null;
        return generateToken(auth, userId, null);
    }

    /**
     * Giải mã JWT và trích xuất địa chỉ email của người dùng từ claim `email`.
     */
    public String getEmailFromJwtToken(String jwt) {
        Claims claims = parseClaims(jwt);
        return String.valueOf(claims.get("email"));
    }

    /**
     * Giải mã JWT và trích xuất mã định danh số nguyên `userId` của người dùng.
     */
    public Long getUserIdFromJwtToken(String jwt) {
        Claims claims = parseClaims(jwt);
        Object rawUserId = claims.get("userId");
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
     * Giải mã JWT và trích xuất vai trò chính (`role`) của người dùng.
     */
    public String getRoleFromJwtToken(String jwt) {
        Claims claims = parseClaims(jwt);
        Object role = claims.get("role");
        if (role != null && !String.valueOf(role).isBlank()) {
            return String.valueOf(role);
        }
        return extractPrimaryRole(String.valueOf(claims.get("authorities")));
    }

    /**
     * Kiểm tra chữ ký HMAC-SHA256 của chuỗi JWT và trả về toàn bộ tập dữ liệu Claims bên trong.
     */
    private Claims parseClaims(String jwt) {
        if (jwt != null && jwt.startsWith("Bearer ")) {
            jwt = jwt.substring(7);
        }
        SecretKey key = Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
        return Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(jwt)
                .getBody();
    }

    /**
     * Nối danh sách quyền GrantedAuthority thành chuỗi phân cách bởi dấu phẩy để nhúng vào JWT.
     */
    private String populateAuthorities(Collection<? extends GrantedAuthority> authorities) {
        Set<String> auths = new HashSet<>();
        for (GrantedAuthority authority : authorities) {
            auths.add(authority.getAuthority());
        }
        return String.join(",", auths);
    }

    /**
     * Tách tên role chính (bỏ tiền tố `ROLE_` nếu có) từ chuỗi danh sách quyền hạn.
     */
    private String extractPrimaryRole(String authorities) {
        if (authorities == null || authorities.isBlank()) {
            return "CUSTOMER";
        }
        String first = authorities.split(",")[0].trim();
        return first.startsWith("ROLE_") ? first.substring(5) : first;
    }
}
