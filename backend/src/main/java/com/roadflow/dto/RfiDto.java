package com.roadflow.dto;

import com.roadflow.model.Rfi;
import com.roadflow.model.RfiStatus;
import com.roadflow.util.Chainage;

import java.time.Instant;

public class RfiDto {
    private Long id;
    private String rfiNumber;
    private Long packageId;
    private String packageCode;
    private Long layerId;
    private String layerCode;
    private String layerName;
    private int sequenceNo;
    private int revision;
    private RfiStatus status;
    private String startChainage;
    private String endChainage;
    private int startChainageM;
    private int endChainageM;
    private double lengthKm;
    private String description;
    private String createdByName;
    private String createdByEmail;
    private String assignedEngineerName;
    private String remarks;
    private Instant submittedAt;
    private Instant scheduledAt;
    private Instant inspectedAt;
    private Instant decidedAt;
    private Long version;
    private Instant createdAt;
    private Instant updatedAt;

    public static RfiDto from(Rfi r) {
        RfiDto d = new RfiDto();
        d.id = r.getId();
        d.rfiNumber = r.getRfiNumber();
        d.packageId = r.getRoadPackage().getId();
        d.packageCode = r.getRoadPackage().getCode();
        d.layerId = r.getLayer().getId();
        d.layerCode = r.getLayer().getCode();
        d.layerName = r.getLayer().getName();
        d.sequenceNo = r.getSequenceNo();
        d.revision = r.getRevision();
        d.status = r.getStatus();
        d.startChainageM = r.getStartChainageM();
        d.endChainageM = r.getEndChainageM();
        d.startChainage = Chainage.format(r.getStartChainageM());
        d.endChainage = Chainage.format(r.getEndChainageM());
        d.lengthKm = (r.getEndChainageM() - r.getStartChainageM()) / 1000.0;
        d.description = r.getDescription();
        if (r.getCreatedBy() != null) {
            d.createdByName = r.getCreatedBy().getFullName();
            d.createdByEmail = r.getCreatedBy().getEmail();
        }
        if (r.getAssignedEngineer() != null) {
            d.assignedEngineerName = r.getAssignedEngineer().getFullName();
        }
        d.remarks = r.getRemarks();
        d.submittedAt = r.getSubmittedAt();
        d.scheduledAt = r.getScheduledAt();
        d.inspectedAt = r.getInspectedAt();
        d.decidedAt = r.getDecidedAt();
        d.version = r.getVersion();
        d.createdAt = r.getCreatedAt();
        d.updatedAt = r.getUpdatedAt();
        return d;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRfiNumber() { return rfiNumber; }
    public void setRfiNumber(String rfiNumber) { this.rfiNumber = rfiNumber; }
    public Long getPackageId() { return packageId; }
    public void setPackageId(Long packageId) { this.packageId = packageId; }
    public String getPackageCode() { return packageCode; }
    public void setPackageCode(String packageCode) { this.packageCode = packageCode; }
    public Long getLayerId() { return layerId; }
    public void setLayerId(Long layerId) { this.layerId = layerId; }
    public String getLayerCode() { return layerCode; }
    public void setLayerCode(String layerCode) { this.layerCode = layerCode; }
    public String getLayerName() { return layerName; }
    public void setLayerName(String layerName) { this.layerName = layerName; }
    public int getSequenceNo() { return sequenceNo; }
    public void setSequenceNo(int sequenceNo) { this.sequenceNo = sequenceNo; }
    public int getRevision() { return revision; }
    public void setRevision(int revision) { this.revision = revision; }
    public RfiStatus getStatus() { return status; }
    public void setStatus(RfiStatus status) { this.status = status; }
    public String getStartChainage() { return startChainage; }
    public void setStartChainage(String startChainage) { this.startChainage = startChainage; }
    public String getEndChainage() { return endChainage; }
    public void setEndChainage(String endChainage) { this.endChainage = endChainage; }
    public int getStartChainageM() { return startChainageM; }
    public void setStartChainageM(int startChainageM) { this.startChainageM = startChainageM; }
    public int getEndChainageM() { return endChainageM; }
    public void setEndChainageM(int endChainageM) { this.endChainageM = endChainageM; }
    public double getLengthKm() { return lengthKm; }
    public void setLengthKm(double lengthKm) { this.lengthKm = lengthKm; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getCreatedByName() { return createdByName; }
    public void setCreatedByName(String createdByName) { this.createdByName = createdByName; }
    public String getCreatedByEmail() { return createdByEmail; }
    public void setCreatedByEmail(String createdByEmail) { this.createdByEmail = createdByEmail; }
    public String getAssignedEngineerName() { return assignedEngineerName; }
    public void setAssignedEngineerName(String assignedEngineerName) { this.assignedEngineerName = assignedEngineerName; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }
    public Instant getScheduledAt() { return scheduledAt; }
    public void setScheduledAt(Instant scheduledAt) { this.scheduledAt = scheduledAt; }
    public Instant getInspectedAt() { return inspectedAt; }
    public void setInspectedAt(Instant inspectedAt) { this.inspectedAt = inspectedAt; }
    public Instant getDecidedAt() { return decidedAt; }
    public void setDecidedAt(Instant decidedAt) { this.decidedAt = decidedAt; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
