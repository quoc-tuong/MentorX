package com.mentorx.api.feature.moderation.service;

import com.mentorx.api.feature.moderation.dto.request.*;
import com.mentorx.api.feature.moderation.dto.response.ReportDetailResponse;
import com.mentorx.api.feature.moderation.dto.response.ReportResponse;
import com.mentorx.api.feature.moderation.dto.response.ReportStatsResponse;
import com.mentorx.api.feature.moderation.enums.ReportCategory;
import com.mentorx.api.feature.moderation.enums.ReportStatus;
import com.mentorx.api.feature.moderation.enums.ReportTargetType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface ReportService {

    // === User/Mentor APIs ===

    /** Submit a new report (reporter from security context) */
    ReportResponse createReport(ReportCreateRequest request);

    /** Get reports submitted by current user */
    Page<ReportResponse> getMyReports(Pageable pageable);

    /** Get report detail (only if current user is the reporter) */
    ReportResponse getMyReportById(UUID reportId);

    /** Reporter provides additional info when report is ON_HOLD */
    ReportResponse addInfo(UUID reportId, ReportAdditionalInfoRequest request);

    // === Moderator APIs ===

    /** Get report queue with filters */
    Page<ReportDetailResponse> getReportQueue(
            ReportStatus status, ReportCategory category,
            ReportTargetType targetType, Boolean isUrgent,
            UUID assignedToId, Pageable pageable);

    /** Get full report detail (moderator/admin view) */
    ReportDetailResponse getReportDetail(UUID reportId);

    /** Moderator claims an unassigned report */
    ReportDetailResponse claimReport(UUID reportId);

    /** Add moderator notes */
    ReportDetailResponse addNotes(UUID reportId, ReportNotesRequest request);

    /** Request additional info from reporter */
    ReportDetailResponse requestInfo(UUID reportId, ReportInfoRequest request);

    /** Hide reported content temporarily */
    ReportDetailResponse hideContent(UUID reportId);

    /** Resolve report */
    ReportDetailResponse resolveReport(UUID reportId, ReportResolveRequest request);

    /** Dismiss report */
    ReportDetailResponse dismissReport(UUID reportId, ReportDismissRequest request);

    /** Escalate report to admin */
    ReportDetailResponse escalateReport(UUID reportId, ReportEscalateRequest request);

    // === Admin APIs ===

    /** Get all escalated reports */
    Page<ReportDetailResponse> getEscalatedReports(Pageable pageable);

    /** Get report statistics */
    ReportStatsResponse getReportStats();

    /** Admin assigns report to a moderator */
    ReportDetailResponse assignReport(UUID reportId, ReportAssignRequest request);

    /** Admin resolves report (with full powers including ban/suspend) */
    ReportDetailResponse adminResolveReport(UUID reportId, ReportResolveRequest request);

    /** Admin overrides moderator decision */
    ReportDetailResponse overrideReport(UUID reportId, ReportResolveRequest request);

    /** Admin sends escalated report back to moderator */
    ReportDetailResponse sendBackReport(UUID reportId);
}
