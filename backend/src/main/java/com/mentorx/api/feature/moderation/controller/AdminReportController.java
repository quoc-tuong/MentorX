package com.mentorx.api.feature.moderation.controller;

import com.mentorx.api.common.response.ApiResponse;
import com.mentorx.api.feature.moderation.dto.request.ReportAssignRequest;
import com.mentorx.api.feature.moderation.dto.request.ReportResolveRequest;
import com.mentorx.api.feature.moderation.dto.response.ReportDetailResponse;
import com.mentorx.api.feature.moderation.dto.response.ReportStatsResponse;
import com.mentorx.api.feature.moderation.service.ReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Admin report endpoints.
 * Admin has full powers: assign, resolve (including ban/suspend),
 * override moderator decisions, and access statistics.
 */
@RestController
@RequestMapping("/api/admin/reports")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminReportController {

    private final ReportService reportService;

    /**
     * Get all reports (admin has access to everything).
     */
    @GetMapping
    public ResponseEntity<ApiResponse<Page<ReportDetailResponse>>> getAllReports(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                reportService.getReportQueue(null, null, null, null, null,
                        PageRequest.of(page, size))));
    }

    /**
     * Get only escalated reports that need admin attention.
     */
    @GetMapping("/escalated")
    public ResponseEntity<ApiResponse<Page<ReportDetailResponse>>> getEscalatedReports(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                reportService.getEscalatedReports(
                        PageRequest.of(page, size, Sort.by("escalatedAt").descending()))));
    }

    /**
     * Get report statistics overview.
     */
    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<ReportStatsResponse>> getReportStats() {
        return ResponseEntity.ok(ApiResponse.success(reportService.getReportStats()));
    }

    /**
     * Assign or re-assign a report to a moderator.
     */
    @PostMapping("/{reportId}/assign")
    public ResponseEntity<ApiResponse<ReportDetailResponse>> assignReport(
            @PathVariable UUID reportId,
            @Valid @RequestBody ReportAssignRequest request) {
        return ResponseEntity.ok(ApiResponse.success(reportService.assignReport(reportId, request)));
    }

    /**
     * Admin resolves report (full powers: ban, suspend, financial actions).
     */
    @PostMapping("/{reportId}/resolve")
    public ResponseEntity<ApiResponse<ReportDetailResponse>> adminResolveReport(
            @PathVariable UUID reportId,
            @Valid @RequestBody ReportResolveRequest request) {
        return ResponseEntity.ok(ApiResponse.success(reportService.adminResolveReport(reportId, request)));
    }

    /**
     * Override a moderator's previous decision on a report.
     */
    @PostMapping("/{reportId}/override")
    public ResponseEntity<ApiResponse<ReportDetailResponse>> overrideReport(
            @PathVariable UUID reportId,
            @Valid @RequestBody ReportResolveRequest request) {
        return ResponseEntity.ok(ApiResponse.success(reportService.overrideReport(reportId, request)));
    }

    /**
     * Send an escalated report back to moderator for further review.
     */
    @PostMapping("/{reportId}/send-back")
    public ResponseEntity<ApiResponse<ReportDetailResponse>> sendBackReport(
            @PathVariable UUID reportId) {
        return ResponseEntity.ok(ApiResponse.success(reportService.sendBackReport(reportId)));
    }
}
