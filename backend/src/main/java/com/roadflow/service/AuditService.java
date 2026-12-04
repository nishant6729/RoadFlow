package com.roadflow.service;

import com.roadflow.model.AuditLog;
import com.roadflow.model.User;
import com.roadflow.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Append-only audit. No update/delete methods exist anywhere for audit logs. */
@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void log(User actor, String action, String entityType, Long entityId,
                    String oldValue, String newValue) {
        Long userId = actor != null ? actor.getId() : null;
        auditLogRepository.save(new AuditLog(userId, action, entityType, entityId, oldValue, newValue));
    }

    @Transactional
    public void log(String action, String entityType, Long entityId, String oldValue, String newValue) {
        auditLogRepository.save(new AuditLog(null, action, entityType, entityId, oldValue, newValue));
    }
}
