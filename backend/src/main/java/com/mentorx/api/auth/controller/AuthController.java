package com.mentorx.api.auth.controller;

import com.mentorx.api.auth.dto.request.LoginRequest;
import com.mentorx.api.auth.dto.request.RefreshTokenRequest;
import com.mentorx.api.auth.dto.request.RegisterRequest;
import com.mentorx.api.auth.dto.request.ResetPasswordRequest;
import com.mentorx.api.auth.dto.request.ChangePasswordRequest;
import com.mentorx.api.auth.dto.response.AuthResponse;
import com.mentorx.api.auth.service.AuthService;
import com.mentorx.api.common.response.ApiResponse;
import com.mentorx.api.common.util.SecurityUtils;
import com.mentorx.api.common.security.RateLimitGuard;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "APIs for user authentication and authorization")
public class AuthController {

    private final AuthService authService;
    private final RateLimitGuard rateLimitGuard;

    @Value("${app.auth.refresh-cookie-secure:true}")
    private boolean refreshCookieSecure;

    @Value("${jwt.refresh-token-expiry:604800000}")
    private long refreshTokenExpiryMs;

    @PostMapping("/register")
    @Operation(summary = "Register new user", description = "Register a new user account")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request, HttpServletResponse httpResponse) {
        AuthResponse response = authService.register(request);
        return authResponse("User registered successfully", response, httpResponse);
    }

    @PostMapping("/login")
    @Operation(summary = "User login", description = "Authenticate user and return access token")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request, HttpServletResponse httpResponse) {
        rateLimitGuard.consume(
                "auth-login-account",
                rateLimitGuard.hashSensitiveIdentity(request.email())
        );
        AuthResponse response = authService.login(request);
        return authResponse("Login successful", response, httpResponse);
    }

    @PostMapping("/google")
    @Operation(summary = "Google login", description = "Authenticate user via Google ID Token")
    public ResponseEntity<ApiResponse<AuthResponse>> googleLogin(@Valid @RequestBody com.mentorx.api.auth.dto.request.GoogleLoginRequest request, HttpServletResponse httpResponse) {
        AuthResponse response = authService.googleLogin(request);
        return authResponse("Google login successful", response, httpResponse);
    }

    @PostMapping("/github")
    @Operation(summary = "GitHub login", description = "Authenticate user via GitHub OAuth code")
    public ResponseEntity<ApiResponse<AuthResponse>> githubLogin(@Valid @RequestBody com.mentorx.api.auth.dto.request.GithubLoginRequest request, HttpServletResponse httpResponse) {
        AuthResponse response = authService.githubLogin(request);
        return authResponse("GitHub login successful", response, httpResponse);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Refresh access token", description = "Generate new access token using refresh token")
    public ResponseEntity<ApiResponse<AuthResponse>> refreshToken(
            @CookieValue(name = "mentorx_refresh") String refreshToken,
            HttpServletResponse httpResponse) {
        AuthResponse response = authService.refreshToken(new RefreshTokenRequest(refreshToken));
        return authResponse("Token refreshed successfully", response, httpResponse);
    }

    @PostMapping("/logout")
    @Operation(summary = "User logout", description = "Logout user and revoke refresh token")
    public ResponseEntity<ApiResponse<Void>> logout(
            @CookieValue(name = "mentorx_refresh", required = false) String refreshToken,
            HttpServletResponse response) {
        if (refreshToken != null && !refreshToken.isBlank()) authService.logout(refreshToken);
        clearRefreshCookie(response);
        return ResponseEntity.ok(ApiResponse.success("Logout successful", null));
    }

    @PostMapping("/logout-all")
    @Operation(summary = "Logout from all devices", description = "Revoke all refresh tokens for the user")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> logoutAll(
    ) {
        authService.logoutAll(SecurityUtils.getCurrentUserId());
        return ResponseEntity.ok(ApiResponse.success("Logged out from all devices", null));
    }

    @PostMapping("/admin/users/{userId}/logout-all")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> adminLogoutAll(@PathVariable UUID userId) {
        authService.logoutAll(userId);
        return ResponseEntity.ok(ApiResponse.success("User logged out from all devices", null));
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Forgot password", description = "Send password reset email")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(
            @Parameter(description = "User email") @RequestParam String email) {
        rateLimitGuard.consume(
                "auth-forgot-account",
                rateLimitGuard.hashSensitiveIdentity(email)
        );
        authService.sendPasswordResetEmail(email);
        return ResponseEntity.ok(ApiResponse.success("Password reset email sent", null));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Reset password", description = "Reset password using reset token")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request.token(), request.newPassword());
        return ResponseEntity.ok(ApiResponse.success("Password reset successful", null));
    }

    @PostMapping("/change-password")
    @Operation(summary = "Change password", description = "Change password for authenticated user")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(SecurityUtils.getCurrentUserId(), request.currentPassword(), request.newPassword());
        return ResponseEntity.ok(ApiResponse.success("Password changed successfully", null));
    }

    @PostMapping("/send-verification")
    @Operation(summary = "Send email verification", description = "Send email verification link")
    public ResponseEntity<ApiResponse<Void>> sendEmailVerification(
            @Parameter(description = "User email") @RequestParam String email) {
        rateLimitGuard.consume(
                "auth-verification-account",
                rateLimitGuard.hashSensitiveIdentity(email)
        );
        authService.sendEmailVerification(email);
        return ResponseEntity.ok(ApiResponse.success("Verification email sent", null));
    }

    @PostMapping("/verify-email")
    @Operation(summary = "Verify email", description = "Verify email using verification token")
    public ResponseEntity<ApiResponse<Void>> verifyEmail(
            @Parameter(description = "Verification token") @RequestParam String token) {
        authService.verifyEmail(token);
        return ResponseEntity.ok(ApiResponse.success("Email verified successfully", null));
    }

    @PostMapping("/2fa/setup")
    @Operation(summary = "Set up 2FA", description = "Generate a TOTP provisioning URI for the current user")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<String>> setup2FA() {
        String provisioningUri = authService.setup2FA(SecurityUtils.getCurrentUserId());
        return ResponseEntity.ok(ApiResponse.success("2FA setup created", provisioningUri));
    }

    @PostMapping("/2fa/enable")
    @Operation(summary = "Enable 2FA", description = "Enable two-factor authentication after verifying a TOTP code")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> enable2FA(@RequestParam String code) {
        authService.enable2FA(SecurityUtils.getCurrentUserId(), code);
        return ResponseEntity.ok(ApiResponse.success("2FA enabled successfully", null));
    }

    @PostMapping("/2fa/disable")
    @Operation(summary = "Disable 2FA", description = "Disable two-factor authentication")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> disable2FA(@RequestParam String code) {
        authService.disable2FA(SecurityUtils.getCurrentUserId(), code);
        return ResponseEntity.ok(ApiResponse.success("2FA disabled successfully", null));
    }

    @PostMapping("/2fa/verify")
    @Operation(summary = "Verify 2FA code", description = "Verify two-factor authentication code")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Boolean>> verify2FA(
            @Parameter(description = "2FA code") @RequestParam String code) {
        boolean isValid = authService.verify2FA(SecurityUtils.getCurrentUserId(), code);
        return ResponseEntity.ok(ApiResponse.success("2FA verification completed", isValid));
    }

    private ResponseEntity<ApiResponse<AuthResponse>> authResponse(
            String message, AuthResponse response, HttpServletResponse httpResponse) {
        setRefreshCookie(httpResponse, response.refreshToken());
        AuthResponse browserSafe = new AuthResponse(
                response.accessToken(), null, response.tokenType(), response.expiresIn(), response.user(), response.isNewUser());
        return ResponseEntity.ok(ApiResponse.success(message, browserSafe));
    }

    private void setRefreshCookie(HttpServletResponse response, String token) {
        String sameSite = refreshCookieSecure ? "None" : "Lax";
        ResponseCookie cookie = ResponseCookie.from("mentorx_refresh", token)
                .httpOnly(true)
                .secure(refreshCookieSecure)
                .sameSite(sameSite)
                .path("/api/auth")
                .maxAge(refreshTokenExpiryMs / 1000L)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void clearRefreshCookie(HttpServletResponse response) {
        String sameSite = refreshCookieSecure ? "None" : "Lax";
        ResponseCookie cookie = ResponseCookie.from("mentorx_refresh", "")
                .httpOnly(true)
                .secure(refreshCookieSecure)
                .sameSite(sameSite)
                .path("/api/auth")
                .maxAge(0)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
