package com.roadflow.dto;

import java.util.List;

public class LayerProgressDto {
    private Long layerId;
    private String layerCode;
    private String layerName;
    private int orderIndex;
    private double approvedKm;
    private double totalKm;
    private double percentComplete;
    /** Merged approved intervals, for the strip view. */
    private List<SegmentDto> approvedSegments;

    public Long getLayerId() { return layerId; }
    public void setLayerId(Long layerId) { this.layerId = layerId; }
    public String getLayerCode() { return layerCode; }
    public void setLayerCode(String layerCode) { this.layerCode = layerCode; }
    public String getLayerName() { return layerName; }
    public void setLayerName(String layerName) { this.layerName = layerName; }
    public int getOrderIndex() { return orderIndex; }
    public void setOrderIndex(int orderIndex) { this.orderIndex = orderIndex; }
    public double getApprovedKm() { return approvedKm; }
    public void setApprovedKm(double approvedKm) { this.approvedKm = approvedKm; }
    public double getTotalKm() { return totalKm; }
    public void setTotalKm(double totalKm) { this.totalKm = totalKm; }
    public double getPercentComplete() { return percentComplete; }
    public void setPercentComplete(double percentComplete) { this.percentComplete = percentComplete; }
    public List<SegmentDto> getApprovedSegments() { return approvedSegments; }
    public void setApprovedSegments(List<SegmentDto> approvedSegments) { this.approvedSegments = approvedSegments; }
}
