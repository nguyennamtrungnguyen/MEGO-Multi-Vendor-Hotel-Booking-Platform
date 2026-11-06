package com.mego.backend.shared.security;

/**
 * Hằng số bảo mật & header giao tiếp giữa API Gateway và các Microservices nội bộ.
 *
 * <p>JWT Secret được inject từ biến môi trường {@code JWT_SECRET} qua {@code @Value("${jwt.secret}")}
 * trong {@link JwtProvider} và {@link JwtTokenValidator}, tuyệt đối không hard-code.</p>
 */
public final class JWT_CONSTANT {

    private JWT_CONSTANT() {
    }

    public static final String JWT_HEADER = "Authorization";
    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USER_ROLE = "X-User-Role";
    public static final String HEADER_USER_EMAIL = "X-User-Email";
    public static final String HEADER_INTERNAL_TOKEN = "X-Internal-Token";
}
