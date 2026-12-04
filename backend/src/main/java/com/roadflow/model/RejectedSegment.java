package com.roadflow.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "rejected_segments")
public class RejectedSegment {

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

    @Column(length = 1000)
    private String reason;

    @Column(name = "rejected_at", nullable = false)
    private Instant rejectedAt = Instant.now();

    public RejectedSegment() {
    }

    public RejectedSegment(Rfi rfi, RoadPackage roadPackage, Layer layer,
                           int startChainageM, int endChainageM, String reason) {
        this.rfi = rfi;
        this.roadPackage = roadPackage;
        this.layer = layer;
        this.startChainageM = startChainageM;
        this.endChainageM = endChainageM;
        this.reason = reason;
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
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Instant getRejectedAt() { return rejectedAt; }
    public void setRejectedAt(Instant rejectedAt) { this.rejectedAt = rejectedAt; }
}
