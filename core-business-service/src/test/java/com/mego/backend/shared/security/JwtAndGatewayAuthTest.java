package com.mego.backend.shared.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class JwtAndGatewayAuthTest {

    private static final String TEST_SECRET = "test-only-jwt-secret-key-at-least-32-bytes-long-123456";
    private static final String TEST_INTERNAL_TOKEN = "test-internal-service-token-secret";

    private JwtProvider jwtProvider;
    private JwtTokenValidator validator;

    @BeforeEach
    void setUp() {
        jwtProvider = new JwtProvider();
        ReflectionTestUtils.setField(jwtProvider, "secretKey", TEST_SECRET);
        ReflectionTestUtils.setField(jwtProvider, "expirationMs", 3600000L);

        validator = new JwtTokenValidator();
        ReflectionTestUtils.setField(validator, "secretKey", TEST_SECRET);
        ReflectionTestUtils.setField(validator, "internalToken", TEST_INTERNAL_TOKEN);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldEmbedAndExtractUserIdRoleAndEmailInJwt() {
        Authentication auth = new UsernamePasswordAuthenticationToken(
                "customer@mego.vn",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER"))
        );

        String token = jwtProvider.generateToken(auth, 42L, "CUSTOMER");

        assertThat(jwtProvider.getUserIdFromJwtToken(token)).isEqualTo(42L);
        assertThat(jwtProvider.getEmailFromJwtToken(token)).isEqualTo("customer@mego.vn");
        assertThat(jwtProvider.getRoleFromJwtToken(token)).isEqualTo("CUSTOMER");
    }

    @Test
    void shouldAuthenticateFromGatewayHeaders() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/customer/profile");
        request.addHeader(JWT_CONSTANT.HEADER_USER_ID, "99");
        request.addHeader(JWT_CONSTANT.HEADER_USER_ROLE, "PARTNER");
        request.addHeader(JWT_CONSTANT.HEADER_USER_EMAIL, "partner@mego.vn");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        validator.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth).isNotNull();
        assertThat(auth.getName()).isEqualTo("partner@mego.vn");
        assertThat(auth.getDetails()).isEqualTo(99L);
        assertThat(auth.getAuthorities())
                .extracting("authority")
                .contains("ROLE_PARTNER", "PARTNER");
    }

    @Test
    void shouldBlockInternalEndpointWithoutValidInternalToken() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/api/hotels");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        validator.doFilter(request, response, chain);

        verify(chain, never()).doFilter(request, response);
        assertThat(response.getStatus()).isEqualTo(403);
    }

    @Test
    void shouldAllowInternalEndpointWithValidInternalToken() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/api/hotels");
        request.addHeader(JWT_CONSTANT.HEADER_INTERNAL_TOKEN, TEST_INTERNAL_TOKEN);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        validator.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth).isNotNull();
        assertThat(auth.getAuthorities())
                .extracting("authority")
                .contains("ROLE_INTERNAL_SERVICE");
    }
}

