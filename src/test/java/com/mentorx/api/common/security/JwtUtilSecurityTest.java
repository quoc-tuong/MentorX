package com.mentorx.api.common.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class JwtUtilSecurityTest {
    private JwtUtil jwtUtil;
    private org.springframework.security.core.userdetails.UserDetails user;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", "test-security-secret-that-is-longer-than-32-characters");
        ReflectionTestUtils.setField(jwtUtil, "accessTokenExpiry", 900_000L);
        ReflectionTestUtils.setField(jwtUtil, "refreshTokenExpiry", 604_800_000L);
        ReflectionTestUtils.setField(jwtUtil, "issuer", "mentorx-api");
        user = User.withUsername("admin@example.com").password("unused").roles("ADMIN").build();
    }

    @Test
    void accessTokenIsAcceptedAsAccessToken() {
        assertThat(jwtUtil.validateAccessToken(jwtUtil.generateAccessToken(user), user)).isTrue();
    }

    @Test
    void refreshTokenIsNeverAcceptedAsBearerAccessToken() {
        String refreshToken = jwtUtil.generateRefreshToken(user);
        assertThat(jwtUtil.isRefreshToken(refreshToken)).isTrue();
        assertThat(jwtUtil.validateAccessToken(refreshToken, user)).isFalse();
    }
}
