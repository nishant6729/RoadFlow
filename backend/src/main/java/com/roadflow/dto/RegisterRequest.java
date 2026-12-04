package com.roadflow.dto;

import com.roadflow.model.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Self-registration (v1.2). ADMIN can never be self-granted: a request with
 * role=ADMIN is rejected with 403 (see AuthService.register). New accounts
 * are created email_verified=false, approval_status=PENDING and receive NO
 * token / NO protected access until BOTH email-verified AND admin-approved.
 */
public class RegisterRequest {
    @NotBlank
    private String fullName;
    @NotBlank @Email
    private String email;
    @NotBlank @Size(min = 8, message = "password must be at least 8 characters")
    private String password;
    @NotBlank
    private String confirmPassword;
    @NotNull
    private Role role;
    private String company;

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getConfirmPassword() { return confirmPassword; }
    public void setConfirmPassword(String confirmPassword) { this.confirmPassword = confirmPassword; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
    public String getCompany() { return company; }
    public void setCompany(String company) { this.company = company; }
}
