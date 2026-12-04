package com.roadflow.dto;

import com.roadflow.model.Role;

/**
 * Self-service profile update (v1.2). Only fullName/company are editable by
 * the user. If the caller sends `email` or `role`, the request is rejected
 * with 400 — role changes stay admin-only (AdminController) and email is
 * the account identity.
 */
public class UpdateProfileRequest {
    private String fullName;
    private String company;
    /** Rejected when present — email cannot be changed here. */
    private String email;
    /** Rejected when present — role changes are admin-only. */
    private Role role;

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getCompany() { return company; }
    public void setCompany(String company) { this.company = company; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
}
