package com.roadflow.service;

import com.roadflow.dto.*;
import com.roadflow.exception.ApiException;
import com.roadflow.model.ApprovalStatus;
import com.roadflow.model.Role;
import com.roadflow.model.User;
import com.roadflow.repository.UserRepository;
import com.roadflow.security.CustomUserDetailsService;
import com.roadflow.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * v1.2 auth tests. The token flows use the fake-but-real path: the raw token
 * is captured from the (mocked) EmailService call, then fed back through
 * verify/reset — exactly as a user clicking the emailed link would. No test
 * here claims a real email was sent.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private AuthenticationManager authenticationManager;
    @Mock private JwtService jwtService;
    @Mock private CustomUserDetailsService userDetailsService;
    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private EmailService emailService;

    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(authenticationManager, jwtService, userDetailsService,
                userRepository, passwordEncoder, emailService);
    }

    // --- fixtures ---------------------------------------------------------

    private User seededUser(String email, Role role) {
        User u = new User(email, "hash", "Seed User", role, "RoadFlow");
        u.setId(1L);
        u.setEmailVerified(true);
        u.setApprovalStatus(ApprovalStatus.APPROVED);
        return u;
    }

    private void mockSuccessfulAuth(User user) {
        UserDetails details = mock(UserDetails.class);
        lenient().when(details.getUsername()).thenReturn(user.getEmail());
        Authentication auth = mock(Authentication.class);
        lenient().when(auth.getPrincipal()).thenReturn(details);
        lenient().when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(auth);
        lenient().when(userDetailsService.loadDomainUser(user.getEmail())).thenReturn(user);
        lenient().when(jwtService.generateToken(details, user.getId(), user.getRole().name()))
                .thenReturn("jwt-token");
    }

    private LoginRequest loginReq(String email, Role role) {
        LoginRequest r = new LoginRequest();
        r.setEmail(email);
        r.setPassword("RoadFlow@123");
        r.setRole(role);
        return r;
    }

    // --- login: seeded users ------------------------------------------------

    @Test
    void seededLoginStillWorksWithNoRole() {
        User eng = seededUser("eng1@roadflow.in", Role.ENGINEER);
        mockSuccessfulAuth(eng);
        AuthResponse res = service.login(loginReq("eng1@roadflow.in", null));
        assertEquals("jwt-token", res.getToken());
        assertEquals(Role.ENGINEER, res.getUser().getRole());
    }

    @Test
    void loginWithCorrectRoleWorks() {
        User con = seededUser("con1@roadflow.in", Role.CONTRACTOR);
        mockSuccessfulAuth(con);
        AuthResponse res = service.login(loginReq("con1@roadflow.in", Role.CONTRACTOR));
        assertEquals("jwt-token", res.getToken());
    }

    @Test
    void roleMismatchRejectedWithClearMessage() {
        User eng = seededUser("eng1@roadflow.in", Role.ENGINEER);
        mockSuccessfulAuth(eng);
        ApiException ex = assertThrows(ApiException.class,
                () -> service.login(loginReq("eng1@roadflow.in", Role.CONTRACTOR)));
        assertEquals(403, ex.getStatus().value());
        assertTrue(ex.getMessage().contains("This account is registered as ENGINEER, not CONTRACTOR"),
                "message was: " + ex.getMessage());
    }

    @Test
    void pendingUnverifiedUserCannotLogin() {
        User u = seededUser("new@roadflow.in", Role.ENGINEER);
        u.setEmailVerified(false);
        u.setApprovalStatus(ApprovalStatus.PENDING);
        mockSuccessfulAuth(u);
        ApiException ex = assertThrows(ApiException.class,
                () -> service.login(loginReq("new@roadflow.in", null)));
        assertEquals(403, ex.getStatus().value());
        assertTrue(ex.getMessage().toLowerCase().contains("not verified"),
                "message was: " + ex.getMessage());
    }

    @Test
    void pendingVerifiedButUnapprovedUserCannotLogin() {
        User u = seededUser("new@roadflow.in", Role.ENGINEER);
        u.setApprovalStatus(ApprovalStatus.PENDING);
        mockSuccessfulAuth(u);
        ApiException ex = assertThrows(ApiException.class,
                () -> service.login(loginReq("new@roadflow.in", null)));
        assertEquals(403, ex.getStatus().value());
        assertTrue(ex.getMessage().toLowerCase().contains("admin approval"),
                "message was: " + ex.getMessage());
    }

    @Test
    void rejectedUserCannotLogin() {
        User u = seededUser("new@roadflow.in", Role.ENGINEER);
        u.setApprovalStatus(ApprovalStatus.REJECTED);
        mockSuccessfulAuth(u);
        ApiException ex = assertThrows(ApiException.class,
                () -> service.login(loginReq("new@roadflow.in", null)));
        assertEquals(403, ex.getStatus().value());
        assertTrue(ex.getMessage().toLowerCase().contains("rejected"),
                "message was: " + ex.getMessage());
    }

    // --- registration -------------------------------------------------------

    private RegisterRequest registerReq(Role role) {
        RegisterRequest r = new RegisterRequest();
        r.setFullName("New User");
        r.setEmail("new@roadflow.in");
        r.setPassword("Password@123");
        r.setConfirmPassword("Password@123");
        r.setRole(role);
        r.setCompany("Acme");
        return r;
    }

    @Test
    void registrationCreatesPendingUnverifiedUserAndSendsVerification() {
        when(userRepository.existsByEmail("new@roadflow.in")).thenReturn(false);
        when(passwordEncoder.encode("Password@123")).thenReturn("bcrypt-hash");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(9L);
            return u;
        });
        UserDto dto = service.register(registerReq(Role.CONTRACTOR));
        assertFalse(dto.isEmailVerified());
        assertEquals(ApprovalStatus.PENDING, dto.getApprovalStatus());
        assertEquals(Role.CONTRACTOR, dto.getRole());

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertFalse(saved.getValue().isEmailVerified());
        assertEquals(ApprovalStatus.PENDING, saved.getValue().getApprovalStatus());
        assertNotNull(saved.getValue().getVerificationToken());
        // Only the hash is stored — the raw token must not equal the stored value.
        verify(emailService).sendVerificationEmail(eq("new@roadflow.in"), eq("New User"), anyString());
        ArgumentCaptor<String> rawToken = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendVerificationEmail(anyString(), anyString(), rawToken.capture());
        assertNotEquals(rawToken.getValue(), saved.getValue().getVerificationToken());
        assertEquals(AuthService.hashToken(rawToken.getValue()), saved.getValue().getVerificationToken());
    }

    @Test
    void registrationRejectsAdminRole() {
        ApiException ex = assertThrows(ApiException.class,
                () -> service.register(registerReq(Role.ADMIN)));
        assertEquals(403, ex.getStatus().value());
        assertTrue(ex.getMessage().contains("Admin accounts cannot be created via self-registration"));
        verify(userRepository, never()).save(any());
    }

    @Test
    void registrationRejectsMismatchedPasswords() {
        RegisterRequest r = registerReq(Role.ENGINEER);
        r.setConfirmPassword("different");
        ApiException ex = assertThrows(ApiException.class, () -> service.register(r));
        assertEquals(400, ex.getStatus().value());
        verify(userRepository, never()).save(any());
    }

    @Test
    void registrationRejectsDuplicateEmail() {
        when(userRepository.existsByEmail("new@roadflow.in")).thenReturn(true);
        ApiException ex = assertThrows(ApiException.class,
                () -> service.register(registerReq(Role.ENGINEER)));
        assertEquals(409, ex.getStatus().value());
    }

    // --- email verification (fake-but-real token path) ----------------------

    @Test
    void verifyEmailWithEmailedTokenActivatesAccount() {
        User u = seededUser("new@roadflow.in", Role.ENGINEER);
        u.setEmailVerified(false);
        u.setApprovalStatus(ApprovalStatus.PENDING);
        String rawToken = AuthService.newToken();
        u.setVerificationToken(AuthService.hashToken(rawToken));
        u.setVerificationTokenExpiry(Instant.now().plusSeconds(3600));
        when(userRepository.findByVerificationToken(AuthService.hashToken(rawToken)))
                .thenReturn(Optional.of(u));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        UserDto dto = service.verifyEmail(rawToken);
        assertTrue(dto.isEmailVerified());
        assertNull(u.getVerificationToken());
    }

    @Test
    void verifyEmailRejectsUnknownToken() {
        when(userRepository.findByVerificationToken(anyString())).thenReturn(Optional.empty());
        ApiException ex = assertThrows(ApiException.class, () -> service.verifyEmail("bogus"));
        assertEquals(400, ex.getStatus().value());
    }

    @Test
    void verifyEmailRejectsExpiredToken() {
        User u = seededUser("new@roadflow.in", Role.ENGINEER);
        u.setVerificationToken(AuthService.hashToken("tok"));
        u.setVerificationTokenExpiry(Instant.now().minusSeconds(60));
        when(userRepository.findByVerificationToken(AuthService.hashToken("tok")))
                .thenReturn(Optional.of(u));
        ApiException ex = assertThrows(ApiException.class, () -> service.verifyEmail("tok"));
        assertEquals(400, ex.getStatus().value());
        assertTrue(ex.getMessage().toLowerCase().contains("expired"));
    }

    @Test
    void resendVerificationRegeneratesTokenAndSends() {
        User u = seededUser("new@roadflow.in", Role.ENGINEER);
        u.setEmailVerified(false);
        when(userRepository.findByEmail("new@roadflow.in")).thenReturn(Optional.of(u));
        ResendVerificationRequest req = new ResendVerificationRequest();
        req.setEmail("new@roadflow.in");
        service.resendVerification(req);
        verify(userRepository).save(u);
        verify(emailService).sendVerificationEmail(eq("new@roadflow.in"), anyString(), anyString());
    }

    // --- forgot / reset password (fake-but-real token path) -----------------

    @Test
    void forgotThenResetWithEmailedTokenChangesPassword() {
        User u = seededUser("eng1@roadflow.in", Role.ENGINEER);
        when(userRepository.findByEmail("eng1@roadflow.in")).thenReturn(Optional.of(u));
        ForgotPasswordRequest forgot = new ForgotPasswordRequest();
        forgot.setEmail("eng1@roadflow.in");
        service.forgotPassword(forgot);

        ArgumentCaptor<String> rawToken = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendPasswordResetEmail(eq("eng1@roadflow.in"), anyString(), rawToken.capture());
        assertNotNull(u.getResetToken());
        assertEquals(AuthService.hashToken(rawToken.getValue()), u.getResetToken());

        when(userRepository.findByResetToken(AuthService.hashToken(rawToken.getValue())))
                .thenReturn(Optional.of(u));
        when(passwordEncoder.encode("NewPass@123")).thenReturn("new-hash");
        ResetPasswordRequest reset = new ResetPasswordRequest();
        reset.setToken(rawToken.getValue());
        reset.setNewPassword("NewPass@123");
        reset.setConfirmPassword("NewPass@123");
        service.resetPassword(reset);
        assertEquals("new-hash", u.getPasswordHash());
        assertNull(u.getResetToken());
    }

    @Test
    void forgotPasswordIsGenericForUnknownEmail() {
        when(userRepository.findByEmail("ghost@roadflow.in")).thenReturn(Optional.empty());
        ForgotPasswordRequest forgot = new ForgotPasswordRequest();
        forgot.setEmail("ghost@roadflow.in");
        assertDoesNotThrow(() -> service.forgotPassword(forgot));
        verify(emailService, never()).sendPasswordResetEmail(anyString(), anyString(), anyString());
    }

    @Test
    void resetPasswordRejectsUnknownToken() {
        when(userRepository.findByResetToken(anyString())).thenReturn(Optional.empty());
        ResetPasswordRequest reset = new ResetPasswordRequest();
        reset.setToken("bogus");
        reset.setNewPassword("NewPass@123");
        reset.setConfirmPassword("NewPass@123");
        ApiException ex = assertThrows(ApiException.class, () -> service.resetPassword(reset));
        assertEquals(400, ex.getStatus().value());
    }

    @Test
    void resetPasswordRejectsMismatchedPasswords() {
        ResetPasswordRequest reset = new ResetPasswordRequest();
        reset.setToken("tok");
        reset.setNewPassword("NewPass@123");
        reset.setConfirmPassword("different");
        ApiException ex = assertThrows(ApiException.class, () -> service.resetPassword(reset));
        assertEquals(400, ex.getStatus().value());
    }

    // --- change password / profile -------------------------------------------

    @Test
    void changePasswordValidatesOldPassword() {
        User u = seededUser("eng1@roadflow.in", Role.ENGINEER);
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);
        ChangePasswordRequest req = new ChangePasswordRequest();
        req.setOldPassword("wrong");
        req.setNewPassword("NewPass@123");
        req.setConfirmPassword("NewPass@123");
        ApiException ex = assertThrows(ApiException.class, () -> service.changePassword(u, req));
        assertEquals(400, ex.getStatus().value());
        assertTrue(ex.getMessage().contains("Old password is incorrect"));
        verify(userRepository, never()).save(any());
    }

    @Test
    void changePasswordSucceedsWithCorrectOldPassword() {
        User u = seededUser("eng1@roadflow.in", Role.ENGINEER);
        when(passwordEncoder.matches("RoadFlow@123", "hash")).thenReturn(true);
        when(passwordEncoder.encode("NewPass@123")).thenReturn("new-hash");
        ChangePasswordRequest req = new ChangePasswordRequest();
        req.setOldPassword("RoadFlow@123");
        req.setNewPassword("NewPass@123");
        req.setConfirmPassword("NewPass@123");
        service.changePassword(u, req);
        assertEquals("new-hash", u.getPasswordHash());
    }

    @Test
    void updateProfileRejectsRoleAndEmailChange() {
        User u = seededUser("eng1@roadflow.in", Role.ENGINEER);
        UpdateProfileRequest roleReq = new UpdateProfileRequest();
        roleReq.setRole(Role.ADMIN);
        assertThrows(ApiException.class, () -> service.updateProfile(u, roleReq));
        UpdateProfileRequest emailReq = new UpdateProfileRequest();
        emailReq.setEmail("other@roadflow.in");
        assertThrows(ApiException.class, () -> service.updateProfile(u, emailReq));
    }

    @Test
    void updateProfileEditsOwnNameAndCompany() {
        User u = seededUser("eng1@roadflow.in", Role.ENGINEER);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setFullName("Arjun M");
        req.setCompany("NewCo");
        UserDto dto = service.updateProfile(u, req);
        assertEquals("Arjun M", dto.getFullName());
        assertEquals("NewCo", dto.getCompany());
        assertEquals(Role.ENGINEER, dto.getRole());
    }
}
