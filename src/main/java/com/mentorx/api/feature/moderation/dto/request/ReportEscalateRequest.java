package com.mentorx.api.feature.moderation.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request DTO for moderator escalating a report to admin.
 */
public record ReportEscalateRequest(
        @NotBlank(message = "Escalation reason is required")
        @Size(max = 500, message = "Reason must not exceed 500 characters")
        String reason
) {}
