package com.roadflow.service;

import com.roadflow.dto.CreateRfiRequest;
import com.roadflow.dto.RfiActionRequest;
import com.roadflow.dto.RfiDto;
import com.roadflow.exception.ApiException;
import com.roadflow.model.*;
import com.roadflow.repository.*;
import com.roadflow.util.Chainage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * RFI lifecycle service. Enforces the state machine, the layer-dependency
 * rule, the overlap rule and optimistic locking. All methods are
 * @Transactional; controllers contain no business logic.
 *
 * State machine:
 *   DRAFT -> SUBMITTED -> SCHEDULED -> INSPECTED -> APPROVED | REJECTED | PARTLY_APPROVED
 *   REJECTED -> resubmit -> new revision (R+1) in SUBMITTED
 *   PARTLY_APPROVED -> new revision(s) (R+1, R+2, ...) in DRAFT for the rejected portion(s)
 *
 * Authorization (service level — never frontend-only): a CONTRACTOR may only
 * act on RFIs they created and only on packages they are assigned to; an
 * ENGINEER may only act on RFIs they are assigned to (assigned engineer, or
 * ENGINEER assignment for the package). Role checks alone live in the
 * controllers (@PreAuthorize); ownership/assignment is enforced here.
 *
 * Concurrency: create/update/submit/resubmit lock the package row
 * (SELECT ... FOR UPDATE) before the overlap check / sequence allocation, so
 * concurrent requests for the same package serialize. Same-RFI races are
 * covered by the @Version optimistic lock (-> 409).
 *
 * Inspection gate: approve() requires the latest inspection result to be
 * PASS; partialApprove() requires PASS or PARTIAL. A FAIL inspection can only
 * lead to reject() — failed work can never be (partly) approved.
 */
@Service
public class RfiService {

    private final RfiRepository rfiRepository;
    private final PackageRepository packageRepository;
    private final LayerRepository layerRepository;
    private final UserRepository userRepository;
    private final PackageAssignmentRepository assignmentRepository;
    private final ApprovedSegmentRepository approvedSegmentRepository;
    private final RejectedSegmentRepository rejectedSegmentRepository;
    private final InspectionRepository inspectionRepository;
    private final ChainageService chainageService;
    private final AuditService auditService;

    /** Allowed transitions: current status -> permitted next statuses. */
    private static final Map<RfiStatus, List<RfiStatus>> TRANSITIONS = Map.of(
            RfiStatus.DRAFT, List.of(RfiStatus.SUBMITTED),
            RfiStatus.SUBMITTED, List.of(RfiStatus.SCHEDULED),
            RfiStatus.SCHEDULED, List.of(RfiStatus.INSPECTED),
            RfiStatus.INSPECTED, List.of(RfiStatus.APPROVED, RfiStatus.REJECTED, RfiStatus.PARTLY_APPROVED)
    );

    public RfiService(RfiRepository rfiRepository, PackageRepository packageRepository,
                      LayerRepository layerRepository, UserRepository userRepository,
                      PackageAssignmentRepository assignmentRepository,
                      ApprovedSegmentRepository approvedSegmentRepository,
                      RejectedSegmentRepository rejectedSegmentRepository,
                      InspectionRepository inspectionRepository,
                      ChainageService chainageService, AuditService auditService) {
        this.rfiRepository = rfiRepository;
        this.packageRepository = packageRepository;
        this.layerRepository = layerRepository;
        this.userRepository = userRepository;
        this.assignmentRepository = assignmentRepository;
        this.approvedSegmentRepository = approvedSegmentRepository;
        this.rejectedSegmentRepository = rejectedSegmentRepository;
        this.inspectionRepository = inspectionRepository;
        this.chainageService = chainageService;
        this.auditService = auditService;
    }

    // ------------------------------------------------------------------ create

    @Transactional
    public RfiDto create(CreateRfiRequest req, User creator) {
        // Lock the package row FIRST: the overlap check and the max-sequence+1
        // numbering below are read-then-write, so without the lock two
        // concurrent creates for this package could both pass the check or
        // compute the same sequence number.
        RoadPackage pkg = lockPackage(req.getPackageId());
        requireContractorAssigned(pkg.getId(), creator);
        Layer layer = layerRepository.findById(req.getLayerId())
                .orElseThrow(() -> ApiException.notFound("Layer not found: " + req.getLayerId()));
        int start = Chainage.parse(req.getStartChainage());
        int end = Chainage.parse(req.getEndChainage());
        chainageService.validateRange(start, end, pkg.getStartChainageM(), pkg.getEndChainageM());
        checkNoOverlap(pkg.getId(), layer.getId(), start, end, null);
        // Layer dependency is checked at create time for non-Embankment layers
        // (and again at submit).
        checkLayerDependency(pkg, layer, start, end);

        int sequence = rfiRepository.maxSequenceForPackageLayer(pkg.getId(), layer.getId()) + 1;
        Rfi rfi = new Rfi();
        rfi.setRoadPackage(pkg);
        rfi.setLayer(layer);
        rfi.setSequenceNo(sequence);
        rfi.setRevision(0);
        rfi.setRfiNumber(buildNumber(pkg.getCode(), layer.getCode(), sequence, 0));
        rfi.setStatus(RfiStatus.DRAFT);
        rfi.setStartChainageM(start);
        rfi.setEndChainageM(end);
        rfi.setDescription(req.getDescription());
        rfi.setCreatedBy(creator);
        if (req.getAssignedEngineerId() != null) {
            rfi.setAssignedEngineer(requireEngineer(req.getAssignedEngineerId()));
        }
        Rfi saved = rfiRepository.save(rfi);
        auditService.log(creator, "RFI_CREATED", "RFI", saved.getId(), null,
                saved.getRfiNumber() + " " + saved.getStatus());
        return RfiDto.from(saved);
    }

    // ------------------------------------------------------------------ read

    @Transactional(readOnly = true)
    public List<RfiDto> list(Long packageId, Long layerId, RfiStatus status, Long mineUserId, User actor) {
        List<Rfi> rfis;
        if (mineUserId != null) {
            rfis = rfiRepository.findByCreatedById(mineUserId);
        } else if (packageId != null && layerId != null) {
            rfis = rfiRepository.findByRoadPackageIdAndLayerId(packageId, layerId);
        } else if (packageId != null) {
            rfis = rfiRepository.findByRoadPackageId(packageId);
        } else if (status != null) {
            rfis = rfiRepository.findByStatus(status);
        } else {
            rfis = rfiRepository.findAll();
        }
        if (status != null && (packageId != null || mineUserId != null)) {
            rfis = rfis.stream().filter(r -> r.getStatus() == status).toList();
        }
        // Contractors/engineers only ever see RFIs on their own packages
        // (ADMIN / PROJECT_MANAGER see everything).
        if (actor != null && (actor.getRole() == Role.CONTRACTOR || actor.getRole() == Role.ENGINEER)) {
            rfis = rfis.stream().filter(r -> isVisibleTo(r, actor)).toList();
        }
        return rfis.stream().map(RfiDto::from).toList();
    }

    @Transactional(readOnly = true)
    public RfiDto get(Long id, User actor) {
        Rfi rfi = findRfi(id);
        if (actor != null && (actor.getRole() == Role.CONTRACTOR || actor.getRole() == Role.ENGINEER)
                && !isVisibleTo(rfi, actor)) {
            throw ApiException.forbidden("RFI " + rfi.getRfiNumber()
                    + " is not on a package assigned to you");
        }
        return RfiDto.from(rfi);
    }

    // ------------------------------------------------------------------ update (Draft only)

    @Transactional
    public RfiDto update(Long id, CreateRfiRequest req, User actor) {
        Rfi rfi = findRfi(id);
        lockPackage(rfi.getRoadPackage().getId());
        requireRfiCreator(rfi, actor);
        if (rfi.getStatus() != RfiStatus.DRAFT) {
            throw ApiException.conflict("Only a Draft RFI can be edited (current status: " + rfi.getStatus() + ")");
        }
        int start = Chainage.parse(req.getStartChainage());
        int end = Chainage.parse(req.getEndChainage());
        chainageService.validateRange(start, end, rfi.getRoadPackage().getStartChainageM(),
                rfi.getRoadPackage().getEndChainageM());
        checkNoOverlap(rfi.getRoadPackage().getId(), rfi.getLayer().getId(), start, end, rfi.getId());
        checkLayerDependency(rfi.getRoadPackage(), rfi.getLayer(), start, end);
        String old = rfi.getRfiNumber() + " " + Chainage.formatRange(rfi.getStartChainageM(), rfi.getEndChainageM());
        rfi.setStartChainageM(start);
        rfi.setEndChainageM(end);
        rfi.setDescription(req.getDescription());
        rfi.setUpdatedAt(Instant.now());
        Rfi saved = rfiRepository.save(rfi);
        auditService.log(actor, "RFI_UPDATED", "RFI", saved.getId(), old,
                saved.getRfiNumber() + " " + Chainage.formatRange(start, end));
        return RfiDto.from(saved);
    }

    // ------------------------------------------------------------------ transitions

    @Transactional
    public RfiDto submit(Long id, User actor) {
        Rfi rfi = findRfi(id);
        lockPackage(rfi.getRoadPackage().getId());
        requireRfiCreator(rfi, actor);
        requireTransition(rfi, RfiStatus.SUBMITTED);
        checkNoOverlap(rfi.getRoadPackage().getId(), rfi.getLayer().getId(),
                rfi.getStartChainageM(), rfi.getEndChainageM(), rfi.getId());
        checkLayerDependency(rfi.getRoadPackage(), rfi.getLayer(),
                rfi.getStartChainageM(), rfi.getEndChainageM());
        return transition(rfi, RfiStatus.SUBMITTED, actor, "RFI_SUBMITTED", r -> r.setSubmittedAt(Instant.now()));
    }

    @Transactional
    public RfiDto schedule(Long id, RfiActionRequest req, User actor) {
        Rfi rfi = findRfi(id);
        requireTransition(rfi, RfiStatus.SCHEDULED);
        requireEngineerAuthorized(rfi, actor);
        if (req != null && req.getEngineerId() != null) {
            rfi.setAssignedEngineer(requireEngineer(req.getEngineerId()));
        }
        if (req != null && req.getRemarks() != null) {
            rfi.setRemarks(req.getRemarks());
        }
        return transition(rfi, RfiStatus.SCHEDULED, actor, "RFI_SCHEDULED", r -> r.setScheduledAt(Instant.now()));
    }

    @Transactional
    public RfiDto inspect(Long id, RfiActionRequest req, User actor) {
        Rfi rfi = findRfi(id);
        requireTransition(rfi, RfiStatus.INSPECTED);
        requireEngineerAuthorized(rfi, actor);
        // The result must be explicit and valid. (Previously a missing result
        // silently defaulted to PASS — an inspection with no outcome recorded
        // as a pass.)
        String result = req != null ? req.getInspectionResult() : null;
        if (result == null || result.isBlank()) {
            throw ApiException.badRequest("inspect requires inspectionResult (PASS, FAIL or PARTIAL)");
        }
        result = result.trim().toUpperCase();
        if (!result.equals("PASS") && !result.equals("FAIL") && !result.equals("PARTIAL")) {
            throw ApiException.badRequest("Invalid inspectionResult: " + req.getInspectionResult()
                    + " (expected PASS, FAIL or PARTIAL)");
        }
        String remarks = req != null ? req.getRemarks() : null;
        inspectionRepository.save(new Inspection(rfi, actor, result, remarks));
        if (remarks != null) {
            rfi.setRemarks(remarks);
        }
        return transition(rfi, RfiStatus.INSPECTED, actor, "RFI_INSPECTED", r -> r.setInspectedAt(Instant.now()));
    }

    @Transactional
    public RfiDto approve(Long id, RfiActionRequest req, User actor) {
        Rfi rfi = findRfi(id);
        requireTransition(rfi, RfiStatus.APPROVED);
        requireEngineerAuthorized(rfi, actor);
        // Failed work must never be approved: the latest inspection must be PASS.
        requireInspectionResult(rfi, "PASS");
        if (req != null && req.getRemarks() != null) {
            rfi.setRemarks(req.getRemarks());
        }
        RfiDto dto = transition(rfi, RfiStatus.APPROVED, actor, "RFI_APPROVED", r -> r.setDecidedAt(Instant.now()));
        approvedSegmentRepository.save(new ApprovedSegment(rfi, rfi.getRoadPackage(), rfi.getLayer(),
                rfi.getStartChainageM(), rfi.getEndChainageM(), actor, Instant.now()));
        return dto;
    }

    @Transactional
    public RfiDto reject(Long id, RfiActionRequest req, User actor) {
        Rfi rfi = findRfi(id);
        requireTransition(rfi, RfiStatus.REJECTED);
        requireEngineerAuthorized(rfi, actor);
        String reason = req != null && req.getRemarks() != null ? req.getRemarks() : "Rejected by engineer";
        rfi.setRemarks(reason);
        RfiDto dto = transition(rfi, RfiStatus.REJECTED, actor, "RFI_REJECTED", r -> r.setDecidedAt(Instant.now()));
        rejectedSegmentRepository.save(new RejectedSegment(rfi, rfi.getRoadPackage(), rfi.getLayer(),
                rfi.getStartChainageM(), rfi.getEndChainageM(), reason));
        return dto;
    }

    /**
     * Partial approval: engineer approves sub-range [a,b] inside the RFI range.
     * Approved part becomes an ApprovedSegment, the rest becomes RejectedSegment(s),
     * RFI status becomes PARTLY_APPROVED, and a new Draft revision RFI is created
     * for EACH rejected portion (same RFI number, revision R+1, R+2, ... — revisions
     * increment because (package, layer, sequence, revision) must stay unique).
     */
    @Transactional
    public RfiDto partialApprove(Long id, RfiActionRequest req, User actor) {
        Rfi rfi = findRfi(id);
        requireTransition(rfi, RfiStatus.PARTLY_APPROVED);
        requireEngineerAuthorized(rfi, actor);
        // Only PASS or PARTIAL inspections may be partly approved: a FAIL
        // means no part of the work is acceptable, so the only outcome is reject().
        // A PARTIAL inspection is exactly the flow partial approval exists for.
        requireInspectionResult(rfi, "PASS", "PARTIAL");
        if (req == null || req.getApproveStartChainage() == null || req.getApproveEndChainage() == null) {
            throw ApiException.badRequest("partial-approve requires approveStartChainage and approveEndChainage");
        }
        int a = Chainage.parse(req.getApproveStartChainage());
        int b = Chainage.parse(req.getApproveEndChainage());
        if (a < rfi.getStartChainageM() || b > rfi.getEndChainageM() || a >= b) {
            throw ApiException.badRequest("Approved sub-range " + Chainage.formatRange(a, b)
                    + " must lie strictly inside RFI range "
                    + Chainage.formatRange(rfi.getStartChainageM(), rfi.getEndChainageM()));
        }
        if (a == rfi.getStartChainageM() && b == rfi.getEndChainageM()) {
            throw ApiException.badRequest("Partial approval must approve only part of the range — use approve for the full range");
        }
        String reason = req.getRemarks() != null ? req.getRemarks() : "Partly approved";
        rfi.setRemarks(reason);

        RfiDto dto = transition(rfi, RfiStatus.PARTLY_APPROVED, actor, "RFI_PARTLY_APPROVED",
                r -> r.setDecidedAt(Instant.now()));
        approvedSegmentRepository.save(new ApprovedSegment(rfi, rfi.getRoadPackage(), rfi.getLayer(),
                a, b, actor, Instant.now()));

        // Rejected portions: [start, a) and/or (b, end] — one Draft revision each.
        List<int[]> rejectedPortions = new ArrayList<>();
        if (a > rfi.getStartChainageM()) {
            rejectedPortions.add(new int[]{rfi.getStartChainageM(), a});
        }
        if (b < rfi.getEndChainageM()) {
            rejectedPortions.add(new int[]{b, rfi.getEndChainageM()});
        }
        int revision = rfiRepository.maxRevisionForPackageLayerSequence(
                rfi.getRoadPackage().getId(), rfi.getLayer().getId(), rfi.getSequenceNo());
        for (int[] portion : rejectedPortions) {
            revision++;
            rejectedSegmentRepository.save(new RejectedSegment(rfi, rfi.getRoadPackage(), rfi.getLayer(),
                    portion[0], portion[1], reason));
            Rfi followUp = new Rfi();
            followUp.setRoadPackage(rfi.getRoadPackage());
            followUp.setLayer(rfi.getLayer());
            followUp.setSequenceNo(rfi.getSequenceNo());
            followUp.setRevision(revision);
            followUp.setRfiNumber(buildNumber(rfi.getRoadPackage().getCode(), rfi.getLayer().getCode(),
                    rfi.getSequenceNo(), revision));
            followUp.setStatus(RfiStatus.DRAFT);
            followUp.setStartChainageM(portion[0]);
            followUp.setEndChainageM(portion[1]);
            followUp.setDescription(rfi.getDescription());
            followUp.setCreatedBy(rfi.getCreatedBy());
            followUp.setAssignedEngineer(rfi.getAssignedEngineer());
            followUp.setRemarks("Rework for rejected portion of " + rfi.getRfiNumber() + ": " + reason);
            Rfi savedFollowUp = rfiRepository.save(followUp);
            auditService.log(actor, "RFI_REVISION_CREATED", "RFI", savedFollowUp.getId(),
                    rfi.getRfiNumber(), savedFollowUp.getRfiNumber() + " DRAFT");
        }
        return dto;
    }

    /**
     * Resubmit of a REJECTED RFI: creates a new revision of the same RFI number
     * (R+1) in SUBMITTED status. The rejected RFI itself stays REJECTED.
     */
    @Transactional
    public RfiDto resubmit(Long id, User actor) {
        Rfi rfi = findRfi(id);
        lockPackage(rfi.getRoadPackage().getId());
        requireRfiCreator(rfi, actor);
        if (rfi.getStatus() != RfiStatus.REJECTED) {
            throw ApiException.conflict("Only a Rejected RFI can be resubmitted (current status: " + rfi.getStatus() + ")");
        }
        checkNoOverlap(rfi.getRoadPackage().getId(), rfi.getLayer().getId(),
                rfi.getStartChainageM(), rfi.getEndChainageM(), rfi.getId());
        checkLayerDependency(rfi.getRoadPackage(), rfi.getLayer(),
                rfi.getStartChainageM(), rfi.getEndChainageM());
        int newRevision = rfiRepository.maxRevisionForPackageLayerSequence(
                rfi.getRoadPackage().getId(), rfi.getLayer().getId(), rfi.getSequenceNo()) + 1;
        // Guard against a concurrent resubmit of the same RFI: the package
        // lock serializes resubmits, and this fresh lookup sees a revision
        // created by the transaction that just committed (the loaded RFI copy
        // itself is stale about it — its status legitimately stays REJECTED).
        String newNumber = buildNumber(rfi.getRoadPackage().getCode(), rfi.getLayer().getCode(),
                rfi.getSequenceNo(), newRevision);
        if (rfiRepository.findByRfiNumber(newNumber).isPresent()) {
            throw ApiException.conflict("RFI " + newNumber + " was already created by a resubmission");
        }
        Rfi revision = new Rfi();
        revision.setRoadPackage(rfi.getRoadPackage());
        revision.setLayer(rfi.getLayer());
        revision.setSequenceNo(rfi.getSequenceNo());
        revision.setRevision(newRevision);
        revision.setRfiNumber(newNumber);
        revision.setStatus(RfiStatus.SUBMITTED);
        revision.setStartChainageM(rfi.getStartChainageM());
        revision.setEndChainageM(rfi.getEndChainageM());
        revision.setDescription(rfi.getDescription());
        revision.setCreatedBy(rfi.getCreatedBy());
        revision.setAssignedEngineer(rfi.getAssignedEngineer());
        revision.setSubmittedAt(Instant.now());
        Rfi saved = rfiRepository.save(revision);
        auditService.log(actor, "RFI_RESUBMITTED", "RFI", saved.getId(),
                rfi.getRfiNumber() + " REJECTED", saved.getRfiNumber() + " SUBMITTED");
        return RfiDto.from(saved);
    }

    // ------------------------------------------------------------------ authorization helpers

    /** Serialize per-package RFI writes on the package row (see lock note above). */
    private RoadPackage lockPackage(Long packageId) {
        return packageRepository.findByIdForUpdate(packageId)
                .orElseThrow(() -> ApiException.notFound("Package not found: " + packageId));
    }

    /** Contractor creates only on packages they are assigned to (CONTRACTOR). */
    private void requireContractorAssigned(Long packageId, User actor) {
        if (!assignmentRepository.existsByRoadPackageIdAndUserIdAndAssignmentRole(
                packageId, actor.getId(), "CONTRACTOR")) {
            throw ApiException.forbidden("Contractor " + actor.getEmail()
                    + " is not assigned to package " + packageId);
        }
    }

    /** Contractor mutations (edit/submit/resubmit) only on RFIs they created. */
    private void requireRfiCreator(Rfi rfi, User actor) {
        if (rfi.getCreatedBy() == null || !rfi.getCreatedBy().getId().equals(actor.getId())) {
            throw ApiException.forbidden("Only the contractor who created RFI "
                    + rfi.getRfiNumber() + " can perform this action");
        }
    }

    /**
     * Engineer actions only on RFIs they are authorized for: either the RFI's
     * assigned engineer, or holding an ENGINEER assignment for the package.
     */
    private void requireEngineerAuthorized(Rfi rfi, User actor) {
        if (rfi.getAssignedEngineer() != null
                && rfi.getAssignedEngineer().getId().equals(actor.getId())) {
            return;
        }
        if (assignmentRepository.existsByRoadPackageIdAndUserIdAndAssignmentRole(
                rfi.getRoadPackage().getId(), actor.getId(), "ENGINEER")) {
            return;
        }
        throw ApiException.forbidden("Engineer " + actor.getEmail()
                + " is not assigned to RFI " + rfi.getRfiNumber());
    }

    /** Read visibility for contractors/engineers: own RFIs / own packages. */
    private boolean isVisibleTo(Rfi rfi, User actor) {
        if (actor.getRole() == Role.CONTRACTOR) {
            return (rfi.getCreatedBy() != null && rfi.getCreatedBy().getId().equals(actor.getId()))
                    || assignmentRepository.existsByRoadPackageIdAndUserIdAndAssignmentRole(
                            rfi.getRoadPackage().getId(), actor.getId(), "CONTRACTOR");
        }
        // ENGINEER
        return (rfi.getAssignedEngineer() != null
                && rfi.getAssignedEngineer().getId().equals(actor.getId()))
                || assignmentRepository.existsByRoadPackageIdAndUserIdAndAssignmentRole(
                        rfi.getRoadPackage().getId(), actor.getId(), "ENGINEER");
    }

    /** The user assigned as (or to) an engineer must actually be an ENGINEER. */
    private User requireEngineer(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("Engineer not found: " + userId));
        if (user.getRole() != Role.ENGINEER) {
            throw ApiException.badRequest("User " + user.getEmail()
                    + " is not an ENGINEER (role: " + user.getRole() + ")");
        }
        return user;
    }

    // ------------------------------------------------------------------ inspection helpers

    /** Latest inspection for the RFI (most recent first), or null if none recorded. */
    private Inspection latestInspection(Rfi rfi) {
        List<Inspection> all = inspectionRepository.findByRfiIdOrderByInspectedAtDesc(rfi.getId());
        return all.isEmpty() ? null : all.get(0);
    }

    /**
     * A decision that approves work requires the latest inspection result to
     * be one of the allowed values. Without this, an RFI inspected FAIL could
     * still be approved — the state machine alone cannot catch it, because
     * INSPECTED -> APPROVED is a legal transition whatever the result was.
     */
    private void requireInspectionResult(Rfi rfi, String... allowed) {
        Inspection latest = latestInspection(rfi);
        if (latest == null) {
            throw ApiException.conflict("RFI " + rfi.getRfiNumber()
                    + " has no inspection recorded — it cannot be decided yet");
        }
        for (String a : allowed) {
            if (a.equalsIgnoreCase(latest.getResult())) {
                return;
            }
        }
        throw ApiException.conflict("Latest inspection result for RFI " + rfi.getRfiNumber()
                + " is " + latest.getResult() + " — approval requires "
                + String.join(" or ", allowed));
    }

    private Rfi findRfi(Long id) {
        return rfiRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("RFI not found: " + id));
    }

    private void requireTransition(Rfi rfi, RfiStatus target) {
        List<RfiStatus> allowed = TRANSITIONS.getOrDefault(rfi.getStatus(), List.of());
        if (!allowed.contains(target)) {
            throw ApiException.conflict("Invalid transition: " + rfi.getStatus() + " -> " + target
                    + ". Allowed from " + rfi.getStatus() + ": " + allowed);
        }
    }

    private RfiDto transition(Rfi rfi, RfiStatus target, User actor, String action,
                              java.util.function.Consumer<Rfi> extra) {
        RfiStatus old = rfi.getStatus();
        rfi.setStatus(target);
        rfi.setUpdatedAt(Instant.now());
        if (extra != null) {
            extra.accept(rfi);
        }
        Rfi saved = rfiRepository.save(rfi);
        auditService.log(actor, action, "RFI", saved.getId(), old.name(), target.name());
        return RfiDto.from(saved);
    }

    /** No overlapping OPEN or APPROVED RFI for the same package+layer (adjacent OK). */
    private void checkNoOverlap(Long packageId, Long layerId, int start, int end, Long excludeId) {
        List<ChainageService.Interval> existing = new ArrayList<>();
        for (Rfi r : rfiRepository.findOpenForPackageLayer(packageId, layerId, excludeId)) {
            existing.add(new ChainageService.Interval(r.getStartChainageM(), r.getEndChainageM()));
        }
        // Approved work is checked against approved SEGMENTS, not approved RFI
        // ranges: a PARTLY_APPROVED RFI's range includes its rejected portion,
        // and the follow-up revision for that portion must be allowed to overlap it.
        for (ApprovedSegment s : approvedSegmentRepository.findByRoadPackageIdAndLayerId(packageId, layerId)) {
            existing.add(new ChainageService.Interval(s.getStartChainageM(), s.getEndChainageM()));
        }
        if (chainageService.overlapsAny(start, end, existing)) {
            throw ApiException.conflict("Chainage " + Chainage.formatRange(start, end)
                    + " overlaps an existing RFI for this package and layer");
        }
    }

    /**
     * The layer immediately below must be APPROVED over the ENTIRE requested
     * range. Embankment (order 1) has no layer below and is exempt.
     */
    private void checkLayerDependency(RoadPackage pkg, Layer layer, int start, int end) {
        if (layer.getOrderIndex() <= 1) {
            return;
        }
        Layer below = layerRepository.findByOrderIndex(layer.getOrderIndex() - 1)
                .orElseThrow(() -> ApiException.notFound("Layer below " + layer.getCode() + " not found"));
        List<ChainageService.Interval> approved = chainageService.toIntervals(
                approvedSegmentRepository.findByRoadPackageIdAndLayerId(pkg.getId(), below.getId()));
        List<ChainageService.Interval> missing = chainageService.findMissingIntervals(start, end, approved);
        if (!missing.isEmpty()) {
            throw ApiException.conflict(chainageService.missingIntervalsMessage(below.getCode(), missing)
                    + " — the layer below (" + below.getCode() + ") must be approved over the full range before "
                    + layer.getCode() + " can be submitted");
        }
    }

    public static String buildNumber(String packageCode, String layerCode, int sequence, int revision) {
        return String.format("%s/%s/%04d/R%d", packageCode, layerCode, sequence, revision);
    }
}
