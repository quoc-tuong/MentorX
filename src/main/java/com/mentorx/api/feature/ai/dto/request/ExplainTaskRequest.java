package com.mentorx.api.feature.ai.dto.request;

import com.mentorx.api.feature.ai.enums.AiTaskType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record ExplainTaskRequest(
    @NotNull AiTaskType taskType,
    @NotNull UUID taskId,
    @NotBlank @Size(max = 1000) String question
) {}
