package com.mentorx.api.feature.moderation.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * Request DTO for admin assigning a report to a moderator.
 */
public record ReportAssignRequest(
        @NotNull(message = "Moderator ID is required") UUID moderatorId
) {}
