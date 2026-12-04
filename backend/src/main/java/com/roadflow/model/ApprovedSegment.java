package com.roadflow.model;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * A stretch of a layer that an engineer approved. Progress is the union
 * (merged, overlaps counted once) of these segments per package+layer.
 */
@Entity
@Table(name = "approved_segments")
public class ApprovedSegment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rfi_id")
    private Rfi rfi;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "package_id")
    private RoadPackage roadPackage;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "layer_id")
    private Layer layer;

    @Column(name = "start_chainage_m", nullable = false)
    private int startChainageM;

    @Column(name = "end_chainage_m", nullable = false)
    private int endChainageM;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by_id")
    private User approvedBy;

    @Column(name = "approved_at", nullable = false)
    private Instant approvedAt = Instant.now();

    public ApprovedSegment() {
    }

    public ApprovedSegment(Rfi rfi, RoadPackage roadPackage, Layer layer,
                           int startChainageM, int endChainageM, User approvedBy, Instant approvedAt) {
        this.rfi = rfi;
        this.roadPackage = roadPackage;
        this.layer = layer;
        this.startChainageM = startChainageM;
        this.endChainageM = endChainageM;
        this.approvedBy = approvedBy;
        this.approvedAt = approvedAt;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Rfi getRfi() { return rfi; }
    public void setRfi(Rfi rfi) { this.rfi = rfi; }
    public RoadPackage getRoadPackage() { return roadPackage; }
    public void setRoadPackage(RoadPackage roadPackage) { this.roadPackage = roadPackage; }
    public Layer getLayer() { return layer; }
    public void setLayer(Layer layer) { this.layer = layer; }
    public int getStartChainageM() { return startChainageM; }
    public void setStartChainageM(int startChainageM) { this.startChainageM = startChainageM; }
    public int getEndChainageM() { return endChainageM; }
    public void setEndChainageM(int endChainageM) { this.endChainageM = endChainageM; }
    public User getApprovedBy() { return approvedBy; }
    public void setApprovedBy(User approvedBy) { this.approvedBy = approvedBy; }
    public Instant getApprovedAt() { return approvedAt; }
    public void setApprovedAt(Instant approvedAt) { this.approvedAt = approvedAt; }
}
