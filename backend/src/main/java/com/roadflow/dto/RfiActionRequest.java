package com.roadflow.dto;

/** Body for approve / reject / partial-approve / schedule / inspect actions. */
public class RfiActionRequest {
    private String remarks;
    /** For partial-approve: approved sub-range start, "km+m". */
    private String approveStartChainage;
    /** For partial-approve: approved sub-range end, "km+m". */
    private String approveEndChainage;
    /** For schedule: engineer id to assign. */
    private Long engineerId;
    /** For inspect: PASS / FAIL / PARTIAL. */
    private String inspectionResult;

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public String getApproveStartChainage() { return approveStartChainage; }
    public void setApproveStartChainage(String approveStartChainage) { this.approveStartChainage = approveStartChainage; }
    public String getApproveEndChainage() { return approveEndChainage; }
    public void setApproveEndChainage(String approveEndChainage) { this.approveEndChainage = approveEndChainage; }
    public Long getEngineerId() { return engineerId; }
    public void setEngineerId(Long engineerId) { this.engineerId = engineerId; }
    public String getInspectionResult() { return inspectionResult; }
    public void setInspectionResult(String inspectionResult) { this.inspectionResult = inspectionResult; }
}
