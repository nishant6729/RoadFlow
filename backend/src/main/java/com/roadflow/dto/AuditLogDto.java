package com.roadflow.dto;

import com.roadflow.model.AuditLog;
import java.time.Instant;

public class AuditLogDto {
    private Long id;
    private Long userId;
    private String action;
    private String entityType;
    private Long entityId;
    private String oldValue;
    private String newValue;
    private Instant timestamp;

    public static AuditLogDto from(AuditLog a) {
        AuditLogDto d = new AuditLogDto();
        d.id = a.getId();
        d.userId = a.getUserId();
        d.action = a.getAction();
        d.entityType = a.getEntityType();
        d.entityId = a.getEntityId();
        d.oldValue = a.getOldValue();
        d.newValue = a.getNewValue();
        d.timestamp = a.getTimestamp();
        return d;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getEntityType() { return entityType; }
    public void setEntityType(String entityType) { this.entityType = entityType; }
    public Long getEntityId() { return entityId; }
    public void setEntityId(Long entityId) { this.entityId = entityId; }
    public String getOldValue() { return oldValue; }
    public void setOldValue(String oldValue) { this.oldValue = oldValue; }
    public String getNewValue() { return newValue; }
    public void setNewValue(String newValue) { this.newValue = newValue; }
    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
}
