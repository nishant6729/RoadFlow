package com.roadflow.repository;

import com.roadflow.model.RejectedSegment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RejectedSegmentRepository extends JpaRepository<RejectedSegment, Long> {
    List<RejectedSegment> findByRfiId(Long rfiId);
    List<RejectedSegment> findByRoadPackageIdAndLayerId(Long packageId, Long layerId);
}
