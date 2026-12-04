package com.roadflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class CreateRfiRequest {
    @NotNull
    private Long packageId;
    @NotNull
    private Long layerId;
    /** Chainage as "km+m", e.g. "10+000". */
    @NotBlank
    private String startChainage;
    @NotBlank
    private String endChainage;
    private String description;
    private Long assignedEngineerId;

    public Long getPackageId() { return packageId; }
    public void setPackageId(Long packageId) { this.packageId = packageId; }
    public Long getLayerId() { return layerId; }
    public void setLayerId(Long layerId) { this.layerId = layerId; }
    public String getStartChainage() { return startChainage; }
    public void setStartChainage(String startChainage) { this.startChainage = startChainage; }
    public String getEndChainage() { return endChainage; }
    public void setEndChainage(String endChainage) { this.endChainage = endChainage; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Long getAssignedEngineerId() { return assignedEngineerId; }
    public void setAssignedEngineerId(Long assignedEngineerId) { this.assignedEngineerId = assignedEngineerId; }
}
