package com.roadflow.service;

import com.roadflow.dto.OverdueRfiDto;
import com.roadflow.dto.StuckStretchDto;
import com.roadflow.model.ApprovedSegment;
import com.roadflow.model.Layer;
import com.roadflow.model.Rfi;
import com.roadflow.repository.ApprovedSegmentRepository;
import com.roadflow.repository.LayerRepository;
import com.roadflow.repository.PackageRepository;
import com.roadflow.repository.RfiRepository;
import com.roadflow.util.Chainage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Reports.
 * - Stuck stretch: a layer approved > 30 days ago with NO RFI/segment started
 *   for the next layer on that same stretch.
 * - Overdue RFI: Submitted/Scheduled > 48 h without inspection (server clock,
 *   timestamps stored as UTC Instants).
 */
@Service
public class ReportService {

    public static final long STUCK_DAYS = 30;
    public static final long OVERDUE_HOURS = 48;

    private final ApprovedSegmentRepository approvedSegmentRepository;
    private final LayerRepository layerRepository;
    private final RfiRepository rfiRepository;
    private final PackageRepository packageRepository;
    private final ChainageService chainageService;

    public ReportService(ApprovedSegmentRepository approvedSegmentRepository,
                         LayerRepository layerRepository, RfiRepository rfiRepository,
                         PackageRepository packageRepository, ChainageService chainageService) {
        this.approvedSegmentRepository = approvedSegmentRepository;
        this.layerRepository = layerRepository;
        this.rfiRepository = rfiRepository;
        this.packageRepository = packageRepository;
        this.chainageService = chainageService;
    }

    @Transactional(readOnly = true)
    public List<StuckStretchDto> stuckStretches() {
        List<StuckStretchDto> result = new ArrayList<>();
        Instant cutoff = Instant.now().minus(STUCK_DAYS, ChronoUnit.DAYS);
        List<Layer> layers = layerRepository.findAll();
        layers.sort((a, b) -> Integer.compare(a.getOrderIndex(), b.getOrderIndex()));
        for (var pkg : packageRepository.findAll()) {
            for (int i = 0; i < layers.size() - 1; i++) {
                Layer current = layers.get(i);
                Layer next = layers.get(i + 1);
                List<ApprovedSegment> approved = approvedSegmentRepository
                        .findByRoadPackageIdAndLayerId(pkg.getId(), current.getId());
                // Any RFI or approved segment for the next layer on this package.
                List<ChainageService.Interval> nextCovered = new ArrayList<>();
                for (Rfi r : rfiRepository.findByRoadPackageIdAndLayerId(pkg.getId(), next.getId())) {
                    nextCovered.add(new ChainageService.Interval(r.getStartChainageM(), r.getEndChainageM()));
                }
                for (ApprovedSegment s : approvedSegmentRepository
                        .findByRoadPackageIdAndLayerId(pkg.getId(), next.getId())) {
                    nextCovered.add(new ChainageService.Interval(s.getStartChainageM(), s.getEndChainageM()));
                }
                for (ApprovedSegment seg : approved) {
                    if (seg.getApprovedAt().isAfter(cutoff)) {
                        continue; // approved recently — not stuck yet
                    }
                    List<ChainageService.Interval> missing = chainageService.findMissingIntervals(
                            seg.getStartChainageM(), seg.getEndChainageM(), nextCovered);
                    for (ChainageService.Interval m : missing) {
                        StuckStretchDto dto = new StuckStretchDto();
                        dto.setPackageId(pkg.getId());
                        dto.setPackageCode(pkg.getCode());
                        dto.setApprovedLayerCode(current.getCode());
                        dto.setApprovedLayerName(current.getName());
                        dto.setNextLayerCode(next.getCode());
                        dto.setNextLayerName(next.getName());
                        dto.setStartChainage(Chainage.format(m.start()));
                        dto.setEndChainage(Chainage.format(m.end()));
                        dto.setLengthKm(m.length() / 1000.0);
                        dto.setApprovedAt(seg.getApprovedAt());
                        dto.setDaysSinceApproval(Duration.between(seg.getApprovedAt(), Instant.now()).toDays());
                        result.add(dto);
                    }
                }
            }
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<OverdueRfiDto> overdueRfIs() {
        Instant before = Instant.now().minus(OVERDUE_HOURS, ChronoUnit.HOURS);
        List<OverdueRfiDto> result = new ArrayList<>();
        for (Rfi r : rfiRepository.findOverdue(before)) {
            OverdueRfiDto dto = new OverdueRfiDto();
            dto.setRfiId(r.getId());
            dto.setRfiNumber(r.getRfiNumber());
            dto.setPackageCode(r.getRoadPackage().getCode());
            dto.setLayerCode(r.getLayer().getCode());
            dto.setStatus(r.getStatus().name());
            dto.setStartChainage(Chainage.format(r.getStartChainageM()));
            dto.setEndChainage(Chainage.format(r.getEndChainageM()));
            dto.setLastUpdatedAt(r.getUpdatedAt());
            // Waiting time runs from submission, not from the last edit:
            // scheduling the inspection (or any other update) must not reset
            // the 48 h clock. submittedAt is always set for SUBMITTED /
            // SCHEDULED RFIs (submit()/resubmit() set it; the seed sets it).
            Instant waitingSince = r.getSubmittedAt() != null ? r.getSubmittedAt() : r.getUpdatedAt();
            dto.setSubmittedAt(r.getSubmittedAt());
            dto.setHoursWaiting(Duration.between(waitingSince, Instant.now()).toHours());
            result.add(dto);
        }
        return result;
    }
}
