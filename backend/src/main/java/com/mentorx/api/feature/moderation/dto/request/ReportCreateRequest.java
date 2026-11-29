package com.mentorx.api.feature.moderation.dto.request;

import com.mentorx.api.feature.moderation.enums.ReportCategory;
import com.mentorx.api.feature.moderation.enums.ReportTargetType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/**
 * Request DTO for user/mentor submitting a new report.
 * Reporter identity is taken from security context, NOT from request body.
 */
public record ReportCreateRequest(
        @NotNull(message = "Target type is required") ReportTargetType targetType,
        @NotNull(message = "Target ID is required") UUID targetId,
        UUID reportedUserId,
        @NotNull(message = "Report category is required") ReportCategory reportCategory,
        @NotBlank(message = "Reason is required") @Size(max = 2000) String reason,
        List<String> evidenceUrls,
        String reportContext
) {}
