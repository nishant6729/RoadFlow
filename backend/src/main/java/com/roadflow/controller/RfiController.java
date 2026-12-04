package com.roadflow.controller;

import com.roadflow.dto.*;
import com.roadflow.model.RfiStatus;
import com.roadflow.model.User;
import com.roadflow.repository.AuditLogRepository;
import com.roadflow.service.AuthService;
import com.roadflow.service.RfiService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/rfis")
public class RfiController extends BaseController {

    private final RfiService rfiService;
    private final AuditLogRepository auditLogRepository;

    public RfiController(AuthService authService, RfiService rfiService,
                         AuditLogRepository auditLogRepository) {
        super(authService);
        this.rfiService = rfiService;
        this.auditLogRepository = auditLogRepository;
    }

    @GetMapping
    public ApiResponse<List<RfiDto>> list(
            @RequestParam(required = false) Long packageId,
            @RequestParam(required = false) Long layerId,
            @RequestParam(required = false) RfiStatus status,
            @RequestParam(required = false) boolean mine) {
        User user = currentUser();
        Long mineUserId = mine ? user.getId() : null;
        return ApiResponse.ok(rfiService.list(packageId, layerId, status, mineUserId, user));
    }

    @GetMapping("/{id}")
    public ApiResponse<RfiDto> get(@PathVariable Long id) {
        return ApiResponse.ok(rfiService.get(id, currentUser()));
    }

    @PreAuthorize("hasRole('CONTRACTOR')")
    @PostMapping
    public ApiResponse<RfiDto> create(@Valid @RequestBody CreateRfiRequest req) {
        return ApiResponse.ok(rfiService.create(req, currentUser()), "RFI created as Draft");
    }

    @PreAuthorize("hasRole('CONTRACTOR')")
    @PutMapping("/{id}")
    public ApiResponse<RfiDto> update(@PathVariable Long id, @Valid @RequestBody CreateRfiRequest req) {
        return ApiResponse.ok(rfiService.update(id, req, currentUser()), "RFI updated");
    }

    @PreAuthorize("hasRole('CONTRACTOR')")
    @PostMapping("/{id}/submit")
    public ApiResponse<RfiDto> submit(@PathVariable Long id) {
        return ApiResponse.ok(rfiService.submit(id, currentUser()), "RFI submitted");
    }

    @PreAuthorize("hasRole('ENGINEER')")
    @PostMapping("/{id}/schedule")
    public ApiResponse<RfiDto> schedule(@PathVariable Long id, @RequestBody(required = false) RfiActionRequest req) {
        return ApiResponse.ok(rfiService.schedule(id, req, currentUser()), "RFI scheduled");
    }

    @PreAuthorize("hasRole('ENGINEER')")
    @PostMapping("/{id}/inspect")
    public ApiResponse<RfiDto> inspect(@PathVariable Long id, @RequestBody(required = false) RfiActionRequest req) {
        return ApiResponse.ok(rfiService.inspect(id, req, currentUser()), "RFI inspected");
    }

    @PreAuthorize("hasRole('ENGINEER')")
    @PostMapping("/{id}/approve")
    public ApiResponse<RfiDto> approve(@PathVariable Long id, @RequestBody(required = false) RfiActionRequest req) {
        return ApiResponse.ok(rfiService.approve(id, req, currentUser()), "RFI approved");
    }

    @PreAuthorize("hasRole('ENGINEER')")
    @PostMapping("/{id}/reject")
    public ApiResponse<RfiDto> reject(@PathVariable Long id, @RequestBody(required = false) RfiActionRequest req) {
        return ApiResponse.ok(rfiService.reject(id, req, currentUser()), "RFI rejected");
    }

    @PreAuthorize("hasRole('ENGINEER')")
    @PostMapping("/{id}/partial-approve")
    public ApiResponse<RfiDto> partialApprove(@PathVariable Long id, @RequestBody RfiActionRequest req) {
        return ApiResponse.ok(rfiService.partialApprove(id, req, currentUser()), "RFI partly approved");
    }

    @PreAuthorize("hasRole('CONTRACTOR')")
    @PostMapping("/{id}/resubmit")
    public ApiResponse<RfiDto> resubmit(@PathVariable Long id) {
        return ApiResponse.ok(rfiService.resubmit(id, currentUser()),
                "Rejected RFI resubmitted as a new revision");
    }

    @GetMapping("/{id}/audit")
    public ApiResponse<List<AuditLogDto>> audit(@PathVariable Long id) {
        // Same visibility rule as get(): contractors/engineers only see audit
        // trails for RFIs on their own packages (get() throws 403 otherwise).
        rfiService.get(id, currentUser());
        return ApiResponse.ok(auditLogRepository.findByEntityTypeAndEntityIdOrderByTimestampDesc("RFI", id)
                .stream().map(AuditLogDto::from).toList());
    }
}
