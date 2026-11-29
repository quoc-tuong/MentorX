package com.mentorx.api.auth.service.serviceImpl;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.mentorx.api.auth.dto.request.GithubLoginRequest;
import com.mentorx.api.auth.dto.request.GoogleLoginRequest;
import com.mentorx.api.auth.dto.request.LoginRequest;
import com.mentorx.api.auth.dto.request.RefreshTokenRequest;
import com.mentorx.api.auth.dto.request.RegisterRequest;
import com.mentorx.api.auth.dto.response.AuthResponse;
import com.mentorx.api.auth.dto.response.GithubEmail;
import com.mentorx.api.auth.dto.response.GithubUser;
import com.mentorx.api.auth.entity.RefreshToken;
import com.mentorx.api.auth.repository.RefreshTokenRepository;
import com.mentorx.api.auth.service.AuthService;
import com.mentorx.api.common.enums.MentorStatus;
import com.mentorx.api.common.enums.SupportedLanguage;
import com.mentorx.api.common.enums.UserStatus;
import com.mentorx.api.common.enums.WalletAccountType;
import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.common.exception.RateLimitExceededException;
import com.mentorx.api.common.security.JwtUtil;
import com.mentorx.api.common.security.TotpService;
import com.mentorx.api.common.security.LoginAttemptService;
import com.mentorx.api.common.event.EmailDeliveryEvent;
import com.mentorx.api.common.util.EmailNormalizer;
import com.mentorx.api.common.util.HashUtil;
import com.mentorx.api.feature.user.dto.response.UserResponse;
import com.mentorx.api.feature.user.entity.EmailVerificationToken;
import com.mentorx.api.feature.user.entity.PasswordResetToken;
import com.mentorx.api.feature.user.entity.Role;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.entity.UserRole;
import com.mentorx.api.feature.user.mapper.UserMapper;
import com.mentorx.api.feature.user.repository.EmailVerificationTokenRepository;
import com.mentorx.api.feature.user.repository.PasswordResetTokenRepository;
import com.mentorx.api.feature.user.repository.RoleRepository;
import com.mentorx.api.feature.user.repository.UserRepository;
import com.mentorx.api.feature.user.repository.UserRoleRepository;
import com.mentorx.api.feature.system.entity.UserConsentLog;
import com.mentorx.api.feature.system.repository.UserConsentLogRepository;
import com.mentorx.api.feature.wallet.service.WalletService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthServiceImpl implements AuthService {

    private static final int MAX_VERIFICATION_EMAILS_PER_DAY = 10;
    private static final int VERIFICATION_EMAIL_WINDOW_HOURS = 24;

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final TotpService totpService;
    private final LoginAttemptService loginAttemptService;
    private final UserMapper userMapper;
    private final WalletService walletService;
    private final EmailVerificationTokenRepository emailVerificationTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final UserConsentLogRepository userConsentLogRepository;
    private final RestTemplate restTemplate;
    private final ApplicationEventPublisher eventPublisher;


    @Value("${jwt.refresh-token-expiry}")
    private Long refreshTokenExpiryMs;

    @Value("${spring.security.oauth2.client.registration.google.client-id:default-client-id}")
    private String googleClientId;


    @Value("${spring.security.oauth2.client.registration.google.client-secret}")
    private String googleClientSecret;

    @Value("${spring.security.oauth2.client.registration.github.client-id}")
    private String githubClientId;

    @Value("${spring.security.oauth2.client.registration.github.client-secret}")
    private String githubClientSecret;

    @Value("${app.frontend-base-url:http://localhost:3000}")
    private String frontendBaseUrl;

    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = EmailNormalizer.normalize(request.email());
        if (userRepository.existsByEmailAndDeletedAtIsNull(email)) {
            throw new AppException(ErrorCode.USER_ALREADY_EXISTS);
        }

        User user = User.builder()
                .email(email)
                .passwordHash(passwordEncoder.encode(request.password()))
                .fullName((request.firstName() + " " + request.lastName()).trim())
                .displayName(request.firstName())
                .status(UserStatus.PENDING)
                .isEmailVerified(false)
                .mentorStatus(MentorStatus.NONE)
                .preferredLanguage(SupportedLanguage.en)
                .build();
        user = userRepository.save(user);
        assignUserRoleIfMissing(user);

        // Record compliance consent logs for Law 91/2025/QH15
        try {
            userConsentLogRepository.save(UserConsentLog.builder()
                    .user(user)
                    .docType("TERMS")
                    .version("2.4.0")
                    .consentedAt(LocalDateTime.now())
                    .build());
            userConsentLogRepository.save(UserConsentLog.builder()
                    .user(user)
                    .docType("PRIVACY")
                    .version("2.4.0")
                    .consentedAt(LocalDateTime.now())
                    .build());
            if (Boolean.TRUE.equals(request.marketingAccepted())) {
                userConsentLogRepository.save(UserConsentLog.builder()
                        .user(user)
                        .docType("MARKETING")
                        .version("2.4.0")
                        .consentedAt(LocalDateTime.now())
                        .build());
            }
        } catch (Exception e) {
            log.error("Failed to record legal consent log for user: {}", user.getId(), e);
        }

        // Create wallets for new user
        try {
            walletService.createWallet(user.getId(), WalletAccountType.USER_AVAILABLE);
            walletService.createWallet(user.getId(), WalletAccountType.USER_PENDING);
            log.info("Created wallets for new user: {}", user.getId());
        } catch (Exception e) {
            log.error("Failed to create wallets for user: {}", user.getId(), e);
            // Don't fail registration if wallet creation fails
        }

        return buildAuthResponse(user);
    }

    @Override
    @Transactional
    public AuthResponse login(LoginRequest request) {
        String email = EmailNormalizer.normalize(request.email());
        loginAttemptService.checkAllowed(email);
        User user = userRepository.findByEmailAndDeletedAtIsNull(email).orElse(null);
        if (user == null) {
            loginAttemptService.recordFailure(email);
            throw new AppException(ErrorCode.INVALID_CREDENTIALS);
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            loginAttemptService.recordFailure(email);
            throw new AppException(ErrorCode.INVALID_CREDENTIALS);
        }
        if (user.getStatus() == UserStatus.PENDING && !user.getIsEmailVerified()) {
            throw new AppException(ErrorCode.EMAIL_NOT_VERIFIED);
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new AppException(ErrorCode.USER_INACTIVE);
        }
        if (Boolean.TRUE.equals(user.getIs2faEnabled())
                && !totpService.verify(user.getTotpSecret(), request.totpCode())) {
            loginAttemptService.recordFailure(email);
            throw new AppException(ErrorCode.INVALID_CREDENTIALS, "A valid two-factor authentication code is required.");
        }
        loginAttemptService.reset(email);
        return buildAuthResponse(user);
    }

    @Override
    @Transactional
    public AuthResponse googleLogin(GoogleLoginRequest request) {
        try {
            if (isJwtToken(request.getCredential())) {
                GoogleIdToken.Payload payload = verifyGoogleIdToken(request.getCredential());
                return handleOAuth2Success(
                        payload.getEmail(),
                        getClaimValue(payload, "given_name", "User"),
                        getClaimValue(payload, "family_name", ""),
                        "google",
                        payload.getSubject());
            }

            JsonNode tokenPayload = exchangeGoogleAuthorizationCode(request.getCredential());
            String idTokenString = tokenPayload.path("id_token").asText(null);

            if (StringUtils.hasText(idTokenString)) {
                GoogleIdToken.Payload payload = verifyGoogleIdToken(idTokenString);
                return handleOAuth2Success(
                        payload.getEmail(),
                        getClaimValue(payload, "given_name", "User"),
                        getClaimValue(payload, "family_name", ""),
                        "google",
                        payload.getSubject());
            }

            String accessToken = tokenPayload.path("access_token").asText(null);
            if (!StringUtils.hasText(accessToken)) {
                log.error("Google token response missing both id_token and access_token: {}", tokenPayload);
                throw new AppException(ErrorCode.INVALID_CREDENTIALS);
            }

            JsonNode userInfo = fetchGoogleUserInfo(accessToken);
            String email = userInfo.path("email").asText(null);
            String subject = userInfo.path("sub").asText(null);

            if (!StringUtils.hasText(email) || !StringUtils.hasText(subject)) {
                log.error("Google userinfo missing required fields: {}", userInfo);
                throw new AppException(ErrorCode.INVALID_CREDENTIALS);
            }

            return handleOAuth2Success(
                    email,
                    userInfo.path("given_name").asText(userInfo.path("name").asText("User")),
                    userInfo.path("family_name").asText(""),
                    "google",
                    subject);
        } catch (AppException e) {
            throw e;
        } catch (Exception e) {
            log.error("Google login failed", e);
            throw new AppException(ErrorCode.INVALID_CREDENTIALS);
        }
    }

    @Override
    @Transactional
    public AuthResponse githubLogin(GithubLoginRequest request) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
            headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
            headers.set("User-Agent", "MentorX/1.0");

            MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
            body.add("client_id", githubClientId);
            body.add("client_secret", githubClientSecret);
            body.add("code", request.getCode());

            HttpEntity<MultiValueMap<String, String>> tokenRequest = new HttpEntity<>(body, headers);

            ResponseEntity<String> rawResponse = restTemplate.exchange(
                    "https://github.com/login/oauth/access_token",
                    HttpMethod.POST,
                    tokenRequest,
                    String.class);

            String responseBody = rawResponse.getBody();
            log.debug("GitHub token exchange completed");

            String accessToken = extractAccessToken(responseBody);
            if (accessToken == null || accessToken.isEmpty()) {
                log.error("GitHub OAuth token exchange failed: {}", responseBody);
                throw new AppException(ErrorCode.INVALID_CREDENTIALS);
            }

            HttpHeaders userHeaders = new HttpHeaders();
            userHeaders.setBearerAuth(accessToken);
            userHeaders.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
            userHeaders.set("User-Agent", "MentorX/1.0");
            HttpEntity<Void> userRequest = new HttpEntity<>(userHeaders);

            ResponseEntity<GithubUser> userResponse = restTemplate.exchange(
                    "https://api.github.com/user",
                    HttpMethod.GET,
                    userRequest,
                    GithubUser.class);

            GithubUser githubUser = userResponse.getBody();
            if (githubUser == null || githubUser.id() == null) {
                log.error("Failed to fetch GitHub user info");
                throw new AppException(ErrorCode.INVALID_CREDENTIALS);
            }

            ResponseEntity<GithubEmail[]> emailsResponse = restTemplate.exchange(
                    "https://api.github.com/user/emails",
                    HttpMethod.GET,
                    userRequest,
                    GithubEmail[].class);

            String email = githubUser.email();
            GithubEmail[] emails = emailsResponse.getBody();
            if ((email == null || email.isEmpty()) && emails != null) {
                email = Arrays.stream(emails)
                        .filter(GithubEmail::primary)
                        .map(GithubEmail::email)
                        .findFirst()
                        .orElse(null);
            }

            if (email == null || email.isEmpty()) {
                log.error("No email found for GitHub user: {}", githubUser.login());
                throw new AppException(ErrorCode.INVALID_CREDENTIALS);
            }

            String name = githubUser.name();
            if (name == null || name.isEmpty()) {
                name = githubUser.login();
            }

            return handleOAuth2Success(email, name, "", "github", githubUser.id().toString());
        } catch (AppException e) {
            throw e;
        } catch (Exception e) {
            log.error("GitHub login failed", e);
            throw new AppException(ErrorCode.INVALID_CREDENTIALS);
        }
    }

    @Override
    @Transactional(noRollbackFor = AppException.class)
    public AuthResponse refreshToken(RefreshTokenRequest request) {
        String rawToken = request.refreshToken();
        String tokenHash = HashUtil.generateSHA256Hash(rawToken);

        RefreshToken refreshToken = refreshTokenRepository.findByTokenHashForUpdate(tokenHash)
                .orElseThrow(() -> new AppException(ErrorCode.REFRESH_TOKEN_NOT_FOUND));

        if (refreshToken.getRevokedAt() != null) {
            detectRefreshTokenReuse(refreshToken);
            throw new AppException(ErrorCode.INVALID_TOKEN, "Refresh token has already been used");
        }
        if (refreshToken.isExpired() || !jwtUtil.isRefreshToken(rawToken)) {
            throw new AppException(ErrorCode.INVALID_TOKEN);
        }

        User user = refreshToken.getUser();
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new AppException(ErrorCode.USER_INACTIVE);
        }
        user.setUserRoles(userRoleRepository.findByUserIdWithRole(user.getId()));

        var principal = org.springframework.security.core.userdetails.User.builder()
                .username(user.getEmail())
                .password(user.getPasswordHash() != null ? user.getPasswordHash() : "OAUTH2_USER")
                .authorities(resolveAuthorities(user))
                .build();
        String accessToken = jwtUtil.generateAccessToken(principal);
        String rotatedRawToken = jwtUtil.generateRefreshToken(principal);
        String rotatedTokenHash = HashUtil.generateSHA256Hash(rotatedRawToken);
        LocalDateTime now = LocalDateTime.now();

        refreshToken.setRevokedAt(now);
        refreshToken.setReplacedByTokenHash(rotatedTokenHash);
        refreshTokenRepository.save(refreshToken);
        refreshTokenRepository.save(RefreshToken.builder()
                .user(user)
                .tokenHash(rotatedTokenHash)
                .familyId(refreshToken.getFamilyId())
                .expiresAt(now.plusNanos(refreshTokenExpiryMs * 1_000_000L))
                .build());

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(rotatedRawToken)
                .tokenType("Bearer")
                .expiresIn(900L)
                .user(userMapper.toUserResponse(user))
                .isNewUser(false)
                .build();
    }

    @Override
    @Transactional
    public void logout(String refreshToken) {
        String tokenHash = HashUtil.generateSHA256Hash(refreshToken);
        refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token -> {
            token.setRevokedAt(LocalDateTime.now());
            refreshTokenRepository.save(token);
        });
    }

    @Override
    @Transactional
    public void logoutAll(UUID userId) {
        refreshTokenRepository.revokeAllByUserId(userId, LocalDateTime.now());
    }

    @Override
    @Transactional
    public AuthResponse handleOAuth2Success(String email, String firstName, String lastName, String provider, String providerId) {
        String normalizedEmail = EmailNormalizer.normalize(email);
        User user = userRepository.findByEmailAndDeletedAtIsNull(normalizedEmail).orElse(null);
        boolean isNewUser = false;
        if (user == null) {
            isNewUser = true;
            user = userRepository.save(User.builder()
                    .email(normalizedEmail)
                    .fullName((firstName + " " + lastName).trim())
                    .displayName(firstName)
                    .status(UserStatus.ACTIVE)
                    .isEmailVerified(true)
                    .mentorStatus(MentorStatus.NONE)
                    .preferredLanguage(SupportedLanguage.en)
                    .build());
            assignUserRoleIfMissing(user);

            try {
                walletService.createWallet(user.getId(), WalletAccountType.USER_AVAILABLE);
                walletService.createWallet(user.getId(), WalletAccountType.USER_PENDING);
                log.info("Created wallets for new OAuth2 user: {}", user.getId());
            } catch (Exception e) {
                log.error("Failed to create wallets for OAuth2 user: {}", user.getId(), e);
            }
        } else if (user.getStatus() == UserStatus.PENDING || !Boolean.TRUE.equals(user.getIsEmailVerified())) {
            user.setIsEmailVerified(true);
            user.setStatus(UserStatus.ACTIVE);
            user = userRepository.save(user);
        } else {
            if (user.getStatus() != UserStatus.ACTIVE) {
                log.warn("OAuth2 login blocked for {} — status is {}", email, user.getStatus());
                throw new AppException(ErrorCode.USER_INACTIVE);
            }
        }
        return buildAuthResponse(user, isNewUser);
    }

    @Override
    @Transactional
    public void sendPasswordResetEmail(String email) {
        String normalizedEmail = EmailNormalizer.normalize(email);
        User user = userRepository.findByEmailAndDeletedAtIsNull(normalizedEmail).orElse(null);
        if (user == null) {
            log.info("Password reset requested for a non-registered address");
            return;
        }

        passwordResetTokenRepository.invalidateActiveTokensByUserId(user.getId(), "Superseded by a newer password reset request");

        PasswordResetToken token = PasswordResetToken.createToken(user, user.getEmail());
        token = passwordResetTokenRepository.save(token);

        String resetUrl = frontendBaseUrl + "/reset-password?token=" + token.getToken();
        String recipientName = StringUtils.hasText(user.getDisplayName()) ? user.getDisplayName().trim() : user.getFullName();
        eventPublisher.publishEvent(EmailDeliveryEvent.passwordReset(user.getEmail(), recipientName, resetUrl));
        log.info("Password reset email queued for user {}", user.getId());
    }

    @Override
    @Transactional
    public void sendEmailVerification(String email) {
        String normalizedEmail = EmailNormalizer.normalize(email);
        User user = userRepository.findByEmailAndDeletedAtIsNull(normalizedEmail)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        if (user.getIsEmailVerified()) {
            log.info("Email already verified for user: {}", user.getId());
            return;
        }

        enforceVerificationEmailDailyLimit(user.getId());

        emailVerificationTokenRepository.invalidatePreviousTokens(user.getId());

        EmailVerificationToken verificationToken = EmailVerificationToken.createToken(user, user.getEmail());
        emailVerificationTokenRepository.save(verificationToken);

        eventPublisher.publishEvent(EmailDeliveryEvent.verification(
                user.getEmail(),
                user.getDisplayName(),
                verificationToken.getToken(),
                frontendBaseUrl
        ));
    }

    private void enforceVerificationEmailDailyLimit(UUID userId) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime windowStart = now.minusHours(VERIFICATION_EMAIL_WINDOW_HOURS);
        long recentEmailCount = emailVerificationTokenRepository
                .countByUserIdAndCreatedAtGreaterThanEqual(userId, windowStart);

        if (recentEmailCount < MAX_VERIFICATION_EMAILS_PER_DAY) {
            return;
        }

        long retryAfterSeconds = emailVerificationTokenRepository
                .findFirstByUserIdAndCreatedAtGreaterThanEqualOrderByCreatedAtAsc(userId, windowStart)
                .map(token -> Duration.between(now, token.getCreatedAt().plusHours(VERIFICATION_EMAIL_WINDOW_HOURS)).toSeconds())
                .filter(seconds -> seconds > 0)
                .orElse(Duration.ofHours(VERIFICATION_EMAIL_WINDOW_HOURS).toSeconds());

        throw new RateLimitExceededException("auth-verification-account-daily", retryAfterSeconds);
    }

    @Override
    @Transactional
    public void resetPassword(String token, String newPassword) {
        validatePasswordStrength(newPassword);

        PasswordResetToken resetToken = passwordResetTokenRepository.findByToken(token)
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_TOKEN));

        resetToken.recordAttempt();

        if (resetToken.hasExceededMaxAttempts()) {
            resetToken.invalidate("Maximum reset attempts exceeded");
            passwordResetTokenRepository.save(resetToken);
            throw new AppException(ErrorCode.INVALID_TOKEN, "This reset link is no longer valid.");
        }

        if (!resetToken.isValid()) {
            passwordResetTokenRepository.save(resetToken);
            if (resetToken.isExpired()) {
                throw new AppException(ErrorCode.TOKEN_EXPIRED, "This reset link has expired. Request a new password reset email.");
            }
            throw new AppException(ErrorCode.INVALID_TOKEN, "This reset link is invalid or has already been used.");
        }

        User user = resetToken.getUser();
        if (StringUtils.hasText(user.getPasswordHash()) && passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Choose a new password that is different from your current password.");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        resetToken.markAsUsed(null, null);
        passwordResetTokenRepository.save(resetToken);
        passwordResetTokenRepository.invalidateActiveTokensByUserId(user.getId(), "Password changed successfully");
        refreshTokenRepository.revokeAllByUserId(user.getId(), LocalDateTime.now());
        log.info("Password reset completed for user {}", user.getId());
    }

    @Override
    @Transactional
    public void changePassword(UUID userId, String currentPassword, String newPassword) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        if (!StringUtils.hasText(user.getPasswordHash())) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Cannot change password. You signed up using a social login.");
        }

        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Current password is incorrect.");
        }

        validatePasswordStrength(newPassword);

        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new AppException(ErrorCode.BAD_REQUEST, "New password must be different from your current password.");
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        refreshTokenRepository.revokeAllByUserId(user.getId(), LocalDateTime.now());
        log.info("Password changed for user {}", user.getId());
    }

    @Override
    @Transactional
    public void verifyEmail(String token) {
        EmailVerificationToken verificationToken = emailVerificationTokenRepository
                .findByTokenAndIsUsedFalse(token)
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_TOKEN));
        
        if (verificationToken.isExpired()) {
            throw new AppException(ErrorCode.INVALID_TOKEN);
        }

        User user = verificationToken.getUser();
        verificationToken.markAsUsed(null, null);
        user.setIsEmailVerified(true);
        user.setStatus(UserStatus.ACTIVE);
        userRepository.save(user);
        emailVerificationTokenRepository.save(verificationToken);

        log.info("Email verified successfully for user: {}", user.getId());
    }

    @Override
    @Transactional
    public String setup2FA(UUID userId) {
        User user = findUser(userId);
        String secret = totpService.generateSecret();
        user.setTotpSecret(secret);
        user.setIs2faEnabled(false);
        userRepository.save(user);
        return totpService.provisioningUri(secret, user.getEmail());
    }

    @Override
    @Transactional
    public void enable2FA(UUID userId, String code) {
        User user = findUser(userId);
        if (!totpService.verify(user.getTotpSecret(), code)) {
            throw new AppException(ErrorCode.INVALID_TOKEN, "Invalid two-factor authentication code.");
        }
        user.setIs2faEnabled(true);
        userRepository.save(user);
    }

    @Override
    @Transactional
    public void disable2FA(UUID userId, String code) {
        User user = findUser(userId);
        if (!Boolean.TRUE.equals(user.getIs2faEnabled()) || !totpService.verify(user.getTotpSecret(), code)) {
            throw new AppException(ErrorCode.INVALID_TOKEN, "Invalid two-factor authentication code.");
        }
        user.setIs2faEnabled(false);
        user.setTotpSecret(null);
        userRepository.save(user);
    }

    @Override
    public boolean verify2FA(UUID userId, String code) {
        User user = findUser(userId);
        return Boolean.TRUE.equals(user.getIs2faEnabled()) && totpService.verify(user.getTotpSecret(), code);
    }

    private User findUser(UUID userId) {
        return userRepository.findById(userId).orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
    }

    private String extractAccessToken(String responseBody) {
        if (responseBody == null || responseBody.isEmpty()) return null;

        if (responseBody.trim().startsWith("{")) {
            try {
                return new ObjectMapper().readTree(responseBody).path("access_token").asText(null);
            } catch (JsonProcessingException e) {
                log.warn("Failed to parse GitHub token response as JSON", e);
                return null;
            }
        }

        for (String pair : responseBody.split("&")) {
            String[] parts = pair.split("=", 2);
            if (parts.length == 2 && "access_token".equals(parts[0])) {
                try {
                    return URLDecoder.decode(parts[1], "UTF-8");
                } catch (UnsupportedEncodingException e) {
                    return parts[1];
                }
            }
        }
        return null;
    }

    private JsonNode exchangeGoogleAuthorizationCode(String authorizationCode) throws JsonProcessingException {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("code", authorizationCode);
        body.add("client_id", googleClientId);
        body.add("client_secret", googleClientSecret);
        body.add("redirect_uri", "postmessage");
        body.add("grant_type", "authorization_code");

        HttpEntity<MultiValueMap<String, String>> tokenRequest = new HttpEntity<>(body, headers);
        ResponseEntity<String> response = restTemplate.exchange(
                "https://oauth2.googleapis.com/token",
                HttpMethod.POST,
                tokenRequest,
                String.class);

        String responseBody = response.getBody();
        if (!StringUtils.hasText(responseBody)) {
            log.error("Google token exchange returned empty response");
            throw new AppException(ErrorCode.INVALID_CREDENTIALS);
        }

        return new ObjectMapper().readTree(responseBody);
    }

    private JsonNode fetchGoogleUserInfo(String accessToken) throws JsonProcessingException {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));

        ResponseEntity<String> response = restTemplate.exchange(
                "https://openidconnect.googleapis.com/v1/userinfo",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                String.class);

        String responseBody = response.getBody();
        if (!StringUtils.hasText(responseBody)) {
            log.error("Google userinfo returned empty response");
            throw new AppException(ErrorCode.INVALID_CREDENTIALS);
        }

        return new ObjectMapper().readTree(responseBody);
    }

    private GoogleIdToken.Payload verifyGoogleIdToken(String idTokenString) throws Exception {
        GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance())
                .setAudience(Collections.singletonList(googleClientId))
                .build();

        GoogleIdToken idToken = verifier.verify(idTokenString);
        if (idToken == null) {
            throw new AppException(ErrorCode.INVALID_CREDENTIALS);
        }

        return idToken.getPayload();
    }

    private boolean isJwtToken(String credential) {
        return StringUtils.hasText(credential) && credential.chars().filter(ch -> ch == '.').count() == 2;
    }

    private String getClaimValue(GoogleIdToken.Payload payload, String claim, String fallback) {
        Object rawValue = payload.get(claim);
        if (rawValue instanceof String value && StringUtils.hasText(value)) {
            return value;
        }
        return fallback;
    }

    private AuthResponse buildAuthResponse(User user) {
        return buildAuthResponse(user, false);
    }

    private AuthResponse buildAuthResponse(User user, boolean isNewUser) {
        user.setUserRoles(userRoleRepository.findByUserIdWithRole(user.getId()));
        var principal = org.springframework.security.core.userdetails.User.builder()
                .username(user.getEmail())
                .password(user.getPasswordHash() != null ? user.getPasswordHash() : "OAUTH2_USER")
                .authorities(resolveAuthorities(user))
                .build();

        String accessToken = jwtUtil.generateAccessToken(principal);
        String refreshToken = jwtUtil.generateRefreshToken(principal);
        String tokenHash = HashUtil.generateSHA256Hash(refreshToken);

        refreshTokenRepository.save(RefreshToken.builder()
                .user(user)
                .tokenHash(tokenHash)
                .familyId(UUID.randomUUID())
                .expiresAt(LocalDateTime.now().plusNanos(refreshTokenExpiryMs * 1_000_000L))
                .build());

        UserResponse userResponse = userMapper.toUserResponse(user);
        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresIn(900L)
                .user(userResponse)
                .isNewUser(isNewUser)
                .build();
    }

    private void detectRefreshTokenReuse(RefreshToken refreshToken) {
        if (refreshToken.getReplacedByTokenHash() == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        refreshToken.setReuseDetectedAt(now);
        refreshTokenRepository.saveAndFlush(refreshToken);
        refreshTokenRepository.revokeAllByFamilyId(refreshToken.getFamilyId(), now);
        log.warn("Refresh token reuse detected; revoked token family for user {}", refreshToken.getUser().getId());
    }

    private void assignUserRoleIfMissing(User user) {
        Role userRole = roleRepository.findByRoleName("USER")
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Role not found: USER"));
        if (!userRoleRepository.existsByUserIdAndRoleId(user.getId(), userRole.getId())) {
            userRoleRepository.save(UserRole.builder()
                    .userId(user.getId())
                    .roleId(userRole.getId())
                    .user(user)
                    .role(userRole)
                    .grantedAt(LocalDateTime.now())
                    .build());
        }
    }

    private String[] resolveAuthorities(User user) {
        if (user.getUserRoles() == null || user.getUserRoles().isEmpty()) {
            return new String[]{"ROLE_USER"};
        }

        List<String> authorities = user.getUserRoles().stream()
                .map(UserRole::getRole)
                .filter(role -> role != null && StringUtils.hasText(role.getRoleName()))
                .map(Role::getRoleName)
                .map(String::trim)
                .map(String::toUpperCase)
                .map(roleName -> "ROLE_" + roleName)
                .distinct()
                .toList();

        return authorities.isEmpty()
                ? new String[]{"ROLE_USER"}
                : authorities.toArray(String[]::new);
    }

    private void validatePasswordStrength(String password) {
        if (!StringUtils.hasText(password) || password.length() < 8) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Password must be at least 8 characters long.");
        }
        if (!password.chars().anyMatch(Character::isUpperCase)) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Password must contain at least one uppercase letter.");
        }
        if (!password.chars().anyMatch(Character::isDigit)) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Password must contain at least one number.");
        }
        if (!password.matches(".*[!@#$%^&*()_+\\-=\\[\\]{};':\"\\\\|,.<>\\/?`~].*")) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Password must contain at least one special character.");
        }
    }
    
}
