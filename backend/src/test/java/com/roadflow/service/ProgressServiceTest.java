package com.roadflow.service;

import com.roadflow.dto.LayerProgressDto;
import com.roadflow.dto.PackageProgressDto;
import com.roadflow.dto.PlannedVsActualDto;
import com.roadflow.model.ApprovedSegment;
import com.roadflow.model.Layer;
import com.roadflow.model.ProgressPlan;
import com.roadflow.model.RoadPackage;
import com.roadflow.repository.ApprovedSegmentRepository;
import com.roadflow.repository.LayerRepository;
import com.roadflow.repository.PackageRepository;
import com.roadflow.repository.ProgressPlanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProgressServiceTest {

    @Mock private PackageRepository packageRepository;
    @Mock private LayerRepository layerRepository;
    @Mock private ApprovedSegmentRepository approvedSegmentRepository;
    @Mock private ProgressPlanRepository progressPlanRepository;

    private ProgressService service;
    private RoadPackage pkg;
    private Layer gsb;

    @BeforeEach
    void setUp() {
        service = new ProgressService(packageRepository, layerRepository, approvedSegmentRepository,
                progressPlanRepository, new ChainageService());
        pkg = new RoadPackage("PKG-1", "NH-48 Section A", 0, 20000);
        pkg.setId(1L);
        gsb = new Layer("GSB", "GSB", 3);
        gsb.setId(3L);
        lenient().when(packageRepository.findById(1L)).thenReturn(Optional.of(pkg));
        lenient().when(layerRepository.findAll()).thenReturn(List.of(gsb));
    }

    private ApprovedSegment segment(int start, int end, String approvedAt) {
        ApprovedSegment s = new ApprovedSegment();
        s.setStartChainageM(start);
        s.setEndChainageM(end);
        s.setApprovedAt(Instant.parse(approvedAt));
        return s;
    }

    @Test
    void approvedKmCountsOverlapsOnce() {
        // 10+000–10+500 and 10+300–10+700 -> 700 m = 0.7 km, not 0.9 km.
        when(approvedSegmentRepository.findByRoadPackageIdAndLayerId(1L, 3L)).thenReturn(List.of(
                segment(10000, 10500, "2026-12-02T11:00:00Z"),
                segment(10300, 10700, "2026-12-02T11:30:00Z")));
        PackageProgressDto dto = service.packageProgress(1L);
        LayerProgressDto layer = dto.getLayers().get(0);
        assertEquals(0.7, layer.getApprovedKm(), 0.0001);
        assertEquals(3.5, layer.getPercentComplete(), 0.0001); // 0.7 / 20 km
        assertEquals(1, layer.getApprovedSegments().size());
        assertEquals("10+000", layer.getApprovedSegments().get(0).getStartChainage());
        assertEquals("10+700", layer.getApprovedSegments().get(0).getEndChainage());
    }

    @Test
    void panelScenarioGsbProgressIs1Point4Km() {
        // Panel seed: GSB approved 10+000–10+500, 10+700–11+000, 12+000–12+600 = 1.4 km.
        when(approvedSegmentRepository.findByRoadPackageIdAndLayerId(1L, 3L)).thenReturn(List.of(
                segment(10000, 10500, "2026-12-02T11:00:00Z"),
                segment(10700, 11000, "2026-12-02T11:30:00Z"),
                segment(12000, 12600, "2026-12-03T11:00:00Z")));
        LayerProgressDto layer = service.packageProgress(1L).getLayers().get(0);
        assertEquals(1.4, layer.getApprovedKm(), 0.0001);
        assertEquals(7.0, layer.getPercentComplete(), 0.0001);
        assertEquals(3, layer.getApprovedSegments().size());
    }

    @Test
    void plannedVsActualBehindComputesDelayFromMonthEnd() {
        ProgressPlan plan = new ProgressPlan(pkg, gsb, "2026-11", 1.0, null);
        when(progressPlanRepository.findByRoadPackageIdOrderByMonthAsc(1L)).thenReturn(List.of(plan));
        // No GSB approved by end of Nov 2026 -> actual 0 < planned 1.0 -> BEHIND.
        when(approvedSegmentRepository.findByRoadPackageIdAndLayerId(1L, 3L)).thenReturn(List.of(
                segment(10000, 10500, "2026-12-02T11:00:00Z")));
        List<PlannedVsActualDto> rows = service.plannedVsActual(1L);
        assertEquals(1, rows.size());
        assertEquals("BEHIND", rows.get(0).getStatus());
        assertEquals(0.0, rows.get(0).getActualCumulativeKm(), 0.0001);
        assertEquals(1.0, rows.get(0).getPlannedCumulativeKm(), 0.0001);
        assertTrue(rows.get(0).getDelayDays() > 0, "delay should count days since 30 Nov 2026");
    }

    @Test
    void plannedVsActualOnTrackWhenActualMeetsPlan() {
        ProgressPlan plan = new ProgressPlan(pkg, gsb, "2026-12", 0.8, null);
        when(progressPlanRepository.findByRoadPackageIdOrderByMonthAsc(1L)).thenReturn(List.of(plan));
        when(approvedSegmentRepository.findByRoadPackageIdAndLayerId(1L, 3L)).thenReturn(List.of(
                segment(10000, 10500, "2026-12-02T11:00:00Z"),
                segment(10700, 11000, "2026-12-02T11:30:00Z")));
        List<PlannedVsActualDto> rows = service.plannedVsActual(1L);
        assertEquals("ON_TRACK", rows.get(0).getStatus());
        assertEquals(0, rows.get(0).getDelayDays());
        assertEquals(0.8, rows.get(0).getActualCumulativeKm(), 0.0001);
    }
}
