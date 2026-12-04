package com.roadflow.controller;

import com.roadflow.dto.ApiResponse;
import com.roadflow.dto.CreatePackageRequest;
import com.roadflow.dto.PackageDto;
import com.roadflow.dto.PackageProgressDto;
import com.roadflow.service.AuthService;
import com.roadflow.service.PackageService;
import com.roadflow.service.ProgressService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/packages")
public class PackageController extends BaseController {

    private final PackageService packageService;
    private final ProgressService progressService;

    public PackageController(AuthService authService, PackageService packageService,
                             ProgressService progressService) {
        super(authService);
        this.packageService = packageService;
        this.progressService = progressService;
    }

    @GetMapping
    public ApiResponse<List<PackageDto>> list() {
        return ApiResponse.ok(packageService.list());
    }

    @GetMapping("/{id}")
    public ApiResponse<PackageDto> get(@PathVariable Long id) {
        return ApiResponse.ok(packageService.get(id));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ApiResponse<PackageDto> create(@Valid @RequestBody CreatePackageRequest req) {
        return ApiResponse.ok(packageService.create(req, currentUser()), "Package created");
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public ApiResponse<PackageDto> update(@PathVariable Long id, @Valid @RequestBody CreatePackageRequest req) {
        return ApiResponse.ok(packageService.update(id, req, currentUser()), "Package updated");
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}/activate")
    public ApiResponse<PackageDto> activate(@PathVariable Long id) {
        return ApiResponse.ok(packageService.setActive(id, true, currentUser()), "Package activated");
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}/deactivate")
    public ApiResponse<PackageDto> deactivate(@PathVariable Long id) {
        return ApiResponse.ok(packageService.setActive(id, false, currentUser()), "Package deactivated");
    }

    @GetMapping("/{id}/progress")
    public ApiResponse<PackageProgressDto> progress(@PathVariable Long id) {
        return ApiResponse.ok(progressService.packageProgress(id));
    }
}
