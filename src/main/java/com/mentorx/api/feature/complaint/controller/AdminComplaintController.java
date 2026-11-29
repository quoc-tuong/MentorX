package com.mentorx.api.feature.complaint.controller;

import com.mentorx.api.common.response.ApiResponse;
import com.mentorx.api.feature.complaint.dto.response.ComplaintResponse;
import com.mentorx.api.feature.complaint.enums.ComplaintStatus;
import com.mentorx.api.feature.complaint.service.ComplaintService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/complaints")
@RequiredArgsConstructor
public class AdminComplaintController {

    private final ComplaintService complaintService;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Page<ComplaintResponse>>> getAdminQueue(
            @RequestParam(required = false) ComplaintStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.success(complaintService.getAdminQueue(status, PageRequest.of(page, size, Sort.by("createdAt").descending()))));
    }
    @PostMapping("/{id}/assign")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<ComplaintResponse>> assignComplaint(
            @org.springframework.web.bind.annotation.PathVariable java.util.UUID id,
            @RequestParam java.util.UUID mediatorId) {
        return ResponseEntity.ok(ApiResponse.success(complaintService.assignMediator(id, mediatorId)));
    }

    @PostMapping("/{id}/resolve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<ComplaintResponse>> resolveComplaint(
            @org.springframework.web.bind.annotation.PathVariable java.util.UUID id,
            @jakarta.validation.Valid @org.springframework.web.bind.annotation.RequestBody com.mentorx.api.feature.complaint.dto.request.ComplaintResolveRequest request) {
        return ResponseEntity.ok(ApiResponse.success(complaintService.adminResolveComplaint(id, request)));
    }
}
