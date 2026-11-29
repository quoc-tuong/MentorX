package com.mentorx.api.feature.ai.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AiChatMessageRequest(
        @NotNull AiChatRole role,
        @NotBlank @Size(max = 1000) String content
) {
}
