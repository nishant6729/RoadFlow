package com.roadflow.model;

/** Admin-approval state for a user account (v1.2). New self-registrations start PENDING. */
public enum ApprovalStatus {
    PENDING,
    APPROVED,
    REJECTED
}
