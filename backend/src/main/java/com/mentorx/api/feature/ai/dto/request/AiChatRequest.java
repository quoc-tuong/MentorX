package com.mentorx.api.feature.ai.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record AiChatRequest(
        @NotBlank @Size(max = 1000) String message,
        @Size(max = 10) List<@Valid AiChatMessageRequest> history
) {
}
