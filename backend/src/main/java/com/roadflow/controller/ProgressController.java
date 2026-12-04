package com.roadflow.controller;

import com.roadflow.dto.ApiResponse;
import com.roadflow.dto.PackageProgressDto;
import com.roadflow.dto.PlannedVsActualDto;
import com.roadflow.service.AuthService;
import com.roadflow.service.ProgressService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/progress")
public class ProgressController extends BaseController {

    private final ProgressService progressService;

    public ProgressController(AuthService authService, ProgressService progressService) {
        super(authService);
        this.progressService = progressService;
    }

    @GetMapping("/overview")
    public ApiResponse<List<PackageProgressDto>> overview() {
        return ApiResponse.ok(progressService.overview());
    }

    @GetMapping("/packages/{id}")
    public ApiResponse<PackageProgressDto> byPackage(@PathVariable Long id) {
        return ApiResponse.ok(progressService.packageProgress(id));
    }

    @GetMapping("/strip-view")
    public ApiResponse<PackageProgressDto> stripView(@RequestParam Long packageId) {
        return ApiResponse.ok(progressService.stripView(packageId));
    }

    @GetMapping("/planned-vs-actual")
    public ApiResponse<List<PlannedVsActualDto>> plannedVsActual(@RequestParam Long packageId) {
        return ApiResponse.ok(progressService.plannedVsActual(packageId));
    }
}
