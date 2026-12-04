package com.roadflow.repository;

import com.roadflow.model.ProgressPlan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProgressPlanRepository extends JpaRepository<ProgressPlan, Long> {
    List<ProgressPlan> findByRoadPackageIdOrderByMonthAsc(Long packageId);
    List<ProgressPlan> findByRoadPackageIdAndLayerIdOrderByMonthAsc(Long packageId, Long layerId);
    Optional<ProgressPlan> findByRoadPackageIdAndLayerIdAndMonth(Long packageId, Long layerId, String month);
}
