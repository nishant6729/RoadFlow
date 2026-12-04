package com.roadflow.controller;

import com.roadflow.dto.ApiResponse;
import com.roadflow.dto.UpdateProfileRequest;
import com.roadflow.dto.UserDto;
import com.roadflow.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/**
 * Self-service profile (v1.2). A user edits ONLY their own record;
 * role/email changes are rejected (role changes stay admin-only).
 */
@RestController
@RequestMapping("/api/profile")
public class ProfileController extends BaseController {

    public ProfileController(AuthService authService) {
        super(authService);
    }

    @GetMapping("/me")
    public ApiResponse<UserDto> me() {
        return ApiResponse.ok(UserDto.from(currentUser()));
    }

    @PutMapping("/me")
    public ApiResponse<UserDto> updateMe(@Valid @RequestBody UpdateProfileRequest request) {
        return ApiResponse.ok(authService.updateProfile(currentUser(), request), "Profile updated");
    }
}
