package com.roadflow.dto;

import java.time.Instant;

public class StuckStretchDto {
    private Long packageId;
    private String packageCode;
    private String approvedLayerCode;
    private String approvedLayerName;
    private String nextLayerCode;
    private String nextLayerName;
    private String startChainage;
    private String endChainage;
    private double lengthKm;
    private Instant approvedAt;
    private long daysSinceApproval;

    public Long getPackageId() { return packageId; }
    public void setPackageId(Long packageId) { this.packageId = packageId; }
    public String getPackageCode() { return packageCode; }
    public void setPackageCode(String packageCode) { this.packageCode = packageCode; }
    public String getApprovedLayerCode() { return approvedLayerCode; }
    public void setApprovedLayerCode(String approvedLayerCode) { this.approvedLayerCode = approvedLayerCode; }
    public String getApprovedLayerName() { return approvedLayerName; }
    public void setApprovedLayerName(String approvedLayerName) { this.approvedLayerName = approvedLayerName; }
    public String getNextLayerCode() { return nextLayerCode; }
    public void setNextLayerCode(String nextLayerCode) { this.nextLayerCode = nextLayerCode; }
    public String getNextLayerName() { return nextLayerName; }
    public void setNextLayerName(String nextLayerName) { this.nextLayerName = nextLayerName; }
    public String getStartChainage() { return startChainage; }
    public void setStartChainage(String startChainage) { this.startChainage = startChainage; }
    public String getEndChainage() { return endChainage; }
    public void setEndChainage(String endChainage) { this.endChainage = endChainage; }
    public double getLengthKm() { return lengthKm; }
    public void setLengthKm(double lengthKm) { this.lengthKm = lengthKm; }
    public Instant getApprovedAt() { return approvedAt; }
    public void setApprovedAt(Instant approvedAt) { this.approvedAt = approvedAt; }
    public long getDaysSinceApproval() { return daysSinceApproval; }
    public void setDaysSinceApproval(long daysSinceApproval) { this.daysSinceApproval = daysSinceApproval; }
}
