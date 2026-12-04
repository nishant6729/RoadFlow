package com.roadflow.dto;

import com.roadflow.model.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public class LoginRequest {
    @NotBlank
    @Email
    private String email;

    @NotBlank
    private String password;

    /**
     * Optional role the user claims to sign in as. When supplied and different
     * from the account's actual role, login is rejected with 403
     * ("This account is registered as X, not Y"). When omitted, login works
     * exactly as before (seeded/demo accounts use this path).
     */
    private Role role;

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
}
