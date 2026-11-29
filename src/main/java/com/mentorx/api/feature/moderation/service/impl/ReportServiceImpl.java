package com.mentorx.api.feature.moderation.service.impl;

import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.common.util.SecurityUtils;
import com.mentorx.api.feature.moderation.dto.request.*;
import com.mentorx.api.feature.moderation.dto.response.ReportDetailResponse;
import com.mentorx.api.feature.moderation.dto.response.ReportResponse;
import com.mentorx.api.feature.moderation.dto.response.ReportStatsResponse;
import com.mentorx.api.feature.moderation.entity.Report;
import com.mentorx.api.feature.moderation.enums.ReportCategory;
import com.mentorx.api.feature.moderation.enums.ReportStatus;
import com.mentorx.api.feature.moderation.enums.ReportTargetType;
import com.mentorx.api.feature.moderation.repository.ReportRepository;
import com.mentorx.api.feature.moderation.service.ReportService;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class ReportServiceImpl implements ReportService {

    private final ReportRepository reportRepository;
    private final UserRepository userRepository;

    private static final int ACCUMULATION_THRESHOLD = 3;
    private static final int DUPLICATE_WINDOW_HOURS = 24;

    // ========== User/Mentor APIs ==========

    @Override
    @Transactional
    public ReportResponse createReport(ReportCreateRequest request) {
        UUID currentUserId = SecurityUtils.getCurrentUserId();
        User reporter = findUser(currentUserId);

        // Prevent self-reporting
        if (request.reportedUserId() != null && request.reportedUserId().equals(currentUserId)) {
            throw new AppException(ErrorCode.REPORT_SELF_NOT_ALLOWED);
        }

        // Check for duplicates (same reporter, same target, within 24h)
        List<Report> duplicates = reportRepository.findDuplicates(
                currentUserId, request.targetType(), request.targetId(),
                LocalDateTime.now().minusHours(DUPLICATE_WINDOW_HOURS));

        if (!duplicates.isEmpty()) {
            // Increment similar count on original and mark new as duplicate
            Report original = duplicates.get(0);
            original.setSimilarReportCount(original.getSimilarReportCount() + 1);
            reportRepository.save(original);

            throw new AppException(ErrorCode.REPORT_DUPLICATE);
        }

        User reportedUser = null;
        if (request.reportedUserId() != null) {
            reportedUser = findUser(request.reportedUserId());
        }

        Report report = new Report();
        report.setReporter(reporter);
        report.setTargetType(request.targetType());
        report.setTargetId(request.targetId());
        report.setReportedUser(reportedUser);
        report.setReportCategory(request.reportCategory());
        report.setReason(request.reason());
        report.setReportContext(request.reportContext());

        if (request.evidenceUrls() != null && !request.evidenceUrls().isEmpty()) {
            Map<String, Object> evidenceUrls = new HashMap<>();
            evidenceUrls.put("urls", request.evidenceUrls());
            report.setEvidenceUrls(evidenceUrls);
        }

        // Auto-triage: set priority and urgency based on category
        applyAutoTriage(report, request.targetType(), request.targetId());

        Report saved = reportRepository.save(report);
        log.info("Report created: id={}, category={}, priority={}, urgent={}",
                saved.getId(), saved.getReportCategory(), saved.getPriorityLevel(), saved.getIsUrgent());

        return toUserResponse(saved);
    }

    @Override
    public Page<ReportResponse> getMyReports(Pageable pageable) {
        UUID currentUserId = SecurityUtils.getCurrentUserId();
        return reportRepository.findByReporterIdOrderByCreatedAtDesc(currentUserId, pageable)
                .map(this::toUserResponse);
    }

    @Override
    public ReportResponse getMyReportById(UUID reportId) {
        UUID currentUserId = SecurityUtils.getCurrentUserId();
        Report report = findReport(reportId);

        if (!report.getReporter().getId().equals(currentUserId)) {
            throw new AppException(ErrorCode.REPORT_UNAUTHORIZED);
        }

        return toUserResponse(report);
    }

    @Override
    @Transactional
    public ReportResponse addInfo(UUID reportId, ReportAdditionalInfoRequest request) {
        UUID currentUserId = SecurityUtils.getCurrentUserId();
        Report report = findReport(reportId);

        if (!report.getReporter().getId().equals(currentUserId)) {
            throw new AppException(ErrorCode.REPORT_UNAUTHORIZED);
        }

        if (report.getStatus() != ReportStatus.ON_HOLD) {
            throw new AppException(ErrorCode.INVALID_REPORT_STATUS,
                    "Can only add info when report is ON_HOLD");
        }

        report.provideAdditionalInfo(request.additionalInfo());
        return toUserResponse(reportRepository.save(report));
    }

    // ========== Moderator APIs ==========

    @Override
    public Page<ReportDetailResponse> getReportQueue(
            ReportStatus status, ReportCategory category,
            ReportTargetType targetType, Boolean isUrgent,
            UUID assignedToId, Pageable pageable) {
        return reportRepository.findWithFilters(status, category, targetType, isUrgent, assignedToId, pageable)
                .map(this::toDetailResponse);
    }

    @Override
    public ReportDetailResponse getReportDetail(UUID reportId) {
        return toDetailResponse(findReport(reportId));
    }

    @Override
    @Transactional
    public ReportDetailResponse claimReport(UUID reportId) {
        UUID currentUserId = SecurityUtils.getCurrentUserId();
        User moderator = findUser(currentUserId);
        Report report = findReport(reportId);

        report.claim(moderator);
        log.info("Report claimed: id={}, moderator={}", reportId, currentUserId);
        return toDetailResponse(reportRepository.save(report));
    }

    @Override
    @Transactional
    public ReportDetailResponse addNotes(UUID reportId, ReportNotesRequest request) {
        Report report = findReport(reportId);

        String existingNotes = report.getModeratorNotes();
        String newNotes = (existingNotes != null ? existingNotes + "\n---\n" : "") + request.notes();
        report.setModeratorNotes(newNotes);

        return toDetailResponse(reportRepository.save(report));
    }

    @Override
    @Transactional
    public ReportDetailResponse requestInfo(UUID reportId, ReportInfoRequest request) {
        Report report = findReport(reportId);
        report.requestInfo(request.message());
        log.info("Info requested for report: id={}", reportId);
        return toDetailResponse(reportRepository.save(report));
    }

    @Override
    @Transactional
    public ReportDetailResponse hideContent(UUID reportId) {
        Report report = findReport(reportId);
        report.hideContent();
        log.info("Content hidden for report: id={}", reportId);
        return toDetailResponse(reportRepository.save(report));
    }

    @Override
    @Transactional
    public ReportDetailResponse resolveReport(UUID reportId, ReportResolveRequest request) {
        Report report = findReport(reportId);

        if (report.isResolved()) {
            throw new AppException(ErrorCode.REPORT_ALREADY_RESOLVED);
        }

        report.resolve(request.actionTaken(), request.moderatorNotes(), request.isUpheld());
        log.info("Report resolved: id={}, action={}, upheld={}", reportId, request.actionTaken(), request.isUpheld());
        return toDetailResponse(reportRepository.save(report));
    }

    @Override
    @Transactional
    public ReportDetailResponse dismissReport(UUID reportId, ReportDismissRequest request) {
        Report report = findReport(reportId);

        if (report.isResolved()) {
            throw new AppException(ErrorCode.REPORT_ALREADY_RESOLVED);
        }

        report.dismiss(request.moderatorNotes());
        log.info("Report dismissed: id={}", reportId);
        return toDetailResponse(reportRepository.save(report));
    }

    @Override
    @Transactional
    public ReportDetailResponse escalateReport(UUID reportId, ReportEscalateRequest request) {
        Report report = findReport(reportId);
        report.escalate(request.reason());
        log.info("Report escalated: id={}, reason={}", reportId, request.reason());
        return toDetailResponse(reportRepository.save(report));
    }

    // ========== Admin APIs ==========

    @Override
    public Page<ReportDetailResponse> getEscalatedReports(Pageable pageable) {
        return reportRepository.findByStatusOrderByEscalatedAtDesc(ReportStatus.ESCALATED, pageable)
                .map(this::toDetailResponse);
    }

    @Override
    public ReportStatsResponse getReportStats() {
        List<ReportStatus> terminalStatuses = List.of(
                ReportStatus.RESOLVED, ReportStatus.DISMISSED, ReportStatus.CLOSED);

        Map<String, Long> byCategory = reportRepository.countByCategory().stream()
                .collect(Collectors.toMap(
                        row -> row[0].toString(),
                        row -> (Long) row[1],
                        (a, b) -> a,
                        LinkedHashMap::new));

        Map<String, Long> byTargetType = reportRepository.countByTargetType().stream()
                .collect(Collectors.toMap(
                        row -> row[0].toString(),
                        row -> (Long) row[1],
                        (a, b) -> a,
                        LinkedHashMap::new));

        return new ReportStatsResponse(
                reportRepository.count(),
                reportRepository.countByStatus(ReportStatus.PENDING),
                reportRepository.countByStatus(ReportStatus.UNDER_REVIEW),
                reportRepository.countByStatus(ReportStatus.ESCALATED),
                reportRepository.countByStatus(ReportStatus.RESOLVED),
                reportRepository.countByStatus(ReportStatus.DISMISSED),
                reportRepository.countByStatus(ReportStatus.ON_HOLD),
                reportRepository.countByIsUrgentTrueAndStatusNotIn(terminalStatuses),
                reportRepository.countSlaBreached(LocalDateTime.now()),
                byCategory,
                byTargetType,
                reportRepository.averageResolutionTimeHours()
        );
    }

    @Override
    @Transactional
    public ReportDetailResponse assignReport(UUID reportId, ReportAssignRequest request) {
        Report report = findReport(reportId);
        User moderator = findUser(request.moderatorId());

        report.setAssignedToAdmin(moderator);
        report.setAssignedAt(LocalDateTime.now());
        if (report.getStatus() == ReportStatus.PENDING) {
            report.transitionStatus(ReportStatus.UNDER_REVIEW);
        }

        log.info("Report assigned: id={}, moderator={}", reportId, request.moderatorId());
        return toDetailResponse(reportRepository.save(report));
    }

    @Override
    @Transactional
    public ReportDetailResponse adminResolveReport(UUID reportId, ReportResolveRequest request) {
        Report report = findReport(reportId);

        if (report.isResolved()) {
            throw new AppException(ErrorCode.REPORT_ALREADY_RESOLVED);
        }

        report.resolve(request.actionTaken(), request.moderatorNotes(), request.isUpheld());
        log.info("Admin resolved report: id={}, action={}", reportId, request.actionTaken());
        return toDetailResponse(reportRepository.save(report));
    }

    @Override
    @Transactional
    public ReportDetailResponse overrideReport(UUID reportId, ReportResolveRequest request) {
        Report report = findReport(reportId);

        // Admin can override even resolved reports — reset to RESOLVED with new decision
        report.setStatus(ReportStatus.RESOLVED);
        report.setResolvedAt(LocalDateTime.now());
        report.setActionTaken(request.actionTaken());
        report.setModeratorNotes(
                (report.getModeratorNotes() != null ? report.getModeratorNotes() + "\n---\n[ADMIN OVERRIDE]\n" : "[ADMIN OVERRIDE]\n")
                        + request.moderatorNotes());
        report.setIsUpheld(request.isUpheld());

        log.info("Admin override report: id={}, action={}", reportId, request.actionTaken());
        return toDetailResponse(reportRepository.save(report));
    }

    @Override
    @Transactional
    public ReportDetailResponse sendBackReport(UUID reportId) {
        Report report = findReport(reportId);
        report.sendBack();
        log.info("Report sent back to moderator: id={}", reportId);
        return toDetailResponse(reportRepository.save(report));
    }

    // ========== Private helpers ==========

    private void applyAutoTriage(Report report, ReportTargetType targetType, UUID targetId) {
        ReportCategory category = report.getReportCategory();

        // Set default priority from category
        report.setPriorityLevel(category.getDefaultPriority());

        // Auto-flag urgent
        if (category.isAutoUrgent()) {
            report.setIsUrgent(true);
        }

        // Check accumulation: if target has >= threshold active reports, boost priority
        long activeCount = reportRepository.countActiveReportsForTarget(targetType, targetId);
        if (activeCount >= ACCUMULATION_THRESHOLD && report.getPriorityLevel() > 1) {
            report.setPriorityLevel(report.getPriorityLevel() - 1);
            log.info("Auto-escalated priority for target {}/{}: activeCount={}", targetType, targetId, activeCount);
        }
    }

    private Report findReport(UUID reportId) {
        return reportRepository.findById(reportId)
                .orElseThrow(() -> new AppException(ErrorCode.REPORT_NOT_FOUND));
    }

    private User findUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
    }

    // ========== Mapper methods ==========

    /**
     * User-facing response: strips internal details, hides moderator notes,
     * hides assignment info. Reporter stays anonymous from reported user.
     */
    @SuppressWarnings("unchecked")
    private ReportResponse toUserResponse(Report report) {
        List<String> evidenceUrlList = null;
        if (report.getEvidenceUrls() != null && report.getEvidenceUrls().containsKey("urls")) {
            evidenceUrlList = (List<String>) report.getEvidenceUrls().get("urls");
        }

        return new ReportResponse(
                report.getId(),
                report.getTargetType(),
                report.getTargetId(),
                report.getReportCategory(),
                report.getReason(),
                report.getStatus(),
                report.getIsUpheld(),
                evidenceUrlList,
                report.getReportContext(),
                report.getInfoRequestMessage(),
                report.getCreatedAt(),
                report.getUpdatedAt(),
                report.getResolvedAt()
        );
    }

    /**
     * Moderator/Admin-facing response: includes all internal details.
     */
    @SuppressWarnings("unchecked")
    private ReportDetailResponse toDetailResponse(Report report) {
        List<String> evidenceUrlList = null;
        if (report.getEvidenceUrls() != null && report.getEvidenceUrls().containsKey("urls")) {
            evidenceUrlList = (List<String>) report.getEvidenceUrls().get("urls");
        }

        return new ReportDetailResponse(
                report.getId(),
                report.getReporter().getId(),
                report.getReporter().getFullName(),
                report.getTargetType(),
                report.getTargetId(),
                report.getReportedUser() != null ? report.getReportedUser().getId() : null,
                report.getReportedUser() != null ? report.getReportedUser().getFullName() : null,
                report.getReportCategory(),
                report.getReason(),
                report.getStatus(),
                report.getPriorityLevel(),
                report.getAssignedToAdmin() != null ? report.getAssignedToAdmin().getId() : null,
                report.getAssignedToAdmin() != null ? report.getAssignedToAdmin().getFullName() : null,
                report.getAssignedAt(),
                report.getReviewedAt(),
                report.getResolvedAt(),
                report.getActionTaken(),
                report.getModeratorNotes(),
                report.getIsUpheld(),
                report.getIsDuplicate(),
                report.getOriginalReportId(),
                report.getSimilarReportCount(),
                report.getIsUrgent(),
                report.getContentHidden(),
                report.getContentHiddenAt(),
                evidenceUrlList,
                report.getReportContext(),
                report.getEscalationLevel(),
                report.getEscalatedAt(),
                report.getEscalationReason(),
                report.getSlaDeadline(),
                report.getSlaMet(),
                report.isSlaBreached(),
                report.getResolutionTimeHours(),
                report.getInfoRequestMessage(),
                report.getInfoRequestedAt(),
                report.getAdditionalInfo(),
                report.getAdditionalInfoAt(),
                report.getCreatedAt(),
                report.getUpdatedAt()
        );
    }
}
