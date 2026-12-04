package com.roadflow.service;

import com.roadflow.dto.UserDto;
import com.roadflow.model.ApprovalStatus;
import com.roadflow.model.Role;
import com.roadflow.model.User;
import com.roadflow.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** v1.2 admin approval flows (approve / reject / manual verify / pending list). */
@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private RfiRepository rfiRepository;
    @Mock private PackageRepository packageRepository;
    @Mock private ProgressPlanRepository progressPlanRepository;
    @Mock private LayerRepository layerRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuditService auditService;

    private AdminService service;
    private User admin;
    private User pending;

    @BeforeEach
    void setUp() {
        service = new AdminService(userRepository, rfiRepository, packageRepository,
                progressPlanRepository, layerRepository, passwordEncoder, auditService);
        admin = new User("admin@roadflow.in", "hash", "Admin User", Role.ADMIN, "RoadFlow");
        admin.setId(1L);
        admin.setEmailVerified(true);
        admin.setApprovalStatus(ApprovalStatus.APPROVED);
        pending = new User("new@roadflow.in", "hash", "New User", Role.ENGINEER, "Acme");
        pending.setId(9L);
        pending.setEmailVerified(false);
        pending.setApprovalStatus(ApprovalStatus.PENDING);
        lenient().when(userRepository.findById(9L)).thenReturn(Optional.of(pending));
        lenient().when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void pendingUsersListsOnlyPending() {
        when(userRepository.findByApprovalStatus(ApprovalStatus.PENDING)).thenReturn(List.of(pending));
        List<UserDto> list = service.pendingUsers();
        assertEquals(1, list.size());
        assertEquals("new@roadflow.in", list.get(0).getEmail());
        assertEquals(ApprovalStatus.PENDING, list.get(0).getApprovalStatus());
    }

    @Test
    void approveSetsApprovedWithDeciderAndTime() {
        UserDto dto = service.approveUser(9L, admin);
        assertEquals(ApprovalStatus.APPROVED, dto.getApprovalStatus());
        assertEquals(admin, pending.getApprovedBy());
        assertNotNull(pending.getApprovedAt());
        verify(auditService).log(eq(admin), eq("USER_APPROVED"), eq("USER"), eq(9L), any(), any());
    }

    @Test
    void rejectSetsRejected() {
        UserDto dto = service.rejectUser(9L, admin);
        assertEquals(ApprovalStatus.REJECTED, dto.getApprovalStatus());
        assertEquals(admin, pending.getApprovedBy());
    }

    @Test
    void manualVerifyMarksEmailVerifiedAndClearsToken() {
        pending.setVerificationToken("somehash");
        UserDto dto = service.verifyUser(9L, admin);
        assertTrue(dto.isEmailVerified());
        assertNull(pending.getVerificationToken());
        // Approval is separate — manual verify alone does not approve.
        assertEquals(ApprovalStatus.PENDING, dto.getApprovalStatus());
    }

    @Test
    void adminCreatedUserIsVerifiedAndApprovedImmediately() {
        com.roadflow.dto.CreateUserRequest req = new com.roadflow.dto.CreateUserRequest();
        req.setEmail("direct@roadflow.in");
        req.setPassword("Password@123");
        req.setFullName("Direct Hire");
        req.setRole(Role.ENGINEER);
        when(userRepository.existsByEmail("direct@roadflow.in")).thenReturn(false);
        when(passwordEncoder.encode("Password@123")).thenReturn("hash");
        UserDto dto = service.createUser(req, admin);
        assertTrue(dto.isEmailVerified());
        assertEquals(ApprovalStatus.APPROVED, dto.getApprovalStatus());
    }
}
