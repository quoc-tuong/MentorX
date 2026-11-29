package com.mentorx.api.auth.service;

import com.mentorx.api.auth.dto.request.LoginRequest;
import com.mentorx.api.auth.dto.request.RegisterRequest;
import com.mentorx.api.auth.repository.RefreshTokenRepository;
import com.mentorx.api.auth.service.serviceImpl.AuthServiceImpl;
import com.mentorx.api.common.enums.UserStatus;
import com.mentorx.api.common.security.JwtUtil;
import com.mentorx.api.common.security.LoginAttemptService;
import com.mentorx.api.common.security.TotpService;
import com.mentorx.api.feature.user.dto.response.UserResponse;
import com.mentorx.api.feature.user.entity.Role;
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
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceEmailNormalizationTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private JwtUtil jwtUtil;
    private LoginAttemptService loginAttemptService;
    private UserMapper userMapper;
    private RoleRepository roleRepository;
    private UserRoleRepository userRoleRepository;
    private AuthServiceImpl service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        jwtUtil = mock(JwtUtil.class);
        loginAttemptService = mock(LoginAttemptService.class);
        userMapper = mock(UserMapper.class);
        roleRepository = mock(RoleRepository.class);
        userRoleRepository = mock(UserRoleRepository.class);

        service = new AuthServiceImpl(
                userRepository,
                mock(RefreshTokenRepository.class),
                passwordEncoder,
                jwtUtil,
                mock(TotpService.class),
                loginAttemptService,
                userMapper,
                mock(WalletService.class),
                mock(EmailVerificationTokenRepository.class),
                mock(PasswordResetTokenRepository.class),
                roleRepository,
                userRoleRepository,
                mock(com.mentorx.api.feature.system.repository.UserConsentLogRepository.class),
                mock(RestTemplate.class),
                mock(ApplicationEventPublisher.class)
        );
        ReflectionTestUtils.setField(service, "refreshTokenExpiryMs", 604_800_000L);
        when(jwtUtil.generateAccessToken(any())).thenReturn("access");
        when(jwtUtil.generateRefreshToken(any())).thenReturn("refresh");
        when(roleRepository.findByRoleName("USER"))
                .thenReturn(Optional.of(Role.builder().id(UUID.randomUUID()).roleName("USER").build()));
        when(userRoleRepository.findByUserIdWithRole(any())).thenReturn(List.of());
    }

    @Test
    void registerStoresNormalizedLowercaseEmail() {
        when(userRepository.existsByEmailAndDeletedAtIsNull("anhlh@gmail.com")).thenReturn(false);
        when(passwordEncoder.encode("Password1!")).thenReturn("hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(UUID.randomUUID());
            return user;
        });
        when(userMapper.toUserResponse(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            return UserResponse.builder().id(user.getId()).email(user.getEmail()).build();
        });

        service.register(new RegisterRequest("  Anhlh@gmail.com  ", "Password1!", "Anh", "Le"));

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).existsByEmailAndDeletedAtIsNull("anhlh@gmail.com");
        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getEmail()).isEqualTo("anhlh@gmail.com");
    }

    @Test
    void loginLooksUpNormalizedLowercaseEmail() {
        User user = User.builder()
                .email("anhlh@gmail.com")
                .passwordHash("hash")
                .fullName("Anh Le")
                .status(UserStatus.ACTIVE)
                .isEmailVerified(true)
                .build();
        user.setId(UUID.randomUUID());
        when(userRepository.findByEmailAndDeletedAtIsNull("anhlh@gmail.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Password1!", "hash")).thenReturn(true);
        when(userMapper.toUserResponse(user)).thenReturn(UserResponse.builder().id(user.getId()).email(user.getEmail()).build());

        service.login(new LoginRequest("Anhlh@gmail.com", "Password1!", null));

        verify(loginAttemptService).checkAllowed("anhlh@gmail.com");
        verify(userRepository).findByEmailAndDeletedAtIsNull("anhlh@gmail.com");
        verify(loginAttemptService).reset("anhlh@gmail.com");
    }
}
