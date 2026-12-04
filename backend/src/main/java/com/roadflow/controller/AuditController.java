package com.roadflow.controller;

import com.roadflow.dto.ApiResponse;
import com.roadflow.dto.AuditLogDto;
import com.roadflow.repository.AuditLogRepository;
import com.roadflow.service.AuthService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/audit")
public class AuditController extends BaseController {

    private final AuditLogRepository auditLogRepository;

    public AuditController(AuthService authService, AuditLogRepository auditLogRepository) {
        super(authService);
        this.auditLogRepository = auditLogRepository;
    }

    /** Read-only audit trail for one entity. There is no update/delete API. */
    @GetMapping("/{entityType}/{entityId}")
    public ApiResponse<List<AuditLogDto>> byEntity(@PathVariable String entityType,
                                                   @PathVariable Long entityId) {
        return ApiResponse.ok(auditLogRepository
                .findByEntityTypeAndEntityIdOrderByTimestampDesc(entityType.toUpperCase(), entityId)
                .stream().map(AuditLogDto::from).toList());
    }
}
