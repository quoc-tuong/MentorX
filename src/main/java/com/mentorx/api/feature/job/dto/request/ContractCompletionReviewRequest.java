package com.mentorx.api.feature.job.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ContractCompletionReviewRequest(
        @NotBlank(message = "A review note is required.")
        @Size(max = 1000, message = "The review note must not exceed 1000 characters.")
        String note
) {}
