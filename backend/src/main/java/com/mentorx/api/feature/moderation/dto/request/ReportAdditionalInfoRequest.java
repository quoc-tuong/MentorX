package com.mentorx.api.feature.moderation.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request DTO for reporter providing additional information when report is ON_HOLD.
 */
public record ReportAdditionalInfoRequest(
        @NotBlank(message = "Additional information is required")
        @Size(max = 2000, message = "Information must not exceed 2000 characters")
        String additionalInfo
) {}
