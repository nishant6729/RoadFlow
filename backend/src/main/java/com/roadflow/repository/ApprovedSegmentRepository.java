package com.roadflow.repository;

import com.roadflow.model.ApprovedSegment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ApprovedSegmentRepository extends JpaRepository<ApprovedSegment, Long> {
    List<ApprovedSegment> findByRoadPackageIdAndLayerId(Long packageId, Long layerId);
    List<ApprovedSegment> findByRfiId(Long rfiId);
}

