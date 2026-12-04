package com.roadflow.controller;

import com.roadflow.dto.*;
import com.roadflow.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController extends BaseController {

    public AuthController(AuthService authService) {
        super(authService);
    }

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request), "Login successful");
    }

    /**
     * JWT is stateless, so logout is a client-side token discard; this endpoint
     * exists so the frontend has a symmetric call and the action is auditable.
     */
    @PostMapping("/logout")
    public ApiResponse<Void> logout() {
        return ApiResponse.ok(null, "Logged out — discard the JWT on the client");
    }

    @GetMapping("/me")
    public ApiResponse<UserDto> me(Authentication authentication) {
        return ApiResponse.ok(authService.me(authentication.getName()));
    }

    // --- v1.2: registration + verification + password recovery --------------

    /**
     * Self-registration. Creates a PENDING, unverified account and sends a
     * verification email. Returns 403 for role=ADMIN, 409 for a duplicate
     * email, and 503 (account still created) when the verification email
     * could not be sent — see AuthService.register.
     */
    @PostMapping("/register")
    public ApiResponse<UserDto> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.ok(authService.register(request),
                "Registration received. Please verify your email, then wait for admin approval before signing in.");
    }

    /** Activates email_verified for the token from the verification email link (24h). */
    @GetMapping("/verify")
    public ApiResponse<UserDto> verify(@RequestParam String token) {
        UserDto user = authService.verifyEmail(token);
        String msg = user.getApprovalStatus() == com.roadflow.model.ApprovalStatus.APPROVED
                ? "Email verified. You can now sign in."
                : "Email verified. Your account is awaiting admin approval — you can sign in once approved.";
        return ApiResponse.ok(user, msg);
    }

    /** Re-sends the verification email (new 24h token). 503 when SMTP is not configured. */
    @PostMapping("/resend-verification")
    public ApiResponse<Void> resendVerification(@Valid @RequestBody ResendVerificationRequest request) {
        authService.resendVerification(request);
        return ApiResponse.ok(null, "Verification email sent. Please check your inbox.");
    }

    /**
     * Always returns the same generic message (no email enumeration). A reset
     * email (1h token) is actually sent only when the account exists.
     */
    @PostMapping("/forgot-password")
    public ApiResponse<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request);
        return ApiResponse.ok(null,
                "If an account exists for that email, a password-reset link has been sent.");
    }

    @PostMapping("/reset-password")
    public ApiResponse<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ApiResponse.ok(null, "Password reset. You can now sign in with your new password.");
    }

    /** Authenticated. Validates the old password before setting the new one. */
    @PostMapping("/change-password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(currentUser(), request);
        return ApiResponse.ok(null, "Password changed");
    }
}
