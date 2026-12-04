package com.roadflow.service;

import com.roadflow.dto.CreatePlanRequest;
import com.roadflow.dto.CreateUserRequest;
import com.roadflow.dto.UserDto;
import com.roadflow.exception.ApiException;
import com.roadflow.model.*;
import com.roadflow.repository.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final RfiRepository rfiRepository;
    private final PackageRepository packageRepository;
    private final ProgressPlanRepository progressPlanRepository;
    private final LayerRepository layerRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public AdminService(UserRepository userRepository, RfiRepository rfiRepository,
                        PackageRepository packageRepository, ProgressPlanRepository progressPlanRepository,
                        LayerRepository layerRepository, PasswordEncoder passwordEncoder,
                        AuditService auditService) {
        this.userRepository = userRepository;
        this.rfiRepository = rfiRepository;
        this.packageRepository = packageRepository;
        this.progressPlanRepository = progressPlanRepository;
        this.layerRepository = layerRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<UserDto> listUsers() {
        return userRepository.findAll().stream().map(UserDto::from).toList();
    }

    @Transactional
    public UserDto createUser(CreateUserRequest req, User actor) {
        if (userRepository.existsByEmail(req.getEmail())) {
            throw ApiException.conflict("Email already registered: " + req.getEmail());
        }
        User user = new User(req.getEmail(), passwordEncoder.encode(req.getPassword()),
                req.getFullName(), req.getRole(), req.getCompany());
        // Admin-created accounts are trusted: verified + approved immediately
        // (unlike self-registrations, which start PENDING + unverified).
        user.setEmailVerified(true);
        user.setApprovalStatus(ApprovalStatus.APPROVED);
        user.setApprovedBy(actor);
        user.setApprovedAt(java.time.Instant.now());
        User saved = userRepository.save(user);
        auditService.log(actor, "USER_CREATED", "USER", saved.getId(), null,
                saved.getEmail() + " " + saved.getRole());
        return UserDto.from(saved);
    }

    // --- v1.2: registration approval ----------------------------------------

    @Transactional(readOnly = true)
    public List<UserDto> pendingUsers() {
        return userRepository.findByApprovalStatus(ApprovalStatus.PENDING).stream()
                .map(UserDto::from).toList();
    }

    @Transactional
    public UserDto approveUser(Long id, User actor) {
        User user = findUser(id);
        user.setApprovalStatus(ApprovalStatus.APPROVED);
        user.setApprovedBy(actor);
        user.setApprovedAt(java.time.Instant.now());
        User saved = userRepository.save(user);
        auditService.log(actor, "USER_APPROVED", "USER", saved.getId(), null,
                saved.getEmail() + " " + saved.getRole());
        return UserDto.from(saved);
    }

    @Transactional
    public UserDto rejectUser(Long id, User actor) {
        User user = findUser(id);
        user.setApprovalStatus(ApprovalStatus.REJECTED);
        user.setApprovedBy(actor);
        user.setApprovedAt(java.time.Instant.now());
        User saved = userRepository.save(user);
        auditService.log(actor, "USER_REJECTED", "USER", saved.getId(), null,
                saved.getEmail() + " " + saved.getRole());
        return UserDto.from(saved);
    }

    /** Manual email-verification fallback (user could not use the emailed link). */
    @Transactional
    public UserDto verifyUser(Long id, User actor) {
        User user = findUser(id);
        user.setEmailVerified(true);
        user.setVerificationToken(null);
        user.setVerificationTokenExpiry(null);
        User saved = userRepository.save(user);
        auditService.log(actor, "USER_VERIFIED", "USER", saved.getId(), null, saved.getEmail());
        return UserDto.from(saved);
    }

    private User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("User not found: " + id));
    }

    @Transactional
    public UserDto updateUser(Long id, CreateUserRequest req, User actor) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("User not found: " + id));
        String old = user.getEmail() + " " + user.getRole();
        user.setFullName(req.getFullName());
        user.setRole(req.getRole());
        user.setCompany(req.getCompany());
        if (req.getPassword() != null && !req.getPassword().isBlank()) {
            user.setPasswordHash(passwordEncoder.encode(req.getPassword()));
        }
        User saved = userRepository.save(user);
        auditService.log(actor, "USER_UPDATED", "USER", saved.getId(), old,
                saved.getEmail() + " " + saved.getRole());
        return UserDto.from(saved);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> dashboard() {
        Map<String, Object> d = new HashMap<>();
        d.put("totalUsers", userRepository.count());
        d.put("totalPackages", packageRepository.count());
        d.put("totalRfis", rfiRepository.count());
        Map<String, Long> byStatus = new HashMap<>();
        for (RfiStatus s : RfiStatus.values()) {
            byStatus.put(s.name(), (long) rfiRepository.findByStatus(s).size());
        }
        d.put("rfisByStatus", byStatus);
        return d;
    }

    @Transactional
    public ProgressPlan createPlan(CreatePlanRequest req, User actor) {
        RoadPackage pkg = packageRepository.findById(req.getPackageId())
                .orElseThrow(() -> ApiException.notFound("Package not found: " + req.getPackageId()));
        Layer layer = layerRepository.findById(req.getLayerId())
                .orElseThrow(() -> ApiException.notFound("Layer not found: " + req.getLayerId()));
        ProgressPlan existing = progressPlanRepository
                .findByRoadPackageIdAndLayerIdAndMonth(pkg.getId(), layer.getId(), req.getMonth())
                .orElse(null);
        if (existing != null) {
            existing.setPlannedCumulativeKm(req.getPlannedCumulativeKm());
            ProgressPlan saved = progressPlanRepository.save(existing);
            auditService.log(actor, "PLAN_UPDATED", "PLAN", saved.getId(), null,
                    pkg.getCode() + "/" + layer.getCode() + "/" + req.getMonth() + " = " + req.getPlannedCumulativeKm() + " km");
            return saved;
        }
        ProgressPlan plan = new ProgressPlan(pkg, layer, req.getMonth(), req.getPlannedCumulativeKm(), actor);
        ProgressPlan saved = progressPlanRepository.save(plan);
        auditService.log(actor, "PLAN_CREATED", "PLAN", saved.getId(), null,
                pkg.getCode() + "/" + layer.getCode() + "/" + req.getMonth() + " = " + req.getPlannedCumulativeKm() + " km");
        return saved;
    }

    @Transactional(readOnly = true)
    public List<com.roadflow.dto.PlanDto> listPlans(Long packageId) {
        List<ProgressPlan> plans;
        if (packageId != null) {
            plans = progressPlanRepository.findByRoadPackageIdOrderByMonthAsc(packageId);
        } else {
            plans = progressPlanRepository.findAll();
        }
        // Mapped inside the transaction: lazy package/layer must not be
        // touched by the controller after the session closes.
        return plans.stream().map(com.roadflow.dto.PlanDto::from).toList();
    }
}
