package com.roadflow.controller;

import com.roadflow.dto.ApiResponse;
import com.roadflow.dto.CreatePlanRequest;
import com.roadflow.dto.PlanDto;
import com.roadflow.model.ProgressPlan;
import com.roadflow.service.AdminService;
import com.roadflow.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/plans")
public class PlanController extends BaseController {

    private final AdminService adminService;

    public PlanController(AuthService authService, AdminService adminService) {
        super(authService);
        this.adminService = adminService;
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'PROJECT_MANAGER')")
    @PostMapping
    public ApiResponse<Map<String, Object>> create(@Valid @RequestBody CreatePlanRequest req) {
        ProgressPlan plan = adminService.createPlan(req, currentUser());
        return ApiResponse.ok(Map.of(
                "id", plan.getId(),
                "packageId", plan.getRoadPackage().getId(),
                "layerId", plan.getLayer().getId(),
                "month", plan.getMonth(),
                "plannedCumulativeKm", plan.getPlannedCumulativeKm()
        ), "Monthly plan saved");
    }

    @GetMapping
    public ApiResponse<List<PlanDto>> list(@RequestParam(required = false) Long packageId) {
        return ApiResponse.ok(adminService.listPlans(packageId));
    }
}
