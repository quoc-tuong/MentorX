package com.mentorx.api.feature.system.controller;

import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.common.response.ApiResponse;
import com.mentorx.api.common.util.SecurityUtils;
import com.mentorx.api.feature.system.dto.request.ConsentLogRequest;
import com.mentorx.api.feature.system.dto.response.LegalDocumentResponse;
import com.mentorx.api.feature.system.entity.LegalDocument;
import com.mentorx.api.feature.system.entity.UserConsentLog;
import com.mentorx.api.feature.system.repository.LegalDocumentRepository;
import com.mentorx.api.feature.system.repository.UserConsentLogRepository;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.repository.UserRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/legal")
@RequiredArgsConstructor
@Tag(name = "Legal & Compliance", description = "APIs for legal documents and user consent logs under VN Law 91/2025/QH15")
public class LegalDocumentController {

    private final LegalDocumentRepository legalDocumentRepository;
    private final UserConsentLogRepository userConsentLogRepository;
    private final UserRepository userRepository;

    @GetMapping("/{docType}")
    @Operation(summary = "Get current legal document", description = "Fetch the currently active version of a legal document (TERMS, PRIVACY, REGULATIONS, etc.)")
    public ResponseEntity<ApiResponse<LegalDocumentResponse>> getDocument(@PathVariable String docType) {
        LegalDocument doc = legalDocumentRepository.findByDocTypeAndIsCurrentTrue(docType.toUpperCase())
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Legal document not found for type: " + docType));

        LegalDocumentResponse response = LegalDocumentResponse.builder()
                .id(doc.getId())
                .docType(doc.getDocType())
                .version(doc.getVersion())
                .contentVi(doc.getContentVi())
                .contentEn(doc.getContentEn())
                .isCurrent(doc.getIsCurrent())
                .publishedAt(doc.getPublishedAt())
                .build();

        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/consent")
    @Operation(summary = "Log user legal consent", description = "Records consent timestamp, IP address, and document version for audit trail")
    public ResponseEntity<ApiResponse<String>> recordConsent(
            @Valid @RequestBody ConsentLogRequest request,
            HttpServletRequest servletRequest) {

        UUID userId = SecurityUtils.getCurrentUserIdOrNull();
        if (userId != null) {
            User user = userRepository.findById(userId).orElse(null);
            if (user != null) {
                String clientIp = extractClientIp(servletRequest);
                UserConsentLog consentLog = UserConsentLog.builder()
                        .user(user)
                        .docType(request.getDocType().toUpperCase())
                        .version(request.getVersion())
                        .consentedAt(LocalDateTime.now())
                        .ipAddress(clientIp)
                        .build();
                userConsentLogRepository.save(consentLog);
            }
        }

        return ResponseEntity.ok(ApiResponse.success("Consent recorded successfully"));
    }

    private String extractClientIp(HttpServletRequest request) {
        String xfHeader = request.getHeader("X-Forwarded-For");
        if (xfHeader == null || xfHeader.isEmpty() || "unknown".equalsIgnoreCase(xfHeader)) {
            return request.getRemoteAddr();
        }
        return xfHeader.split(",")[0].trim();
    }
}
