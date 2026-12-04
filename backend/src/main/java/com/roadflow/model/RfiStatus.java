package com.roadflow.model;

/**
 * RFI lifecycle. Server-enforced transitions (see RfiService):
 *   DRAFT -> SUBMITTED -> SCHEDULED -> INSPECTED -> APPROVED | REJECTED | PARTLY_APPROVED
 *   REJECTED -> (resubmit) new revision SUBMITTED (or DRAFT)
 *   PARTLY_APPROVED -> new revision DRAFT is created for the rejected portion.
 */
public enum RfiStatus {
    DRAFT,
    SUBMITTED,
    SCHEDULED,
    INSPECTED,
    APPROVED,
    REJECTED,
    PARTLY_APPROVED
}
