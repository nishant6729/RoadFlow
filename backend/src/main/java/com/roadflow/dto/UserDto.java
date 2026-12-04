package com.roadflow.dto;

import com.roadflow.model.ApprovalStatus;
import com.roadflow.model.Role;
import com.roadflow.model.User;

import java.time.Instant;

public class UserDto {
    private Long id;
    private String email;
    private String fullName;
    private Role role;
    private String company;
    private boolean active;
    private boolean emailVerified;
    private ApprovalStatus approvalStatus;
    private Instant approvedAt;

    public static UserDto from(User u) {
        UserDto d = new UserDto();
        d.id = u.getId();
        d.email = u.getEmail();
        d.fullName = u.getFullName();
        d.role = u.getRole();
        d.company = u.getCompany();
        d.active = u.isActive();
        d.emailVerified = u.isEmailVerified();
        d.approvalStatus = u.getApprovalStatus();
        d.approvedAt = u.getApprovedAt();
        return d;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
    public String getCompany() { return company; }
    public void setCompany(String company) { this.company = company; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public boolean isEmailVerified() { return emailVerified; }
    public void setEmailVerified(boolean emailVerified) { this.emailVerified = emailVerified; }
    public ApprovalStatus getApprovalStatus() { return approvalStatus; }
    public void setApprovalStatus(ApprovalStatus approvalStatus) { this.approvalStatus = approvalStatus; }
    public Instant getApprovedAt() { return approvedAt; }
    public void setApprovedAt(Instant approvedAt) { this.approvedAt = approvedAt; }
}
