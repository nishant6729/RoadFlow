package com.roadflow.dto;

import com.roadflow.model.ProgressPlan;

public class PlanDto {
    private Long id;
    private Long packageId;
    private String packageCode;
    private Long layerId;
    private String layerCode;
    private String month;
    private double plannedCumulativeKm;

    public static PlanDto from(ProgressPlan p) {
        PlanDto d = new PlanDto();
        d.id = p.getId();
        d.packageId = p.getRoadPackage().getId();
        d.packageCode = p.getRoadPackage().getCode();
        d.layerId = p.getLayer().getId();
        d.layerCode = p.getLayer().getCode();
        d.month = p.getMonth();
        d.plannedCumulativeKm = p.getPlannedCumulativeKm();
        return d;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPackageId() { return packageId; }
    public void setPackageId(Long packageId) { this.packageId = packageId; }
    public String getPackageCode() { return packageCode; }
    public void setPackageCode(String packageCode) { this.packageCode = packageCode; }
    public Long getLayerId() { return layerId; }
    public void setLayerId(Long layerId) { this.layerId = layerId; }
    public String getLayerCode() { return layerCode; }
    public void setLayerCode(String layerCode) { this.layerCode = layerCode; }
    public String getMonth() { return month; }
    public void setMonth(String month) { this.month = month; }
    public double getPlannedCumulativeKm() { return plannedCumulativeKm; }
    public void setPlannedCumulativeKm(double plannedCumulativeKm) { this.plannedCumulativeKm = plannedCumulativeKm; }
}
