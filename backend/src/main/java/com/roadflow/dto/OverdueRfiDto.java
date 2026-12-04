package com.roadflow.dto;

import java.time.Instant;

public class OverdueRfiDto {
    private Long rfiId;
    private String rfiNumber;
    private String packageCode;
    private String layerCode;
    private String status;
    private String startChainage;
    private String endChainage;
    private Instant lastUpdatedAt;
    private long hoursWaiting;
    /** When the RFI was submitted (the clock the 48 h overdue rule runs from). */
    private Instant submittedAt;

    public Long getRfiId() { return rfiId; }
    public void setRfiId(Long rfiId) { this.rfiId = rfiId; }
    public String getRfiNumber() { return rfiNumber; }
    public void setRfiNumber(String rfiNumber) { this.rfiNumber = rfiNumber; }
    public String getPackageCode() { return packageCode; }
    public void setPackageCode(String packageCode) { this.packageCode = packageCode; }
    public String getLayerCode() { return layerCode; }
    public void setLayerCode(String layerCode) { this.layerCode = layerCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getStartChainage() { return startChainage; }
    public void setStartChainage(String startChainage) { this.startChainage = startChainage; }
    public String getEndChainage() { return endChainage; }
    public void setEndChainage(String endChainage) { this.endChainage = endChainage; }
    public Instant getLastUpdatedAt() { return lastUpdatedAt; }
    public void setLastUpdatedAt(Instant lastUpdatedAt) { this.lastUpdatedAt = lastUpdatedAt; }
    public long getHoursWaiting() { return hoursWaiting; }
    public void setHoursWaiting(long hoursWaiting) { this.hoursWaiting = hoursWaiting; }
    public Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }
}
