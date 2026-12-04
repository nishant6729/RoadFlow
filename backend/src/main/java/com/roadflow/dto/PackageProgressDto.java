package com.roadflow.dto;

import java.util.List;

public class PackageProgressDto {
    private Long packageId;
    private String packageCode;
    private String packageName;
    private double totalKm;
    private List<LayerProgressDto> layers;

    public Long getPackageId() { return packageId; }
    public void setPackageId(Long packageId) { this.packageId = packageId; }
    public String getPackageCode() { return packageCode; }
    public void setPackageCode(String packageCode) { this.packageCode = packageCode; }
    public String getPackageName() { return packageName; }
    public void setPackageName(String packageName) { this.packageName = packageName; }
    public double getTotalKm() { return totalKm; }
    public void setTotalKm(double totalKm) { this.totalKm = totalKm; }
    public List<LayerProgressDto> getLayers() { return layers; }
    public void setLayers(List<LayerProgressDto> layers) { this.layers = layers; }
}
