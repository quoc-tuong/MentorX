package com.mentorx.api.feature.system.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConsentLogRequest {

    @NotBlank(message = "Document type is required")
    private String docType;

    @NotBlank(message = "Version is required")
    private String version;
}
