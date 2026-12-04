package com.roadflow.repository;

import com.roadflow.model.Rfi;
import com.roadflow.model.RfiStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface RfiRepository extends JpaRepository<Rfi, Long> {

    Optional<Rfi> findByRfiNumber(String rfiNumber);

    List<Rfi> findByRoadPackageId(Long packageId);

    List<Rfi> findByRoadPackageIdAndLayerId(Long packageId, Long layerId);

    List<Rfi> findByCreatedById(Long userId);

    List<Rfi> findByStatus(RfiStatus status);

    /** Open RFIs (Draft/Submitted/Scheduled/Inspected) for a package+layer — used for overlap checks. */
    @Query("SELECT r FROM Rfi r WHERE r.roadPackage.id = :pkgId AND r.layer.id = :layerId "
            + "AND r.status IN (com.roadflow.model.RfiStatus.DRAFT, com.roadflow.model.RfiStatus.SUBMITTED, "
            + "com.roadflow.model.RfiStatus.SCHEDULED, com.roadflow.model.RfiStatus.INSPECTED) "
            + "AND (:excludeId IS NULL OR r.id <> :excludeId)")
    List<Rfi> findOpenForPackageLayer(@Param("pkgId") Long pkgId, @Param("layerId") Long layerId,
                                      @Param("excludeId") Long excludeId);

    /** Approved RFIs for a package+layer (for overlap checks against approved work). */
    @Query("SELECT r FROM Rfi r WHERE r.roadPackage.id = :pkgId AND r.layer.id = :layerId "
            + "AND r.status IN (com.roadflow.model.RfiStatus.APPROVED, com.roadflow.model.RfiStatus.PARTLY_APPROVED) "
            + "AND (:excludeId IS NULL OR r.id <> :excludeId)")
    List<Rfi> findApprovedForPackageLayer(@Param("pkgId") Long pkgId, @Param("layerId") Long layerId,
                                          @Param("excludeId") Long excludeId);

    /** Highest sequence number used for a package+layer (for RFI numbering). */
    @Query("SELECT COALESCE(MAX(r.sequenceNo), 0) FROM Rfi r "
            + "WHERE r.roadPackage.id = :pkgId AND r.layer.id = :layerId")
    int maxSequenceForPackageLayer(@Param("pkgId") Long pkgId, @Param("layerId") Long layerId);

    /** Highest revision used for one RFI number (package+layer+sequence). */
    @Query("SELECT COALESCE(MAX(r.revision), -1) FROM Rfi r "
            + "WHERE r.roadPackage.id = :pkgId AND r.layer.id = :layerId AND r.sequenceNo = :sequenceNo")
    int maxRevisionForPackageLayerSequence(@Param("pkgId") Long pkgId, @Param("layerId") Long layerId,
                                           @Param("sequenceNo") int sequenceNo);

    /**
     * Overdue: Submitted/Scheduled and waiting for inspection longer than the
     * given instant, measured from SUBMITTED AT — the moment the RFI entered
     * the waiting queue. (Previously this used updatedAt: any later edit, e.g.
     * scheduling the inspection, silently reset the 48 h timer.)
     */
    @Query("SELECT r FROM Rfi r WHERE r.status IN (com.roadflow.model.RfiStatus.SUBMITTED, "
            + "com.roadflow.model.RfiStatus.SCHEDULED) AND r.submittedAt IS NOT NULL AND r.submittedAt < :before")
    List<Rfi> findOverdue(@Param("before") Instant before);

    List<Rfi> findByRoadPackageIdAndLayerIdAndStatus(Long packageId, Long layerId, RfiStatus status);
}
