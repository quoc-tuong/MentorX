package com.mentorx.api.feature.moderation.dto.request;

import com.mentorx.api.feature.moderation.enums.ReportActionTaken;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request DTO for moderator/admin resolving a report.
 */
public record ReportResolveRequest(
        @NotNull(message = "Action taken is required") ReportActionTaken actionTaken,
        @Size(max = 2000) String moderatorNotes,
        @NotNull(message = "isUpheld must be specified") Boolean isUpheld
) {}
