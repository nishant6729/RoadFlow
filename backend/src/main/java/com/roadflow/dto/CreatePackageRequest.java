package com.roadflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class CreatePackageRequest {
    @NotBlank
    private String code;
    @NotBlank
    private String name;
    /** Chainage as "km+m", e.g. "0+000". */
    @NotBlank
    private String startChainage;
    @NotBlank
    private String endChainage;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getStartChainage() { return startChainage; }
    public void setStartChainage(String startChainage) { this.startChainage = startChainage; }
    public String getEndChainage() { return endChainage; }
    public void setEndChainage(String endChainage) { this.endChainage = endChainage; }
}
