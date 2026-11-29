package com.mentorx.api.feature.moderation.dto.request;

import jakarta.validation.constraints.Size;

/**
 * Request DTO for moderator/admin adding internal notes to a report.
 */
public record ReportNotesRequest(
        @Size(max = 2000, message = "Notes must not exceed 2000 characters")
        String notes
) {}
