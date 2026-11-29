package com.mentorx.api.feature.system.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LegalDocumentResponse {
    private Integer id;
    private String docType;
    private String version;
    private String contentVi;
    private String contentEn;
    private Boolean isCurrent;
    private LocalDateTime publishedAt;
}
