package com.roadflow.controller;

import com.roadflow.dto.ApiResponse;
import com.roadflow.dto.CreateUserRequest;
import com.roadflow.dto.UserDto;
import com.roadflow.service.AdminService;
import com.roadflow.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController extends BaseController {

    private final AdminService adminService;

    public AdminController(AuthService authService, AdminService adminService) {
        super(authService);
        this.adminService = adminService;
    }

    @GetMapping("/users")
    public ApiResponse<List<UserDto>> listUsers() {
        return ApiResponse.ok(adminService.listUsers());
    }

    @PostMapping("/users")
    public ApiResponse<UserDto> createUser(@Valid @RequestBody CreateUserRequest req) {
        return ApiResponse.ok(adminService.createUser(req, currentUser()), "User created");
    }

    @PutMapping("/users/{id}")
    public ApiResponse<UserDto> updateUser(@PathVariable Long id, @Valid @RequestBody CreateUserRequest req) {
        return ApiResponse.ok(adminService.updateUser(id, req, currentUser()), "User updated");
    }

    @GetMapping("/dashboard")
    public ApiResponse<Map<String, Object>> dashboard() {
        return ApiResponse.ok(adminService.dashboard());
    }

    // --- v1.2: registration approval (admin-only; /api/admin/** is ADMIN in SecurityConfig) ---

    @GetMapping("/pending-users")
    public ApiResponse<List<UserDto>> pendingUsers() {
        return ApiResponse.ok(adminService.pendingUsers());
    }

    @PostMapping("/users/{id}/approve")
    public ApiResponse<UserDto> approveUser(@PathVariable Long id) {
        return ApiResponse.ok(adminService.approveUser(id, currentUser()), "User approved");
    }

    @PostMapping("/users/{id}/reject")
    public ApiResponse<UserDto> rejectUser(@PathVariable Long id) {
        return ApiResponse.ok(adminService.rejectUser(id, currentUser()), "User rejected");
    }

    /** Manual email-verification fallback when the user cannot use the emailed link. */
    @PostMapping("/users/{id}/verify")
    public ApiResponse<UserDto> verifyUser(@PathVariable Long id) {
        return ApiResponse.ok(adminService.verifyUser(id, currentUser()), "Email marked as verified");
    }
}
