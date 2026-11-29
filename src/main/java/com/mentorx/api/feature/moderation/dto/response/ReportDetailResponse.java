package com.mentorx.api.feature.moderation.dto.response;

import com.mentorx.api.feature.moderation.enums.ReportActionTaken;
import com.mentorx.api.feature.moderation.enums.ReportCategory;
import com.mentorx.api.feature.moderation.enums.ReportStatus;
import com.mentorx.api.feature.moderation.enums.ReportTargetType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Full moderator/admin-facing response with all internal details.
 * Includes reporter info, assignment details, moderator notes,
 * SLA tracking, escalation history, and audit metadata.
 */
public record ReportDetailResponse(
        UUID id,
        // Reporter info (visible to moderator/admin only)
        UUID reporterId,
        String reporterName,
        // Target info
        ReportTargetType targetType,
        UUID targetId,
        UUID reportedUserId,
        String reportedUserName,
        // Report content
        ReportCategory reportCategory,
        String reason,
        ReportStatus status,
        Integer priorityLevel,
        // Assignment
        UUID assignedToModeratorId,
        String assignedToModeratorName,
        LocalDateTime assignedAt,
        LocalDateTime reviewedAt,
        // Resolution
        LocalDateTime resolvedAt,
        ReportActionTaken actionTaken,
        String moderatorNotes,
        Boolean isUpheld,
        // Duplicate tracking
        Boolean isDuplicate,
        UUID originalReportId,
        Integer similarReportCount,
        // Flags
        Boolean isUrgent,
        Boolean contentHidden,
        LocalDateTime contentHiddenAt,
        // Evidence
        List<String> evidenceUrls,
        String reportContext,
        // Escalation
        Integer escalationLevel,
        LocalDateTime escalatedAt,
        String escalationReason,
        // SLA
        LocalDateTime slaDeadline,
        Boolean slaMet,
        Boolean slaBreached,
        BigDecimal resolutionTimeHours,
        // Info request
        String infoRequestMessage,
        LocalDateTime infoRequestedAt,
        String additionalInfo,
        LocalDateTime additionalInfoAt,
        // Timestamps
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
