package com.roadflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;

/** Monthly plan upload: package + layer + month + planned cumulative km. */
public class CreatePlanRequest {
    @NotNull
    private Long packageId;
    @NotNull
    private Long layerId;
    @NotBlank
    @Pattern(regexp = "\\d{4}-\\d{2}", message = "month must be YYYY-MM")
    private String month;
    @NotNull
    @PositiveOrZero
    private Double plannedCumulativeKm;

    public Long getPackageId() { return packageId; }
    public void setPackageId(Long packageId) { this.packageId = packageId; }
    public Long getLayerId() { return layerId; }
    public void setLayerId(Long layerId) { this.layerId = layerId; }
    public String getMonth() { return month; }
    public void setMonth(String month) { this.month = month; }
    public Double getPlannedCumulativeKm() { return plannedCumulativeKm; }
    public void setPlannedCumulativeKm(Double plannedCumulativeKm) { this.plannedCumulativeKm = plannedCumulativeKm; }
}
