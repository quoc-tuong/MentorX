package com.mentorx.api.feature.job.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.Set;
import java.util.UUID;

public record LatestNegotiationsRequest(
        @NotEmpty
        @Size(max = 100)
        Set<UUID> proposalIds
) {
}
