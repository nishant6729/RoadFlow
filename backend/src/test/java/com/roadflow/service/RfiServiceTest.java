package com.roadflow.service;

import com.roadflow.dto.CreateRfiRequest;
import com.roadflow.dto.RfiActionRequest;
import com.roadflow.dto.RfiDto;
import com.roadflow.exception.ApiException;
import com.roadflow.model.*;
import com.roadflow.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RfiServiceTest {

    @Mock private RfiRepository rfiRepository;
    @Mock private PackageRepository packageRepository;
    @Mock private LayerRepository layerRepository;
    @Mock private UserRepository userRepository;
    @Mock private PackageAssignmentRepository assignmentRepository;
    @Mock private ApprovedSegmentRepository approvedSegmentRepository;
    @Mock private RejectedSegmentRepository rejectedSegmentRepository;
    @Mock private InspectionRepository inspectionRepository;
    @Mock private AuditService auditService;

    private RfiService service;
    private RoadPackage pkg;
    private Layer emb, sg, gsb;
    private User contractor, contractor2, engineer, engineer2;

    @BeforeEach
    void setUp() {
        service = new RfiService(rfiRepository, packageRepository, layerRepository, userRepository,
                assignmentRepository, approvedSegmentRepository, rejectedSegmentRepository, inspectionRepository,
                new ChainageService(), auditService);
        pkg = new RoadPackage("PKG-1", "NH-48 Section A", 0, 20000);
        pkg.setId(1L);
        emb = new Layer("Embankment", "EMB", 1); emb.setId(1L);
        sg = new Layer("Subgrade", "SG", 2); sg.setId(2L);
        gsb = new Layer("GSB", "GSB", 3); gsb.setId(3L);
        contractor = new User("con1@roadflow.in", "hash", "Apex Infra", Role.CONTRACTOR, "Apex Infra");
        contractor.setId(6L);
        contractor2 = new User("con2@roadflow.in", "hash", "Shree Constructions", Role.CONTRACTOR, "Shree Constructions");
        contractor2.setId(7L);
        engineer = new User("eng1@roadflow.in", "hash", "Arjun Mehta", Role.ENGINEER, "RoadFlow");
        engineer.setId(3L);
        engineer2 = new User("eng2@roadflow.in", "hash", "Kavya Nair", Role.ENGINEER, "RoadFlow");
        engineer2.setId(4L);

        lenient().when(packageRepository.findById(1L)).thenReturn(Optional.of(pkg));
        lenient().when(packageRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(pkg));
        // Seeded assignments: con1 + eng1 on PKG-1.
        lenient().when(assignmentRepository.existsByRoadPackageIdAndUserIdAndAssignmentRole(eq(1L), eq(6L), eq("CONTRACTOR")))
                .thenReturn(true);
        lenient().when(assignmentRepository.existsByRoadPackageIdAndUserIdAndAssignmentRole(eq(1L), eq(3L), eq("ENGINEER")))
                .thenReturn(true);
        // Default latest inspection is PASS; individual tests override this.
        Inspection pass = new Inspection();
        pass.setResult("PASS");
        lenient().when(inspectionRepository.findByRfiIdOrderByInspectedAtDesc(anyLong()))
                .thenReturn(List.of(pass));
        lenient().when(userRepository.findById(6L)).thenReturn(Optional.of(contractor));
        lenient().when(userRepository.findById(3L)).thenReturn(Optional.of(engineer));

        lenient().when(packageRepository.findById(1L)).thenReturn(Optional.of(pkg));
        lenient().when(layerRepository.findById(1L)).thenReturn(Optional.of(emb));
        lenient().when(layerRepository.findById(2L)).thenReturn(Optional.of(sg));
        lenient().when(layerRepository.findById(3L)).thenReturn(Optional.of(gsb));
        lenient().when(layerRepository.findByOrderIndex(2)).thenReturn(Optional.of(sg));
        lenient().when(layerRepository.findByOrderIndex(1)).thenReturn(Optional.of(emb));
        lenient().when(rfiRepository.save(any(Rfi.class))).thenAnswer(inv -> {
            Rfi r = inv.getArgument(0);
            if (r.getId() == null) r.setId(100L);
            return r;
        });
    }

    private CreateRfiRequest req(Long layerId, String start, String end) {
        CreateRfiRequest r = new CreateRfiRequest();
        r.setPackageId(1L);
        r.setLayerId(layerId);
        r.setStartChainage(start);
        r.setEndChainage(end);
        r.setDescription("test");
        return r;
    }

    private Rfi draftRfi(Long id, Layer layer, int start, int end, RfiStatus status) {
        Rfi r = new Rfi();
        r.setId(id);
        r.setRoadPackage(pkg);
        r.setLayer(layer);
        r.setSequenceNo(1);
        r.setRevision(0);
        r.setRfiNumber("PKG-1/" + layer.getCode() + "/0001/R0");
        r.setStatus(status);
        r.setStartChainageM(start);
        r.setEndChainageM(end);
        r.setCreatedBy(contractor);
        return r;
    }

    private void noOverlap() {
        lenient().when(rfiRepository.findOpenForPackageLayer(anyLong(), anyLong(), any()))
                .thenReturn(List.of());
        lenient().when(rfiRepository.findApprovedForPackageLayer(anyLong(), anyLong(), any()))
                .thenReturn(List.of());
        lenient().when(approvedSegmentRepository.findByRoadPackageIdAndLayerId(anyLong(), anyLong()))
                .thenReturn(List.of());
    }

    // --- create -----------------------------------------------------------

    @Test
    void createEmbankmentDraftGetsCorrectNumber() {
        noOverlap();
        when(rfiRepository.maxSequenceForPackageLayer(1L, 1L)).thenReturn(0);
        RfiDto dto = service.create(req(1L, "10+000", "10+500"), contractor);
        assertEquals("PKG-1/EMB/0001/R0", dto.getRfiNumber());
        assertEquals(RfiStatus.DRAFT, dto.getStatus());
        assertEquals("10+000", dto.getStartChainage());
        assertEquals("10+500", dto.getEndChainage());
    }

    @Test
    void createRejectsOverlapWithOpenRfi() {
        Rfi open = draftRfi(50L, gsb, 10000, 10500, RfiStatus.SUBMITTED);
        when(rfiRepository.findOpenForPackageLayer(eq(1L), eq(3L), isNull())).thenReturn(List.of(open));
        lenient().when(approvedSegmentRepository.findByRoadPackageIdAndLayerId(anyLong(), anyLong()))
                .thenReturn(List.of());
        ApiException ex = assertThrows(ApiException.class,
                () -> service.create(req(3L, "10+400", "10+900"), contractor));
        assertTrue(ex.getMessage().contains("overlaps"));
        assertEquals(409, ex.getStatus().value());
    }

    @Test
    void createAdjacentToOpenRfiIsAllowed() {
        Rfi open = draftRfi(50L, gsb, 10000, 10500, RfiStatus.SUBMITTED);
        when(rfiRepository.findOpenForPackageLayer(eq(1L), eq(3L), isNull())).thenReturn(List.of(open));
        when(approvedSegmentRepository.findByRoadPackageIdAndLayerId(eq(1L), eq(3L))).thenReturn(List.of());
        // SG fully approved over 10+500–10+700 so dependency passes.
        ApprovedSegment below = new ApprovedSegment();
        below.setStartChainageM(10500); below.setEndChainageM(10700);
        when(approvedSegmentRepository.findByRoadPackageIdAndLayerId(eq(1L), eq(2L)))
                .thenReturn(List.of(below));
        when(rfiRepository.maxSequenceForPackageLayer(1L, 3L)).thenReturn(5);
        RfiDto dto = service.create(req(3L, "10+500", "10+700"), contractor);
        assertEquals("PKG-1/GSB/0006/R0", dto.getRfiNumber());
    }

    @Test
    void createRejectsWhenLayerBelowNotApprovedNamingMissingIntervals() {
        noOverlap();
        // SG approved only 10+000–10+500; request GSB 10+000–11+000.
        ApprovedSegment below = new ApprovedSegment();
        below.setStartChainageM(10000); below.setEndChainageM(10500);
        when(approvedSegmentRepository.findByRoadPackageIdAndLayerId(eq(1L), eq(2L)))
                .thenReturn(List.of(below));
        ApiException ex = assertThrows(ApiException.class,
                () -> service.create(req(3L, "10+000", "11+000"), contractor));
        assertTrue(ex.getMessage().contains("SG not approved on 10+500 to 11+000"),
                "message was: " + ex.getMessage());
        assertEquals(409, ex.getStatus().value());
    }

    @Test
    void createRejectsWhenNothingBelowApproved() {
        noOverlap();
        ApiException ex = assertThrows(ApiException.class,
                () -> service.create(req(3L, "10+000", "11+000"), contractor));
        assertTrue(ex.getMessage().contains("SG not approved on 10+000 to 11+000"));
    }

    // --- state machine ------------------------------------------------------

    @Test
    void submitDraftSucceeds() {
        Rfi rfi = draftRfi(10L, emb, 0, 5000, RfiStatus.DRAFT);
        when(rfiRepository.findById(10L)).thenReturn(Optional.of(rfi));
        noOverlap();
        RfiDto dto = service.submit(10L, contractor);
        assertEquals(RfiStatus.SUBMITTED, dto.getStatus());
        assertNotNull(rfi.getSubmittedAt());
    }

    @Test
    void invalidTransitionRejected() {
        Rfi rfi = draftRfi(10L, emb, 0, 5000, RfiStatus.DRAFT);
        when(rfiRepository.findById(10L)).thenReturn(Optional.of(rfi));
        ApiException ex = assertThrows(ApiException.class, () -> service.approve(10L, null, engineer));
        assertTrue(ex.getMessage().contains("Invalid transition"));
        assertEquals(409, ex.getStatus().value());
    }

    @Test
    void scheduleFromSubmittedOnly() {
        Rfi rfi = draftRfi(10L, emb, 0, 5000, RfiStatus.DRAFT);
        when(rfiRepository.findById(10L)).thenReturn(Optional.of(rfi));
        assertThrows(ApiException.class, () -> service.schedule(10L, null, engineer));
    }

    @Test
    void fullFlowToApprovedCreatesSegment() {
        Rfi rfi = draftRfi(10L, emb, 0, 5000, RfiStatus.DRAFT);
        when(rfiRepository.findById(10L)).thenReturn(Optional.of(rfi));
        noOverlap();
        service.submit(10L, contractor);
        service.schedule(10L, null, engineer);
        RfiActionRequest inspectReq = new RfiActionRequest();
        inspectReq.setInspectionResult("PASS");
        service.inspect(10L, inspectReq, engineer);
        RfiDto dto = service.approve(10L, null, engineer);
        assertEquals(RfiStatus.APPROVED, dto.getStatus());
        ArgumentCaptor<ApprovedSegment> cap = ArgumentCaptor.forClass(ApprovedSegment.class);
        verify(approvedSegmentRepository).save(cap.capture());
        assertEquals(0, cap.getValue().getStartChainageM());
        assertEquals(5000, cap.getValue().getEndChainageM());
    }

    @Test
    void rejectFromInspectedCreatesRejectedSegment() {
        Rfi rfi = draftRfi(10L, emb, 0, 5000, RfiStatus.INSPECTED);
        when(rfiRepository.findById(10L)).thenReturn(Optional.of(rfi));
        RfiActionRequest req = new RfiActionRequest();
        req.setRemarks("Compaction failed");
        RfiDto dto = service.reject(10L, req, engineer);
        assertEquals(RfiStatus.REJECTED, dto.getStatus());
        verify(rejectedSegmentRepository).save(any(RejectedSegment.class));
    }

    // --- partial approval ---------------------------------------------------

    @Test
    void partialApproveCreatesSegmentRejectedSegmentAndDraftRevision() {
        Rfi rfi = draftRfi(12L, gsb, 12000, 13000, RfiStatus.INSPECTED);
        rfi.setRfiNumber("PKG-1/GSB/0005/R0");
        rfi.setSequenceNo(5);
        when(rfiRepository.findById(12L)).thenReturn(Optional.of(rfi));
        RfiActionRequest req = new RfiActionRequest();
        req.setApproveStartChainage("12+000");
        req.setApproveEndChainage("12+600");
        req.setRemarks("Thickness shortfall beyond 12+600");
        RfiDto dto = service.partialApprove(12L, req, engineer);
        assertEquals(RfiStatus.PARTLY_APPROVED, dto.getStatus());

        ArgumentCaptor<ApprovedSegment> approved = ArgumentCaptor.forClass(ApprovedSegment.class);
        verify(approvedSegmentRepository).save(approved.capture());
        assertEquals(12000, approved.getValue().getStartChainageM());
        assertEquals(12600, approved.getValue().getEndChainageM());

        ArgumentCaptor<RejectedSegment> rejected = ArgumentCaptor.forClass(RejectedSegment.class);
        verify(rejectedSegmentRepository).save(rejected.capture());
        assertEquals(12600, rejected.getValue().getStartChainageM());
        assertEquals(13000, rejected.getValue().getEndChainageM());

        ArgumentCaptor<Rfi> followUp = ArgumentCaptor.forClass(Rfi.class);
        verify(rfiRepository, atLeastOnce()).save(followUp.capture());
        Rfi revision = followUp.getAllValues().stream()
                .filter(r -> r.getRevision() == 1).findFirst().orElseThrow();
        assertEquals("PKG-1/GSB/0005/R1", revision.getRfiNumber());
        assertEquals(RfiStatus.DRAFT, revision.getStatus());
        assertEquals(12600, revision.getStartChainageM());
        assertEquals(13000, revision.getEndChainageM());
    }

    @Test
    void partialApproveRejectsFullRange() {
        Rfi rfi = draftRfi(12L, gsb, 12000, 13000, RfiStatus.INSPECTED);
        when(rfiRepository.findById(12L)).thenReturn(Optional.of(rfi));
        RfiActionRequest req = new RfiActionRequest();
        req.setApproveStartChainage("12+000");
        req.setApproveEndChainage("13+000");
        assertThrows(ApiException.class, () -> service.partialApprove(12L, req, engineer));
    }

    @Test
    void partialApproveRejectsRangeOutsideRfi() {
        Rfi rfi = draftRfi(12L, gsb, 12000, 13000, RfiStatus.INSPECTED);
        when(rfiRepository.findById(12L)).thenReturn(Optional.of(rfi));
        RfiActionRequest req = new RfiActionRequest();
        req.setApproveStartChainage("11+000");
        req.setApproveEndChainage("12+500");
        assertThrows(ApiException.class, () -> service.partialApprove(12L, req, engineer));
    }

    // --- resubmit -----------------------------------------------------------

    @Test
    void resubmitRejectedCreatesR1Submitted() {
        Rfi rfi = draftRfi(14L, gsb, 13000, 14000, RfiStatus.REJECTED);
        rfi.setRfiNumber("PKG-1/GSB/0006/R0");
        rfi.setSequenceNo(6);
        when(rfiRepository.findById(14L)).thenReturn(Optional.of(rfi));
        noOverlap();
        ApprovedSegment below = new ApprovedSegment();
        below.setStartChainageM(13000); below.setEndChainageM(14000);
        when(approvedSegmentRepository.findByRoadPackageIdAndLayerId(eq(1L), eq(2L)))
                .thenReturn(List.of(below));
        RfiDto dto = service.resubmit(14L, contractor);
        assertEquals("PKG-1/GSB/0006/R1", dto.getRfiNumber());
        assertEquals(RfiStatus.SUBMITTED, dto.getStatus());
    }

    @Test
    void resubmitNonRejectedFails() {
        Rfi rfi = draftRfi(14L, gsb, 13000, 14000, RfiStatus.APPROVED);
        when(rfiRepository.findById(14L)).thenReturn(Optional.of(rfi));
        ApiException ex = assertThrows(ApiException.class, () -> service.resubmit(14L, contractor));
        assertTrue(ex.getMessage().contains("Only a Rejected RFI can be resubmitted"));
    }

    // --- (A) inspection gate ------------------------------------------------

    private Inspection inspectionWith(String result) {
        Inspection in = new Inspection();
        in.setResult(result);
        return in;
    }

    private Rfi inspectedRfi(Long id, Layer layer, int start, int end) {
        Rfi rfi = draftRfi(id, layer, start, end, RfiStatus.INSPECTED);
        when(rfiRepository.findById(id)).thenReturn(Optional.of(rfi));
        return rfi;
    }

    @Test
    void approveAfterFailInspectionIsRejected() {
        inspectedRfi(10L, emb, 0, 5000);
        when(inspectionRepository.findByRfiIdOrderByInspectedAtDesc(10L))
                .thenReturn(List.of(inspectionWith("FAIL")));
        ApiException ex = assertThrows(ApiException.class, () -> service.approve(10L, null, engineer));
        assertEquals(409, ex.getStatus().value());
        assertTrue(ex.getMessage().contains("FAIL"), "message was: " + ex.getMessage());
        verify(approvedSegmentRepository, never()).save(any());
    }

    @Test
    void approveWithoutAnyInspectionIsRejected() {
        inspectedRfi(10L, emb, 0, 5000);
        when(inspectionRepository.findByRfiIdOrderByInspectedAtDesc(10L)).thenReturn(List.of());
        ApiException ex = assertThrows(ApiException.class, () -> service.approve(10L, null, engineer));
        assertEquals(409, ex.getStatus().value());
        assertTrue(ex.getMessage().contains("no inspection recorded"), "message was: " + ex.getMessage());
    }

    @Test
    void partialApproveAfterFailInspectionIsRejected() {
        inspectedRfi(12L, gsb, 12000, 13000);
        when(inspectionRepository.findByRfiIdOrderByInspectedAtDesc(12L))
                .thenReturn(List.of(inspectionWith("FAIL")));
        RfiActionRequest req = new RfiActionRequest();
        req.setApproveStartChainage("12+000");
        req.setApproveEndChainage("12+600");
        ApiException ex = assertThrows(ApiException.class, () -> service.partialApprove(12L, req, engineer));
        assertEquals(409, ex.getStatus().value());
        verify(approvedSegmentRepository, never()).save(any());
    }

    @Test
    void partialApproveAfterPartialInspectionSucceeds() {
        Rfi rfi = inspectedRfi(12L, gsb, 12000, 13000);
        rfi.setRfiNumber("PKG-1/GSB/0005/R0");
        rfi.setSequenceNo(5);
        when(inspectionRepository.findByRfiIdOrderByInspectedAtDesc(12L))
                .thenReturn(List.of(inspectionWith("PARTIAL")));
        RfiActionRequest req = new RfiActionRequest();
        req.setApproveStartChainage("12+000");
        req.setApproveEndChainage("12+600");
        req.setRemarks("Thickness shortfall beyond 12+600");
        RfiDto dto = service.partialApprove(12L, req, engineer);
        assertEquals(RfiStatus.PARTLY_APPROVED, dto.getStatus());
        ArgumentCaptor<ApprovedSegment> approved = ArgumentCaptor.forClass(ApprovedSegment.class);
        verify(approvedSegmentRepository).save(approved.capture());
        assertEquals(12000, approved.getValue().getStartChainageM());
        assertEquals(12600, approved.getValue().getEndChainageM());
    }

    @Test
    void inspectRejectsMissingResult() {
        Rfi rfi = draftRfi(10L, emb, 0, 5000, RfiStatus.SCHEDULED);
        when(rfiRepository.findById(10L)).thenReturn(Optional.of(rfi));
        ApiException ex = assertThrows(ApiException.class, () -> service.inspect(10L, null, engineer));
        assertEquals(400, ex.getStatus().value());
        assertTrue(ex.getMessage().contains("inspectionResult"), "message was: " + ex.getMessage());
    }

    @Test
    void inspectRejectsInvalidResult() {
        Rfi rfi = draftRfi(10L, emb, 0, 5000, RfiStatus.SCHEDULED);
        when(rfiRepository.findById(10L)).thenReturn(Optional.of(rfi));
        RfiActionRequest req = new RfiActionRequest();
        req.setInspectionResult("MAYBE");
        ApiException ex = assertThrows(ApiException.class, () -> service.inspect(10L, req, engineer));
        assertEquals(400, ex.getStatus().value());
        verify(inspectionRepository, never()).save(any());
    }

    @Test
    void inspectNormalizesLowercaseResult() {
        Rfi rfi = draftRfi(10L, emb, 0, 5000, RfiStatus.SCHEDULED);
        when(rfiRepository.findById(10L)).thenReturn(Optional.of(rfi));
        RfiActionRequest req = new RfiActionRequest();
        req.setInspectionResult("pass");
        service.inspect(10L, req, engineer);
        ArgumentCaptor<Inspection> cap = ArgumentCaptor.forClass(Inspection.class);
        verify(inspectionRepository).save(cap.capture());
        assertEquals("PASS", cap.getValue().getResult());
    }

    // --- (B) service-level authorization ------------------------------------

    @Test
    void createByUnassignedContractorIsForbidden() {
        when(assignmentRepository.existsByRoadPackageIdAndUserIdAndAssignmentRole(eq(1L), eq(7L), eq("CONTRACTOR")))
                .thenReturn(false);
        ApiException ex = assertThrows(ApiException.class,
                () -> service.create(req(1L, "10+000", "10+500"), contractor2));
        assertEquals(403, ex.getStatus().value());
    }

    @Test
    void updateByNonCreatorIsForbidden() {
        Rfi rfi = draftRfi(10L, emb, 0, 5000, RfiStatus.DRAFT);
        when(rfiRepository.findById(10L)).thenReturn(Optional.of(rfi));
        ApiException ex = assertThrows(ApiException.class,
                () -> service.update(10L, req(1L, "0+000", "5+000"), contractor2));
        assertEquals(403, ex.getStatus().value());
    }

    @Test
    void submitByNonCreatorIsForbidden() {
        Rfi rfi = draftRfi(10L, emb, 0, 5000, RfiStatus.DRAFT);
        when(rfiRepository.findById(10L)).thenReturn(Optional.of(rfi));
        ApiException ex = assertThrows(ApiException.class, () -> service.submit(10L, contractor2));
        assertEquals(403, ex.getStatus().value());
    }

    @Test
    void resubmitByNonCreatorIsForbidden() {
        Rfi rfi = draftRfi(14L, gsb, 13000, 14000, RfiStatus.REJECTED);
        when(rfiRepository.findById(14L)).thenReturn(Optional.of(rfi));
        ApiException ex = assertThrows(ApiException.class, () -> service.resubmit(14L, contractor2));
        assertEquals(403, ex.getStatus().value());
    }

    @Test
    void approveByUnassignedEngineerIsForbidden() {
        inspectedRfi(10L, emb, 0, 5000);
        // engineer2 is neither the RFI's assigned engineer nor assigned to PKG-1.
        ApiException ex = assertThrows(ApiException.class, () -> service.approve(10L, null, engineer2));
        assertEquals(403, ex.getStatus().value());
        verify(approvedSegmentRepository, never()).save(any());
    }

    @Test
    void approveByAssignedEngineerOfRfiSucceedsWithoutPackageAssignment() {
        Rfi rfi = inspectedRfi(10L, emb, 0, 5000);
        rfi.setAssignedEngineer(engineer2);
        // engineer2 has no ENGINEER assignment for PKG-1, but is the RFI's
        // assigned engineer — that alone authorizes the decision.
        RfiDto dto = service.approve(10L, null, engineer2);
        assertEquals(RfiStatus.APPROVED, dto.getStatus());
    }

    @Test
    void scheduleWithNonEngineerTargetIsRejected() {
        Rfi rfi = draftRfi(10L, emb, 0, 5000, RfiStatus.SUBMITTED);
        when(rfiRepository.findById(10L)).thenReturn(Optional.of(rfi));
        RfiActionRequest req = new RfiActionRequest();
        req.setEngineerId(6L); // con1 — a CONTRACTOR, not an engineer
        ApiException ex = assertThrows(ApiException.class, () -> service.schedule(10L, req, engineer));
        assertEquals(400, ex.getStatus().value());
        assertTrue(ex.getMessage().contains("not an ENGINEER"), "message was: " + ex.getMessage());
    }

    @Test
    void createWithNonEngineerTargetIsRejected() {
        noOverlap();
        when(rfiRepository.maxSequenceForPackageLayer(1L, 1L)).thenReturn(0);
        CreateRfiRequest r = req(1L, "10+000", "10+500");
        r.setAssignedEngineerId(6L); // con1 — a CONTRACTOR
        ApiException ex = assertThrows(ApiException.class, () -> service.create(r, contractor));
        assertEquals(400, ex.getStatus().value());
    }

    @Test
    void getByContractorFromOtherPackageIsForbidden() {
        Rfi rfi = draftRfi(10L, emb, 0, 5000, RfiStatus.DRAFT);
        when(rfiRepository.findById(10L)).thenReturn(Optional.of(rfi));
        ApiException ex = assertThrows(ApiException.class, () -> service.get(10L, contractor2));
        assertEquals(403, ex.getStatus().value());
    }

    @Test
    void listScopesContractorToOwnPackages() {
        Rfi rfi = draftRfi(10L, emb, 0, 5000, RfiStatus.DRAFT);
        when(rfiRepository.findAll()).thenReturn(List.of(rfi));
        // con2 has no assignment on PKG-1 and did not create the RFI.
        assertTrue(service.list(null, null, null, null, contractor2).isEmpty());
        // con1 created it (and is assigned) — visible.
        assertEquals(1, service.list(null, null, null, null, contractor).size());
        // A project manager sees everything.
        User pm = new User("pm@roadflow.in", "hash", "Priya Sharma", Role.PROJECT_MANAGER, "RoadFlow");
        pm.setId(2L);
        assertEquals(1, service.list(null, null, null, null, pm).size());
    }

    @Test
    void resubmitWhenR1AlreadyExistsCreatesR2() {
        // R0 rejected, R1 already exists (itself rejected after rework): a
        // second resubmit of R0 must become R2, not collide on R1.
        Rfi rfi = draftRfi(14L, gsb, 13000, 14000, RfiStatus.REJECTED);
        rfi.setRfiNumber("PKG-1/GSB/0006/R0");
        rfi.setSequenceNo(6);
        when(rfiRepository.findById(14L)).thenReturn(Optional.of(rfi));
        noOverlap();
        ApprovedSegment below = new ApprovedSegment();
        below.setStartChainageM(13000); below.setEndChainageM(14000);
        when(approvedSegmentRepository.findByRoadPackageIdAndLayerId(eq(1L), eq(2L)))
                .thenReturn(List.of(below));
        when(rfiRepository.maxRevisionForPackageLayerSequence(1L, 3L, 6)).thenReturn(1);
        RfiDto dto = service.resubmit(14L, contractor);
        assertEquals("PKG-1/GSB/0006/R2", dto.getRfiNumber());
        assertEquals(RfiStatus.SUBMITTED, dto.getStatus());
    }

    @Test
    void partialApproveFollowUpSkipsExistingRevision() {
        // Parent is R1 and an R2 already exists for this sequence (e.g. a
        // second rejected portion from an earlier partial approval): the new
        // follow-up must be R3, not collide on R2.
        Rfi rfi = inspectedRfi(12L, gsb, 12000, 13000);
        rfi.setRfiNumber("PKG-1/GSB/0005/R1");
        rfi.setSequenceNo(5);
        rfi.setRevision(1);
        when(rfiRepository.maxRevisionForPackageLayerSequence(1L, 3L, 5)).thenReturn(2);
        RfiActionRequest req = new RfiActionRequest();
        req.setApproveStartChainage("12+000");
        req.setApproveEndChainage("12+600");
        service.partialApprove(12L, req, engineer);

        ArgumentCaptor<Rfi> followUp = ArgumentCaptor.forClass(Rfi.class);
        verify(rfiRepository, atLeastOnce()).save(followUp.capture());
        Rfi revision = followUp.getAllValues().stream()
                .filter(x -> x.getRevision() == 3).findFirst().orElseThrow();
        assertEquals("PKG-1/GSB/0005/R3", revision.getRfiNumber());
        assertEquals(RfiStatus.DRAFT, revision.getStatus());
    }

    // --- (D) partial approval / revision history ----------------------------

    @Test
    void partialApproveFollowUpInheritsAssignedEngineerAndLinksParent() {
        Rfi rfi = inspectedRfi(12L, gsb, 12000, 13000);
        rfi.setRfiNumber("PKG-1/GSB/0005/R0");
        rfi.setSequenceNo(5);
        rfi.setAssignedEngineer(engineer);
        RfiActionRequest req = new RfiActionRequest();
        req.setApproveStartChainage("12+000");
        req.setApproveEndChainage("12+600");
        req.setRemarks("Thickness shortfall beyond 12+600");
        service.partialApprove(12L, req, engineer);

        ArgumentCaptor<Rfi> followUp = ArgumentCaptor.forClass(Rfi.class);
        verify(rfiRepository, atLeastOnce()).save(followUp.capture());
        Rfi revision = followUp.getAllValues().stream()
                .filter(x -> x.getRevision() == 1).findFirst().orElseThrow();
        assertEquals("PKG-1/GSB/0005/R1", revision.getRfiNumber());
        assertEquals(5, revision.getSequenceNo()); // same sequence = same RFI lineage
        assertEquals(RfiStatus.DRAFT, revision.getStatus());
        assertEquals(contractor, revision.getCreatedBy());
        assertEquals(engineer, revision.getAssignedEngineer());
        assertTrue(revision.getRemarks().contains("PKG-1/GSB/0005/R0"),
                "follow-up remarks must reference the parent RFI");
    }

    @Test
    void partialApproveMiddleRangeCreatesTwoDraftRevisions() {
        Rfi rfi = inspectedRfi(12L, gsb, 12000, 13000);
        rfi.setRfiNumber("PKG-1/GSB/0005/R0");
        rfi.setSequenceNo(5);
        RfiActionRequest req = new RfiActionRequest();
        req.setApproveStartChainage("12+200");
        req.setApproveEndChainage("12+800");
        req.setRemarks("Only the middle stretch meets spec");
        RfiDto dto = service.partialApprove(12L, req, engineer);
        assertEquals(RfiStatus.PARTLY_APPROVED, dto.getStatus());

        // Only the approved middle sub-range becomes an approved segment.
        ArgumentCaptor<ApprovedSegment> approved = ArgumentCaptor.forClass(ApprovedSegment.class);
        verify(approvedSegmentRepository).save(approved.capture());
        assertEquals(12200, approved.getValue().getStartChainageM());
        assertEquals(12800, approved.getValue().getEndChainageM());

        // Two rejected portions -> two rejected segments + two Draft revisions.
        ArgumentCaptor<RejectedSegment> rejected = ArgumentCaptor.forClass(RejectedSegment.class);
        verify(rejectedSegmentRepository, times(2)).save(rejected.capture());
        assertEquals(List.of(12000, 12800),
                rejected.getAllValues().stream().map(RejectedSegment::getStartChainageM).sorted().toList());

        ArgumentCaptor<Rfi> followUps = ArgumentCaptor.forClass(Rfi.class);
        verify(rfiRepository, atLeastOnce()).save(followUps.capture());
        List<Rfi> revisions = followUps.getAllValues().stream()
                .filter(x -> x.getRevision() >= 1).toList();
        assertEquals(2, revisions.size());
        assertEquals(List.of("PKG-1/GSB/0005/R1", "PKG-1/GSB/0005/R2"),
                revisions.stream().map(Rfi::getRfiNumber).sorted().toList());
        assertTrue(revisions.stream().allMatch(x -> x.getStatus() == RfiStatus.DRAFT));
        assertTrue(revisions.stream().allMatch(x -> x.getSequenceNo() == 5));
    }
}
