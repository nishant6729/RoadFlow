package com.roadflow.dto;

/**
 * One row of planned-vs-actual.
 * DELAY RULE (documented assumption): delayDays is measured against the end
 * of the planned month. If actual cumulative km at that month is below the
 * planned cumulative km, the work is behind schedule and delayDays = number
 * of days from that month's end until today (or until the month when actual
 * caught up — this build uses "days since that month's end" while still
 * behind; once actual >= planned the row shows 0). If actual >= planned,
 * delayDays = 0 (on/ ahead of schedule).
 */
public class PlannedVsActualDto {
    private String month;
    private String layerCode;
    private String layerName;
    private double plannedCumulativeKm;
    private double actualCumulativeKm;
    private double varianceKm;
    private long delayDays;
    private String status; // ON_TRACK / BEHIND / AHEAD

    public String getMonth() { return month; }
    public void setMonth(String month) { this.month = month; }
    public String getLayerCode() { return layerCode; }
    public void setLayerCode(String layerCode) { this.layerCode = layerCode; }
    public String getLayerName() { return layerName; }
    public void setLayerName(String layerName) { this.layerName = layerName; }
    public double getPlannedCumulativeKm() { return plannedCumulativeKm; }
    public void setPlannedCumulativeKm(double plannedCumulativeKm) { this.plannedCumulativeKm = plannedCumulativeKm; }
    public double getActualCumulativeKm() { return actualCumulativeKm; }
    public void setActualCumulativeKm(double actualCumulativeKm) { this.actualCumulativeKm = actualCumulativeKm; }
    public double getVarianceKm() { return varianceKm; }
    public void setVarianceKm(double varianceKm) { this.varianceKm = varianceKm; }
    public long getDelayDays() { return delayDays; }
    public void setDelayDays(long delayDays) { this.delayDays = delayDays; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
