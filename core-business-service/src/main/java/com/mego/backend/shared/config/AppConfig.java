package com.mego.backend.shared.config;

import com.mego.backend.shared.security.JwtTokenValidator;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * Cấu hình Spring Security cho MeGo.
 *
 * <h3>Phân quyền endpoint:</h3>
 * <ul>
 *   <li>{@code /api/auth/**}   → public (đăng ký, đăng nhập, verify OTP, resend OTP)</li>
 *   <li>{@code /api/public/**} → public (tìm kiếm khách sạn, xem chi tiết)</li>
 *   <li>{@code GET /api/hotels/**} → public (guest xem thông tin khách sạn)</li>
 *   <li>{@code /api/**}        → yêu cầu JWT hợp lệ</li>
 * </ul>
 *
 * <h3>CORS:</h3>
 * Danh sách origin cho phép đọc từ {@code app.cors.allowed-origins} trong
 * {@code application.properties}. Hỗ trợ credentials vì frontend cần
 * gửi cookie refresh token (nếu dùng sau này).
 */
@Configuration
@EnableWebSecurity
public class AppConfig {

    /**
     * Danh sách origin frontend cho phép.
     * Đọc từ application.properties: {@code app.cors.allowed-origins=http://localhost:3000,...}
     */
    @Value("${app.cors.allowed-origins:http://localhost:3000,http://localhost:5173}")
    private String[] allowedOrigins;

    /**
     * Cấu hình chuỗi bộ lọc bảo mật Spring Security (stateless JWT, phân quyền URL theo Role, xử lý lỗi 401/403 và CORS).
     */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                            JwtTokenValidator jwtTokenValidator) throws Exception {
        http
            // Không dùng session (JWT stateless)
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            // Phân quyền endpoint
            .authorizeHttpRequests(auth -> auth

                // ── Internal Service-to-Service APIs (yêu cầu X-Internal-Token) ─
                .requestMatchers("/internal/**").hasAuthority("ROLE_INTERNAL_SERVICE")

                // ── Public: Auth flow (đăng ký, đăng nhập, OTP) ──────────────
                .requestMatchers("/api/auth/**").permitAll()
                // Upload file: phải đăng nhập (hồ sơ đăng ký đối tác gửi file kèm multipart, không qua đây)
                .requestMatchers("/api/upload/**").authenticated()

                // ── Trợ lý AI Chatbox: Đặt phòng phải đăng nhập, Hỏi đáp mở public ─
                .requestMatchers("/api/chat/book").authenticated()
                .requestMatchers("/api/chat/**").permitAll()

                // ── Public: Tìm kiếm & xem khách sạn (guest không cần login) ─
                .requestMatchers(HttpMethod.GET, "/api/public/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/hotels/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/destinations/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/amenities/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/room-types/**").permitAll()

                // ── Customer APIs: bắt buộc đăng nhập (trừ cấu hình giá dùng ở trang đặt phòng) ─
                .requestMatchers(HttpMethod.GET, "/api/customer/pricing-config").permitAll()
                .requestMatchers(
                        "/api/customer/bookings/bank-transfer",
                        "/api/customer/bookings/*/payment-info",
                        "/api/customer/bookings/*/payment-state",
                        "/api/customer/bookings/*/claim-transfer",
                        "/api/customer/bookings/*/payment-report",
                        "/api/customer/bookings/*/cancel-flow",
                        "/api/customer/promo/validate",
                        "/api/customer/v2/notifications/**"
                ).hasRole("CUSTOMER")
                .requestMatchers("/api/customer/**").authenticated()

                // ── Partner APIs ────────────────────────────────────────────────
                // Đăng ký đối tác: chưa có tài khoản nên phải public
                .requestMatchers(HttpMethod.POST, "/api/partner/applications").permitAll()
                // Chỉ chủ cơ sở (PARTNER): quản lý nhân viên, ví & rút tiền
                .requestMatchers("/api/partner/staff/**", "/api/partner/wallet", "/api/partner/payouts/**", "/api/partner/payout-account")
                    .hasRole("PARTNER")
                // Còn lại: chủ cơ sở hoặc nhân viên; quyền sở hữu dữ liệu kiểm ở service (PartnerAuthHelper)
                .requestMatchers("/api/partner/**").hasAnyRole("PARTNER", "PARTNER_STAFF")

                // ── Admin APIs: chỉ quản trị viên ───────────────────────────────
                .requestMatchers("/api/admin/**").hasRole("ADMIN")

                // ── Mọi /api/** khác → phải có JWT ───────────────────────────
                .requestMatchers("/api/**").authenticated()

                // ── Các request không phải /api/** (actuator, swagger...) ─────
                .anyRequest().permitAll()
            )

            // Chưa đăng nhập → 401 (frontend tự đăng xuất); sai vai trò → 403. Body JSON {message} như các lỗi khác.
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, authException) ->
                    writeJsonError(response, HttpServletResponse.SC_UNAUTHORIZED, "Vui lòng đăng nhập để tiếp tục."))
                .accessDeniedHandler((request, response, accessDeniedException) ->
                    writeJsonError(response, HttpServletResponse.SC_FORBIDDEN, "Bạn không có quyền thực hiện thao tác này."))
            )

            // Thêm JWT filter TRƯỚC BasicAuthenticationFilter
            // JwtTokenValidator đã là @Component → inject trực tiếp, không dùng new
            .addFilterBefore(jwtTokenValidator, BasicAuthenticationFilter.class)

            // Tắt CSRF (REST API dùng JWT, không dùng cookie session)
            .csrf(csrf -> csrf.disable())

            // CORS với danh sách origin cụ thể
            .cors(cors -> cors.configurationSource(corsConfigurationSource()));

        return http.build();
    }

    /**
     * Ghi trực tiếp phản hồi lỗi định dạng JSON UTF-8 (`{"message": "..."}`) vào HttpServletResponse khi chưa đăng nhập hoặc sai quyền.
     */
    private static void writeJsonError(HttpServletResponse response, int status, String message) throws java.io.IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"message\":\"" + message.replace("\"", "\\\"") + "\"}");
    }

    /**
     * CORS Configuration.
     *
     * <p>Dùng danh sách origin cụ thể thay vì wildcard {@code *} vì bật
     * {@code allowCredentials=true}. Hai thứ này không thể dùng cùng nhau
     * theo CORS spec – browser sẽ block.</p>
     */
    private CorsConfigurationSource corsConfigurationSource() {
        return (HttpServletRequest request) -> {
            CorsConfiguration cfg = new CorsConfiguration();

            // Origin cụ thể (đọc từ properties) – tương thích với allowCredentials=true
            cfg.setAllowedOrigins(Arrays.asList(allowedOrigins));

            // Cho phép tất cả HTTP method
            cfg.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));

            // Header phổ biến – thêm Authorization và các header nội bộ từ Gateway
            cfg.setAllowedHeaders(List.of(
                    "Authorization", "Content-Type", "Accept",
                    "X-Requested-With", "Cache-Control",
                    "X-User-Id", "X-User-Role", "X-User-Email", "X-Internal-Token"
            ));

            // Cho phép frontend đọc header Authorization từ response (nếu cần)
            cfg.setExposedHeaders(List.of("Authorization"));

            // Cho phép gửi cookie / credentials (dùng khi có refresh token cookie)
            cfg.setAllowCredentials(true);

            // Cache CORS preflight 1 giờ
            cfg.setMaxAge(3600L);

            return cfg;
        };
    }

    /** Bean mã hóa mật khẩu bằng BCrypt (cost factor mặc định = 10). */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Bean AuthenticationManager – dùng trong AuthService khi gọi
     * {@code authenticationManager.authenticate(token)} lúc login.
     */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config)
            throws Exception {
        return config.getAuthenticationManager();
    }

    /** RestTemplate để gọi API bên ngoài (payment gateway, SMS OTP...). */
    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }
}
