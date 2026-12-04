package com.roadflow.dto;

import com.roadflow.model.RoadPackage;
import com.roadflow.util.Chainage;

public class PackageDto {
    private Long id;
    private String code;
    private String name;
    private String startChainage;
    private String endChainage;
    private int startChainageM;
    private int endChainageM;
    private boolean active;
    private double totalKm;

    public static PackageDto from(RoadPackage p) {
        PackageDto d = new PackageDto();
        d.id = p.getId();
        d.code = p.getCode();
        d.name = p.getName();
        d.startChainageM = p.getStartChainageM();
        d.endChainageM = p.getEndChainageM();
        d.startChainage = Chainage.format(p.getStartChainageM());
        d.endChainage = Chainage.format(p.getEndChainageM());
        d.active = p.isActive();
        d.totalKm = (p.getEndChainageM() - p.getStartChainageM()) / 1000.0;
        return d;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getStartChainage() { return startChainage; }
    public void setStartChainage(String startChainage) { this.startChainage = startChainage; }
    public String getEndChainage() { return endChainage; }
    public void setEndChainage(String endChainage) { this.endChainage = endChainage; }
    public int getStartChainageM() { return startChainageM; }
    public void setStartChainageM(int startChainageM) { this.startChainageM = startChainageM; }
    public int getEndChainageM() { return endChainageM; }
    public void setEndChainageM(int endChainageM) { this.endChainageM = endChainageM; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public double getTotalKm() { return totalKm; }
    public void setTotalKm(double totalKm) { this.totalKm = totalKm; }
}
