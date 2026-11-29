package com.mentorx.api.feature.moderation.dto.request;

import jakarta.validation.constraints.Size;

/**
 * Request DTO for moderator/admin dismissing a report.
 */
public record ReportDismissRequest(
        @Size(max = 2000, message = "Notes must not exceed 2000 characters")
        String moderatorNotes
) {}
