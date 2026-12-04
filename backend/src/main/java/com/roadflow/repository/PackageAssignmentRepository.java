package com.roadflow.repository;

import com.roadflow.model.PackageAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PackageAssignmentRepository extends JpaRepository<PackageAssignment, Long> {
    List<PackageAssignment> findByRoadPackageId(Long packageId);
    List<PackageAssignment> findByUserId(Long userId);

    /** True when the user holds the given assignment role on the package. */
    boolean existsByRoadPackageIdAndUserIdAndAssignmentRole(Long packageId, Long userId, String assignmentRole);
}
