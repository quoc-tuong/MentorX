package com.mentorx.api.auth.service;

import com.mentorx.api.auth.dto.request.RefreshTokenRequest;
import com.mentorx.api.auth.dto.response.AuthResponse;
import com.mentorx.api.auth.entity.RefreshToken;
import com.mentorx.api.auth.repository.RefreshTokenRepository;
import com.mentorx.api.auth.service.serviceImpl.AuthServiceImpl;
import com.mentorx.api.common.enums.UserStatus;
import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.security.JwtUtil;
import com.mentorx.api.common.security.LoginAttemptService;
import com.mentorx.api.common.security.TotpService;
import com.mentorx.api.common.util.HashUtil;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.mapper.UserMapper;
import com.mentorx.api.feature.user.repository.EmailVerificationTokenRepository;
import com.mentorx.api.feature.user.repository.PasswordResetTokenRepository;
import com.mentorx.api.feature.user.repository.RoleRepository;
import com.mentorx.api.feature.user.repository.UserRepository;
import com.mentorx.api.feature.user.repository.UserRoleRepository;
import com.mentorx.api.feature.wallet.service.WalletService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceRefreshTokenTest {

    private RefreshTokenRepository refreshTokenRepository;
    private JwtUtil jwtUtil;
    private AuthServiceImpl service;

    @BeforeEach
    void setUp() {
        refreshTokenRepository = mock(RefreshTokenRepository.class);
        jwtUtil = mock(JwtUtil.class);
        service = new AuthServiceImpl(
                mock(UserRepository.class),
                refreshTokenRepository,
                mock(PasswordEncoder.class),
                jwtUtil,
                mock(TotpService.class),
                mock(LoginAttemptService.class),
                mock(UserMapper.class),
                mock(WalletService.class),
                mock(EmailVerificationTokenRepository.class),
                mock(PasswordResetTokenRepository.class),
                mock(RoleRepository.class),
                mock(UserRoleRepository.class),
                mock(com.mentorx.api.feature.system.repository.UserConsentLogRepository.class),
                mock(RestTemplate.class),
                mock(ApplicationEventPublisher.class)
        );
        ReflectionTestUtils.setField(service, "refreshTokenExpiryMs", 604_800_000L);
    }

    @Test
    void rotatesValidRefreshTokenAndKeepsTokenFamily() {
        String rawToken = "old-refresh-token";
        String rotatedRawToken = "new-refresh-token";
        UUID familyId = UUID.randomUUID();
        RefreshToken stored = token(rawToken, familyId);
        when(refreshTokenRepository.findByTokenHashForUpdate(HashUtil.generateSHA256Hash(rawToken)))
                .thenReturn(Optional.of(stored));
        when(jwtUtil.isRefreshToken(rawToken)).thenReturn(true);
        when(jwtUtil.generateAccessToken(any())).thenReturn("new-access-token");
        when(jwtUtil.generateRefreshToken(any())).thenReturn(rotatedRawToken);

        AuthResponse response = service.refreshToken(new RefreshTokenRequest(rawToken));

        assertThat(response.accessToken()).isEqualTo("new-access-token");
        assertThat(response.refreshToken()).isEqualTo(rotatedRawToken);
        assertThat(stored.getRevokedAt()).isNotNull();
        assertThat(stored.getReplacedByTokenHash()).isEqualTo(HashUtil.generateSHA256Hash(rotatedRawToken));
        verify(refreshTokenRepository).save(stored);
        verify(refreshTokenRepository).save(org.mockito.ArgumentMatchers.argThat(
                token -> familyId.equals(token.getFamilyId())
                        && HashUtil.generateSHA256Hash(rotatedRawToken).equals(token.getTokenHash())
                        && token.getRevokedAt() == null
        ));
    }

    @Test
    void reusingRotatedTokenRevokesEntireFamily() {
        String rawToken = "replayed-refresh-token";
        UUID familyId = UUID.randomUUID();
        RefreshToken stored = token(rawToken, familyId);
        stored.setRevokedAt(LocalDateTime.now().minusMinutes(1));
        stored.setReplacedByTokenHash(HashUtil.generateSHA256Hash("replacement"));
        when(refreshTokenRepository.findByTokenHashForUpdate(HashUtil.generateSHA256Hash(rawToken)))
                .thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> service.refreshToken(new RefreshTokenRequest(rawToken)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("already been used");

        assertThat(stored.getReuseDetectedAt()).isNotNull();
        verify(refreshTokenRepository).saveAndFlush(stored);
        verify(refreshTokenRepository).revokeAllByFamilyId(
                org.mockito.ArgumentMatchers.eq(familyId),
                any(LocalDateTime.class)
        );
    }

    private RefreshToken token(String rawToken, UUID familyId) {
        User user = User.builder()
                .email("user@example.com")
                .passwordHash("hash")
                .fullName("Test User")
                .status(UserStatus.ACTIVE)
                .build();
        user.setId(UUID.randomUUID());
        return RefreshToken.builder()
                .tokenHash(HashUtil.generateSHA256Hash(rawToken))
                .user(user)
                .familyId(familyId)
                .expiresAt(LocalDateTime.now().plusDays(1))
                .build();
    }
}
