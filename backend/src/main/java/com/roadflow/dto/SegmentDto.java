package com.roadflow.dto;

import com.roadflow.util.Chainage;

public class SegmentDto {
    private String startChainage;
    private String endChainage;
    private int startChainageM;
    private int endChainageM;
    private double lengthKm;
    private String status; // APPROVED / REJECTED / OPEN

    public static SegmentDto of(int start, int end, String status) {
        SegmentDto d = new SegmentDto();
        d.startChainageM = start;
        d.endChainageM = end;
        d.startChainage = Chainage.format(start);
        d.endChainage = Chainage.format(end);
        d.lengthKm = (end - start) / 1000.0;
        d.status = status;
        return d;
    }

    public String getStartChainage() { return startChainage; }
    public void setStartChainage(String startChainage) { this.startChainage = startChainage; }
    public String getEndChainage() { return endChainage; }
    public void setEndChainage(String endChainage) { this.endChainage = endChainage; }
    public int getStartChainageM() { return startChainageM; }
    public void setStartChainageM(int startChainageM) { this.startChainageM = startChainageM; }
    public int getEndChainageM() { return endChainageM; }
    public void setEndChainageM(int endChainageM) { this.endChainageM = endChainageM; }
    public double getLengthKm() { return lengthKm; }
    public void setLengthKm(double lengthKm) { this.lengthKm = lengthKm; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
