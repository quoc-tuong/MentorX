package com.mentorx.api.feature.job.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProposalWithdrawRequest(
        @NotBlank @Size(min = 10, max = 500) String reason
) {}
