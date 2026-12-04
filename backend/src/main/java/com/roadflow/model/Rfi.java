package com.roadflow.model;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Request for Inspection. Chainage stored as integer metres.
 * RFI number format: PKG-1/GSB/0042/R1  (package code / layer code / sequence / revision).
 * Optimistic locking via @Version — concurrent approve on a stale copy returns 409.
 */
@Entity
@Table(name = "rfis", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"package_id", "layer_id", "sequence_no", "revision"})
})
public class Rfi {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rfi_number", nullable = false, unique = true, length = 60)
    private String rfiNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "package_id")
    private RoadPackage roadPackage;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "layer_id")
    private Layer layer;

    /** Sequence per package+layer (0042 in the number). */
    @Column(name = "sequence_no", nullable = false)
    private int sequenceNo;

    /** Revision R0, R1, ... */
    @Column(nullable = false)
    private int revision;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RfiStatus status = RfiStatus.DRAFT;

    @Column(name = "start_chainage_m", nullable = false)
    private int startChainageM;

    @Column(name = "end_chainage_m", nullable = false)
    private int endChainageM;

    @Column(length = 1000)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_id")
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_engineer_id")
    private User assignedEngineer;

    @Column(length = 1000)
    private String remarks;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "scheduled_at")
    private Instant scheduledAt;

    @Column(name = "inspected_at")
    private Instant inspectedAt;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Version
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Rfi() {
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRfiNumber() { return rfiNumber; }
    public void setRfiNumber(String rfiNumber) { this.rfiNumber = rfiNumber; }
    public RoadPackage getRoadPackage() { return roadPackage; }
    public void setRoadPackage(RoadPackage roadPackage) { this.roadPackage = roadPackage; }
    public Layer getLayer() { return layer; }
    public void setLayer(Layer layer) { this.layer = layer; }
    public int getSequenceNo() { return sequenceNo; }
    public void setSequenceNo(int sequenceNo) { this.sequenceNo = sequenceNo; }
    public int getRevision() { return revision; }
    public void setRevision(int revision) { this.revision = revision; }
    public RfiStatus getStatus() { return status; }
    public void setStatus(RfiStatus status) { this.status = status; }
    public int getStartChainageM() { return startChainageM; }
    public void setStartChainageM(int startChainageM) { this.startChainageM = startChainageM; }
    public int getEndChainageM() { return endChainageM; }
    public void setEndChainageM(int endChainageM) { this.endChainageM = endChainageM; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public User getCreatedBy() { return createdBy; }
    public void setCreatedBy(User createdBy) { this.createdBy = createdBy; }
    public User getAssignedEngineer() { return assignedEngineer; }
    public void setAssignedEngineer(User assignedEngineer) { this.assignedEngineer = assignedEngineer; }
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
