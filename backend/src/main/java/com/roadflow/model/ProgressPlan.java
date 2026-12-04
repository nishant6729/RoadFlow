package com.roadflow.model;

import jakarta.persistence.*;
import java.time.Instant;

/** Monthly planned cumulative progress for one package+layer. */
@Entity
@Table(name = "progress_plans",
        uniqueConstraints = @UniqueConstraint(columnNames = {"package_id", "layer_id", "month"}))
public class ProgressPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "package_id")
    private RoadPackage roadPackage;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "layer_id")
    private Layer layer;

    /** YYYY-MM, e.g. 2026-11 */
    @Column(nullable = false, length = 7)
    private String month;

    /** Planned cumulative kilometres completed by end of this month. */
    @Column(name = "planned_cumulative_km", nullable = false)
    private double plannedCumulativeKm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_id")
    private User createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public ProgressPlan() {
    }

    public ProgressPlan(RoadPackage roadPackage, Layer layer, String month, double plannedCumulativeKm, User createdBy) {
        this.roadPackage = roadPackage;
        this.layer = layer;
        this.month = month;
        this.plannedCumulativeKm = plannedCumulativeKm;
        this.createdBy = createdBy;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public RoadPackage getRoadPackage() { return roadPackage; }
    public void setRoadPackage(RoadPackage roadPackage) { this.roadPackage = roadPackage; }
    public Layer getLayer() { return layer; }
    public void setLayer(Layer layer) { this.layer = layer; }
    public String getMonth() { return month; }
    public void setMonth(String month) { this.month = month; }
    public double getPlannedCumulativeKm() { return plannedCumulativeKm; }
    public void setPlannedCumulativeKm(double plannedCumulativeKm) { this.plannedCumulativeKm = plannedCumulativeKm; }
    public User getCreatedBy() { return createdBy; }
    public void setCreatedBy(User createdBy) { this.createdBy = createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
