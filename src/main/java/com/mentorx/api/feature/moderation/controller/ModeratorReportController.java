package com.mentorx.api.feature.moderation.controller;

import com.mentorx.api.common.response.ApiResponse;
import com.mentorx.api.feature.moderation.dto.request.*;
import com.mentorx.api.feature.moderation.dto.response.ReportDetailResponse;
import com.mentorx.api.feature.moderation.enums.ReportCategory;
import com.mentorx.api.feature.moderation.enums.ReportStatus;
import com.mentorx.api.feature.moderation.enums.ReportTargetType;
import com.mentorx.api.feature.moderation.service.ReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Moderator report endpoints.
 * Moderators can review, investigate, and resolve reports.
 * They cannot ban users or perform financial actions (must escalate to admin).
 */
@RestController
@RequestMapping("/api/moderator/reports")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
public class ModeratorReportController {

    private final ReportService reportService;

    /**
     * Report queue dashboard with filters.
     */
    @GetMapping
    public ResponseEntity<ApiResponse<Page<ReportDetailResponse>>> getReportQueue(
            @RequestParam(required = false) ReportStatus status,
            @RequestParam(required = false) ReportCategory category,
            @RequestParam(required = false) ReportTargetType targetType,
            @RequestParam(required = false) Boolean isUrgent,
            @RequestParam(required = false) UUID assignedToId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                reportService.getReportQueue(status, category, targetType, isUrgent,
                        assignedToId, PageRequest.of(page, size))));
    }

    /**
     * Get full report detail (internal moderator view).
     */
    @GetMapping("/{reportId}")
    public ResponseEntity<ApiResponse<ReportDetailResponse>> getReportDetail(
            @PathVariable UUID reportId) {
        return ResponseEntity.ok(ApiResponse.success(reportService.getReportDetail(reportId)));
    }

    /**
     * Claim an unassigned report for review.
     */
    @PostMapping("/{reportId}/claim")
    public ResponseEntity<ApiResponse<ReportDetailResponse>> claimReport(
            @PathVariable UUID reportId) {
        return ResponseEntity.ok(ApiResponse.success(reportService.claimReport(reportId)));
    }

    /**
     * Add internal moderator notes (not visible to reporter).
     */
    @PostMapping("/{reportId}/notes")
    public ResponseEntity<ApiResponse<ReportDetailResponse>> addNotes(
            @PathVariable UUID reportId,
            @Valid @RequestBody ReportNotesRequest request) {
        return ResponseEntity.ok(ApiResponse.success(reportService.addNotes(reportId, request)));
    }

    /**
     * Request additional info from reporter (puts report ON_HOLD).
     */
    @PostMapping("/{reportId}/request-info")
    public ResponseEntity<ApiResponse<ReportDetailResponse>> requestInfo(
            @PathVariable UUID reportId,
            @Valid @RequestBody ReportInfoRequest request) {
        return ResponseEntity.ok(ApiResponse.success(reportService.requestInfo(reportId, request)));
    }

    /**
     * Temporarily hide the reported content.
     */
    @PostMapping("/{reportId}/hide-content")
    public ResponseEntity<ApiResponse<ReportDetailResponse>> hideContent(
            @PathVariable UUID reportId) {
        return ResponseEntity.ok(ApiResponse.success(reportService.hideContent(reportId)));
    }

    /**
     * Resolve the report (for non-severe actions: warn, remove content).
     */
    @PostMapping("/{reportId}/resolve")
    public ResponseEntity<ApiResponse<ReportDetailResponse>> resolveReport(
            @PathVariable UUID reportId,
            @Valid @RequestBody ReportResolveRequest request) {
        return ResponseEntity.ok(ApiResponse.success(reportService.resolveReport(reportId, request)));
    }

    /**
     * Dismiss the report as invalid.
     */
    @PostMapping("/{reportId}/dismiss")
    public ResponseEntity<ApiResponse<ReportDetailResponse>> dismissReport(
            @PathVariable UUID reportId,
            @Valid @RequestBody ReportDismissRequest request) {
        return ResponseEntity.ok(ApiResponse.success(reportService.dismissReport(reportId, request)));
    }

    /**
     * Escalate the report to admin (for severe cases: ban, financial, legal).
     */
    @PostMapping("/{reportId}/escalate")
    @PreAuthorize("hasRole('MODERATOR')")
    public ResponseEntity<ApiResponse<ReportDetailResponse>> escalateReport(
            @PathVariable UUID reportId,
            @Valid @RequestBody ReportEscalateRequest request) {
        return ResponseEntity.ok(ApiResponse.success(reportService.escalateReport(reportId, request)));
    }
}
