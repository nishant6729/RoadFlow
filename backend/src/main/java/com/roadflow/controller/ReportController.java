package com.roadflow.controller;

import com.roadflow.dto.ApiResponse;
import com.roadflow.dto.OverdueRfiDto;
import com.roadflow.dto.StuckStretchDto;
import com.roadflow.service.AuthService;
import com.roadflow.service.ReportService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/reports")
public class ReportController extends BaseController {

    private final ReportService reportService;

    public ReportController(AuthService authService, ReportService reportService) {
        super(authService);
        this.reportService = reportService;
    }

    @GetMapping("/stuck-stretches")
    public ApiResponse<List<StuckStretchDto>> stuckStretches() {
        return ApiResponse.ok(reportService.stuckStretches());
    }

    @GetMapping("/overdue-rfis")
    public ApiResponse<List<OverdueRfiDto>> overdueRfIs() {
        return ApiResponse.ok(reportService.overdueRfIs());
    }
}
