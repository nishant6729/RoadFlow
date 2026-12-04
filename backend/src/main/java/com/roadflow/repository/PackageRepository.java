package com.roadflow.repository;

import com.roadflow.model.RoadPackage;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PackageRepository extends JpaRepository<RoadPackage, Long> {
    Optional<RoadPackage> findByCode(String code);

    /**
     * Load the package row with a pessimistic write lock (SELECT ... FOR UPDATE).
     * RfiService locks the package before any RFI write that reads-then-writes
     * per-package state (overlap check, max-sequence+1 numbering, resubmit
     * revision check), so concurrent requests for the same package serialize
     * instead of both passing the check and colliding. The lock is held until
     * the surrounding transaction commits.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM RoadPackage p WHERE p.id = :id")
    Optional<RoadPackage> findByIdForUpdate(@Param("id") Long id);
}
