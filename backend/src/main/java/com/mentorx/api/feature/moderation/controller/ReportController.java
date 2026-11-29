package com.mentorx.api.feature.moderation.controller;

import com.mentorx.api.common.response.ApiResponse;
import com.mentorx.api.feature.moderation.dto.request.ReportAdditionalInfoRequest;
import com.mentorx.api.feature.moderation.dto.request.ReportCreateRequest;
import com.mentorx.api.feature.moderation.dto.response.ReportResponse;
import com.mentorx.api.feature.moderation.service.ReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * User-facing report endpoints.
 * Any authenticated user can submit reports and view their own report history.
 */
@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    /**
     * Submit a new content report.
     * Reporter identity is taken from security context.
     */
    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReportResponse>> createReport(
            @Valid @RequestBody ReportCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(reportService.createReport(request)));
    }

    /**
     * Get reports submitted by the current user.
     */
    @GetMapping("/my")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<ReportResponse>>> getMyReports(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                reportService.getMyReports(PageRequest.of(page, size, Sort.by("createdAt").descending()))));
    }

    /**
     * Get a specific report detail (only if current user is the reporter).
     */
    @GetMapping("/{reportId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReportResponse>> getMyReportById(
            @PathVariable UUID reportId) {
        return ResponseEntity.ok(ApiResponse.success(reportService.getMyReportById(reportId)));
    }

    /**
     * Provide additional information when report is ON_HOLD.
     */
    @PostMapping("/{reportId}/add-info")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReportResponse>> addInfo(
            @PathVariable UUID reportId,
            @Valid @RequestBody ReportAdditionalInfoRequest request) {
        return ResponseEntity.ok(ApiResponse.success(reportService.addInfo(reportId, request)));
    }
}
