package com.mentorx.api.feature.moderation.dto.response;

import com.mentorx.api.feature.moderation.enums.ReportCategory;
import com.mentorx.api.feature.moderation.enums.ReportStatus;
import com.mentorx.api.feature.moderation.enums.ReportTargetType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * User-facing response for reports. Excludes internal moderator details.
 * Reporter can see their own report status but NOT moderator notes,
 * assignment details, or internal metadata.
 */
public record ReportResponse(
        UUID id,
        ReportTargetType targetType,
        UUID targetId,
        ReportCategory reportCategory,
        String reason,
        ReportStatus status,
        Boolean isUpheld,
        List<String> evidenceUrls,
        String reportContext,
        String infoRequestMessage,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime resolvedAt
) {}
