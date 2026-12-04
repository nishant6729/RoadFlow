package com.roadflow.repository;

import com.roadflow.model.AuditLog;
import org.springframework.data.repository.Repository;

import java.util.List;

/**
 * Read + append only. This deliberately extends the plain {@link Repository}
 * marker — NOT JpaRepository — so no delete/update methods exist on the
 * audit API at all: the only write is {@code save} (used by AuditService to
 * append), and there is no controller endpoint that mutates audit rows.
 */
public interface AuditLogRepository extends Repository<AuditLog, Long> {
    AuditLog save(AuditLog log);
    List<AuditLog> findByEntityTypeAndEntityIdOrderByTimestampDesc(String entityType, Long entityId);
    List<AuditLog> findByEntityTypeOrderByTimestampDesc(String entityType);
}
