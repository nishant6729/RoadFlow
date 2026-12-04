package com.roadflow.service;

import com.roadflow.dto.*;
import com.roadflow.model.Layer;
import com.roadflow.model.ProgressPlan;
import com.roadflow.model.RoadPackage;
import com.roadflow.repository.ApprovedSegmentRepository;
import com.roadflow.repository.LayerRepository;
import com.roadflow.repository.PackageRepository;
import com.roadflow.repository.ProgressPlanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/**
 * Progress calculations. Approved km per package+layer is the UNION of
 * approved segments (overlaps counted once) via ChainageService.
 *
 * DELAY RULE (documented assumption): for each planned month, delayDays is
 * measured from the END of that month. If actual cumulative km at that month
 * is below planned, delayDays = days from that month's end until today
 * (0 if the month has not ended yet — it is not late until its end passes).
 * If actual >= planned, delayDays = 0. Actual cumulative is computed from
 * approved segments whose approvedAt falls on/before that month's end, so a
 * month's row reflects what was actually achieved by then.
 */
@Service
public class ProgressService {

    private final PackageRepository packageRepository;
    private final LayerRepository layerRepository;
    private final ApprovedSegmentRepository approvedSegmentRepository;
    private final ProgressPlanRepository progressPlanRepository;
    private final ChainageService chainageService;

    public ProgressService(PackageRepository packageRepository, LayerRepository layerRepository,
                           ApprovedSegmentRepository approvedSegmentRepository,
                           ProgressPlanRepository progressPlanRepository,
                           ChainageService chainageService) {
        this.packageRepository = packageRepository;
        this.layerRepository = layerRepository;
        this.approvedSegmentRepository = approvedSegmentRepository;
        this.progressPlanRepository = progressPlanRepository;
        this.chainageService = chainageService;
    }

    @Transactional(readOnly = true)
    public List<PackageProgressDto> overview() {
        List<PackageProgressDto> result = new ArrayList<>();
        for (RoadPackage pkg : packageRepository.findAll()) {
            result.add(packageProgress(pkg.getId()));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public PackageProgressDto packageProgress(Long packageId) {
        RoadPackage pkg = packageRepository.findById(packageId)
                .orElseThrow(() -> com.roadflow.exception.ApiException.notFound("Package not found: " + packageId));
        PackageProgressDto dto = new PackageProgressDto();
        dto.setPackageId(pkg.getId());
        dto.setPackageCode(pkg.getCode());
        dto.setPackageName(pkg.getName());
        dto.setTotalKm((pkg.getEndChainageM() - pkg.getStartChainageM()) / 1000.0);
        List<LayerProgressDto> layers = new ArrayList<>();
        for (Layer layer : layerRepository.findAll()) {
            layers.add(layerProgress(pkg, layer));
        }
        layers.sort((a, b) -> Integer.compare(a.getOrderIndex(), b.getOrderIndex()));
        dto.setLayers(layers);
        return dto;
    }

    @Transactional(readOnly = true)
    public LayerProgressDto layerProgress(RoadPackage pkg, Layer layer) {
        List<ChainageService.Interval> merged = chainageService.mergeUnion(
                chainageService.toIntervals(
                        approvedSegmentRepository.findByRoadPackageIdAndLayerId(pkg.getId(), layer.getId())));
        int approvedM = merged.stream().mapToInt(ChainageService.Interval::length).sum();
        double totalKm = (pkg.getEndChainageM() - pkg.getStartChainageM()) / 1000.0;
        double approvedKm = approvedM / 1000.0;
        LayerProgressDto dto = new LayerProgressDto();
        dto.setLayerId(layer.getId());
        dto.setLayerCode(layer.getCode());
        dto.setLayerName(layer.getName());
        dto.setOrderIndex(layer.getOrderIndex());
        dto.setApprovedKm(approvedKm);
        dto.setTotalKm(totalKm);
        dto.setPercentComplete(totalKm > 0 ? approvedKm / totalKm * 100.0 : 0.0);
        dto.setApprovedSegments(merged.stream()
                .map(i -> SegmentDto.of(i.start(), i.end(), "APPROVED"))
                .toList());
        return dto;
    }

    /** Strip view: per-layer approved segments for one package (same data as progress, shaped for the UI strip). */
    @Transactional(readOnly = true)
    public PackageProgressDto stripView(Long packageId) {
        return packageProgress(packageId);
    }

    @Transactional(readOnly = true)
    public List<PlannedVsActualDto> plannedVsActual(Long packageId) {
        RoadPackage pkg = packageRepository.findById(packageId)
                .orElseThrow(() -> com.roadflow.exception.ApiException.notFound("Package not found: " + packageId));
        List<PlannedVsActualDto> rows = new ArrayList<>();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        for (ProgressPlan plan : progressPlanRepository.findByRoadPackageIdOrderByMonthAsc(packageId)) {
            Layer layer = plan.getLayer();
            YearMonth ym = YearMonth.parse(plan.getMonth());
            LocalDate monthEnd = ym.atEndOfMonth();
            // Actual cumulative achieved by end of that month.
            int actualM = chainageService.approvedMetres(
                    approvedSegmentRepository.findByRoadPackageIdAndLayerId(pkg.getId(), layer.getId()).stream()
                            .filter(s -> !s.getApprovedAt().isAfter(monthEnd.atTime(23, 59, 59)
                                    .toInstant(ZoneOffset.UTC)))
                            .map(s -> new ChainageService.Interval(s.getStartChainageM(), s.getEndChainageM()))
                            .toList());
            double actualKm = actualM / 1000.0;
            double planned = plan.getPlannedCumulativeKm();
            PlannedVsActualDto row = new PlannedVsActualDto();
            row.setMonth(plan.getMonth());
            row.setLayerCode(layer.getCode());
            row.setLayerName(layer.getName());
            row.setPlannedCumulativeKm(planned);
            row.setActualCumulativeKm(actualKm);
            row.setVarianceKm(actualKm - planned);
            if (actualKm >= planned) {
                row.setDelayDays(0);
                row.setStatus(actualKm > planned ? "AHEAD" : "ON_TRACK");
            } else {
                long delay = monthEnd.isBefore(today)
                        ? java.time.temporal.ChronoUnit.DAYS.between(monthEnd, today) : 0;
                row.setDelayDays(delay);
                row.setStatus("BEHIND");
            }
            rows.add(row);
        }
        return rows;
    }
}
