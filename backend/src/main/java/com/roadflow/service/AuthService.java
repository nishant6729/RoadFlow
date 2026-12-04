package com.roadflow.service;

import com.roadflow.dto.*;
import com.roadflow.exception.ApiException;
import com.roadflow.model.ApprovalStatus;
import com.roadflow.model.Role;
import com.roadflow.model.User;
import com.roadflow.repository.UserRepository;
import com.roadflow.security.CustomUserDetailsService;
import com.roadflow.security.JwtService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Authentication + self-service account flows (v1.2).
 *
 * Account gating: a user can only log in (and receive a JWT) when BOTH
 * email_verified=true AND approval_status=APPROVED. Seeded (V2) users are
 * backfilled to that state by Flyway V3, so all 8 demo accounts keep working
 * with no verification/approval step and no-role login is unchanged.
 *
 * ADMIN self-registration is REJECTED (403) — admin accounts can only be
 * created by an existing admin (AdminService.createUser). This is the
 * simplest safe choice; the alternative (PENDING without admin rights) was
 * not used.
 *
 * Tokens: raw tokens are random UUIDs, emailed once, and stored only as
 * SHA-256 hashes with an expiry (verification 24h, reset 1h). They are
 * single-use — cleared when consumed.
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final Duration VERIFICATION_TTL = Duration.ofHours(24);
    private static final Duration RESET_TTL = Duration.ofHours(1);

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    public AuthService(AuthenticationManager authenticationManager, JwtService jwtService,
                       CustomUserDetailsService userDetailsService, UserRepository userRepository,
                       PasswordEncoder passwordEncoder, EmailService emailService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    // --- login ------------------------------------------------------------

    public AuthResponse login(LoginRequest request) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword()));
        UserDetails details = (UserDetails) auth.getPrincipal();
        User user = userDetailsService.loadDomainUser(details.getUsername());
        if (request.getRole() != null && request.getRole() != user.getRole()) {
            throw ApiException.forbidden("This account is registered as " + user.getRole()
                    + ", not " + request.getRole()
                    + ". Please sign in with the correct role.");
        }
        if (!user.isActive()) {
            throw ApiException.forbidden("User account is deactivated");
        }
        if (!user.isEmailVerified()) {
            throw ApiException.forbidden("Email not verified yet. Please verify your email using the link "
                    + "we sent you, or ask an admin to verify your account.");
        }
        if (user.getApprovalStatus() == ApprovalStatus.PENDING) {
            throw ApiException.forbidden("Your account is awaiting admin approval. "
                    + "You can sign in once an admin approves your registration.");
        }
        if (user.getApprovalStatus() == ApprovalStatus.REJECTED) {
            throw ApiException.forbidden("Your registration was rejected by an admin. "
                    + "Please contact the admin for details.");
        }
        String token = jwtService.generateToken(details, user.getId(), user.getRole().name());
        return new AuthResponse(token, UserDto.from(user));
    }

    public UserDto me(String email) {
        return UserDto.from(userDetailsService.loadDomainUser(email));
    }

    public User findByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> ApiException.notFound("User not found: " + email));
    }

    // --- registration -------------------------------------------------------
    // NOT @Transactional on purpose: the user row must stay saved even if the
    // verification email then fails (503) — the user can resend, or an admin
    // can verify manually. userRepository.save() commits on its own.

    public UserDto register(RegisterRequest req) {
        if (req.getRole() == Role.ADMIN) {
            throw ApiException.forbidden(
                    "Admin accounts cannot be created via self-registration. Please ask an existing admin to create your account.");
        }
        if (!req.getPassword().equals(req.getConfirmPassword())) {
            throw ApiException.badRequest("Passwords do not match");
        }
        if (userRepository.existsByEmail(req.getEmail())) {
            throw ApiException.conflict("Email already registered: " + req.getEmail());
        }
        User user = new User(req.getEmail(), passwordEncoder.encode(req.getPassword()),
                req.getFullName(), req.getRole(), req.getCompany());
        user.setEmailVerified(false);
        user.setApprovalStatus(ApprovalStatus.PENDING);
        String rawToken = newToken();
        user.setVerificationToken(hashToken(rawToken));
        user.setVerificationTokenExpiry(Instant.now().plus(VERIFICATION_TTL));
        User saved = userRepository.save(user);
        log.info("Registered {} as {} (PENDING, unverified)", saved.getEmail(), saved.getRole());
        // Throws 503 (honest failure) when SMTP is unconfigured or the send
        // fails; the saved account stays unverified and can be re-sent.
        emailService.sendVerificationEmail(saved.getEmail(), saved.getFullName(), rawToken);
        return UserDto.from(saved);
    }

    // --- email verification -------------------------------------------------

    @Transactional
    public UserDto verifyEmail(String rawToken) {
        User user = userRepository.findByVerificationToken(hashToken(rawToken))
                .orElseThrow(() -> ApiException.badRequest("Invalid verification link"));
        if (user.getVerificationTokenExpiry() == null
                || user.getVerificationTokenExpiry().isBefore(Instant.now())) {
            throw ApiException.badRequest("Verification link has expired. Please request a new one.");
        }
        user.setEmailVerified(true);
        user.setVerificationToken(null);
        user.setVerificationTokenExpiry(null);
        User saved = userRepository.save(user);
        log.info("Email verified for {}", saved.getEmail());
        return UserDto.from(saved);
    }

    public void resendVerification(ResendVerificationRequest req) {
        User user = userRepository.findByEmail(req.getEmail())
                .orElseThrow(() -> ApiException.notFound("No account found for this email"));
        if (user.isEmailVerified()) {
            throw ApiException.badRequest("This email is already verified");
        }
        String rawToken = newToken();
        user.setVerificationToken(hashToken(rawToken));
        user.setVerificationTokenExpiry(Instant.now().plus(VERIFICATION_TTL));
        userRepository.save(user);
        emailService.sendVerificationEmail(user.getEmail(), user.getFullName(), rawToken);
    }

    // --- forgot / reset password ---------------------------------------------
    // Forgot-password ALWAYS returns the same generic outcome to the caller
    // (no email enumeration); a failed send is logged server-side. This is
    // the one deliberate exception to the "never fake success" rule, because
    // a 503 here would leak whether the account exists.

    public void forgotPassword(ForgotPasswordRequest req) {
        userRepository.findByEmail(req.getEmail()).ifPresent(user -> {
            String rawToken = newToken();
            user.setResetToken(hashToken(rawToken));
            user.setResetTokenExpiry(Instant.now().plus(RESET_TTL));
            userRepository.save(user);
            try {
                emailService.sendPasswordResetEmail(user.getEmail(), user.getFullName(), rawToken);
            } catch (ApiException e) {
                log.error("Password-reset email failed for {}: {}", user.getEmail(), e.getMessage());
            }
        });
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest req) {
        if (!req.getNewPassword().equals(req.getConfirmPassword())) {
            throw ApiException.badRequest("Passwords do not match");
        }
        User user = userRepository.findByResetToken(hashToken(req.getToken()))
                .orElseThrow(() -> ApiException.badRequest("Invalid password-reset link"));
        if (user.getResetTokenExpiry() == null || user.getResetTokenExpiry().isBefore(Instant.now())) {
            throw ApiException.badRequest("Password-reset link has expired. Please request a new one.");
        }
        user.setPasswordHash(passwordEncoder.encode(req.getNewPassword()));
        user.setResetToken(null);
        user.setResetTokenExpiry(null);
        userRepository.save(user);
        log.info("Password reset for {}", user.getEmail());
    }

    // --- change password / profile (authenticated) ---------------------------

    @Transactional
    public void changePassword(User user, ChangePasswordRequest req) {
        if (!passwordEncoder.matches(req.getOldPassword(), user.getPasswordHash())) {
            throw ApiException.badRequest("Old password is incorrect");
        }
        if (!req.getNewPassword().equals(req.getConfirmPassword())) {
            throw ApiException.badRequest("Passwords do not match");
        }
        user.setPasswordHash(passwordEncoder.encode(req.getNewPassword()));
        userRepository.save(user);
    }

    @Transactional
    public UserDto updateProfile(User user, UpdateProfileRequest req) {
        if (req.getEmail() != null) {
            throw ApiException.badRequest("Email cannot be changed here");
        }
        if (req.getRole() != null) {
            throw ApiException.badRequest("Role cannot be changed here — role changes are admin-only");
        }
        if (req.getFullName() != null && !req.getFullName().isBlank()) {
            user.setFullName(req.getFullName());
        }
        if (req.getCompany() != null) {
            user.setCompany(req.getCompany());
        }
        return UserDto.from(userRepository.save(user));
    }

    // --- helpers ------------------------------------------------------------

    /** Random token; only its SHA-256 hash is ever persisted. */
    static String newToken() {
        return UUID.randomUUID().toString() + UUID.randomUUID().toString().replace("-", "");
    }

    static String hashToken(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
