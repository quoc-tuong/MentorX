package com.mentorx.api.feature.user.controller;

import com.mentorx.api.common.response.ApiResponse;
import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.common.util.SecurityUtils;
import com.mentorx.api.feature.user.dto.request.MentorProfileRequest;
import com.mentorx.api.feature.user.dto.response.MentorProfileResponse;
import com.mentorx.api.feature.user.dto.response.UserResponse;
import com.mentorx.api.feature.user.service.MentorProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/mentors")
@RequiredArgsConstructor
@Tag(name = "Mentor Profile Management", description = "APIs for mentor profile operations")
public class MentorProfileController {

    private static final Map<String, String> ENTITY_SORT_FIELDS = Map.of(
            "averageRating", "averageRating",
            "totalReviews", "totalReviews",
            "yearsOfExperience", "yearsOfExperience",
            "hourlyRateMxc", "hourlyRateMxc"
    );
    private static final Map<String, String> NATIVE_SORT_COLUMNS = Map.of(
            "averageRating", "average_rating",
            "totalReviews", "total_reviews",
            "yearsOfExperience", "years_of_experience",
            "hourlyRateMxc", "hourly_rate_mxc"
    );

    private final MentorProfileService mentorProfileService;
    private final MentorModeAccessService mentorModeAccessService;

    @PostMapping("/{userId}/profile")
    @Operation(summary = "Create mentor profile", description = "Create a mentor profile for a user")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<MentorProfileResponse>> createMentorProfile(
            @Parameter(description = "User ID") @PathVariable UUID userId,
            @Valid @RequestBody MentorProfileRequest request) {
        MentorProfileResponse profile = mentorProfileService.createMentorProfile(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Mentor profile created successfully", profile));
    }

    @PostMapping("/apply")
    @Operation(summary = "Apply to become a mentor", description = "Create or submit the current user's mentor application")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<MentorProfileResponse>> applyForMentor(
            @Valid @RequestBody MentorProfileRequest request) {
        UUID currentUserId = mentorModeAccessService.getCurrentUserId();
        MentorProfileResponse profile = mentorProfileService.createMentorProfile(currentUserId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Mentor application submitted successfully", profile));
    }

    @GetMapping("/{userId}/profile")
    @Operation(summary = "Get mentor profile", description = "Get mentor profile by user ID")
    public ResponseEntity<ApiResponse<Object>> getMentorProfile(
            @Parameter(description = "User ID") @PathVariable UUID userId) {
        UUID currentUserId = SecurityUtils.getCurrentUserIdOrNull();
        boolean isOwnerOrAdmin = currentUserId != null && (currentUserId.equals(userId) || mentorModeAccessService.isCurrentUserAdminOrModerator());
        
        Object response;
        if (isOwnerOrAdmin) {
            response = mentorProfileService.getMentorProfileByUserId(userId);
        } else {
            MentorProfileResponse profile = mentorProfileService.getPublicMentorProfileByUserId(userId);
            response = toPublicProfile(profile);
        }
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PutMapping("/{userId}/profile")
    @Operation(summary = "Update mentor profile", description = "Update mentor profile information")
    @PreAuthorize("hasRole('ADMIN') or isAuthenticated()")
    public ResponseEntity<ApiResponse<MentorProfileResponse>> updateMentorProfile(
            @Parameter(description = "User ID") @PathVariable UUID userId,
            @Valid @RequestBody MentorProfileRequest request) {
        MentorProfileResponse profile = mentorProfileService.updateMentorProfile(userId, request);
        return ResponseEntity.ok(ApiResponse.success("Mentor profile updated successfully", profile));
    }

    @DeleteMapping("/{userId}/profile")
    @Operation(summary = "Delete mentor profile", description = "Delete mentor profile")
    @PreAuthorize("hasRole('ADMIN') or isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> deleteMentorProfile(
            @Parameter(description = "User ID") @PathVariable UUID userId) {
        mentorProfileService.deleteMentorProfile(userId);
        return ResponseEntity.ok(ApiResponse.success("Mentor profile deleted successfully", null));
    }

    @GetMapping
    @Operation(summary = "Get all approved mentors", description = "Get paginated list of approved mentors")
    public ResponseEntity<ApiResponse<Page<Map<String, Object>>>> getAllApprovedMentors(
            @Parameter(description = "Page number") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size") @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "Sort by") @RequestParam(defaultValue = "averageRating") String sortBy,
            @Parameter(description = "Sort direction") @RequestParam(defaultValue = "desc") String sortDir) {
        
        Sort sort = mentorSort(sortBy, sortDir, ENTITY_SORT_FIELDS);
        Pageable pageable = PageRequest.of(page, size, sort);
        
        Page<MentorProfileResponse> mentors = mentorProfileService.getAllApprovedMentors(pageable);
        return ResponseEntity.ok(ApiResponse.success(mentors.map(this::toPublicProfile)));
    }

    @GetMapping("/pending")
    @Operation(summary = "Get pending mentor applications", description = "Get paginated list of pending mentor applications")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MODERATOR')")
    public ResponseEntity<ApiResponse<Page<MentorProfileResponse>>> getPendingApplications(
            @Parameter(description = "Page number") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size") @RequestParam(defaultValue = "20") int size) {
        
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").ascending());
        Page<MentorProfileResponse> applications = mentorProfileService.getSubmittedMentorApplications(pageable);
        return ResponseEntity.ok(ApiResponse.success(applications));
    }

    @GetMapping("/application/status")
    @Operation(summary = "Get current mentor application status", description = "Get the authenticated user's mentor application state")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UserResponse>> getCurrentApplicationStatus() {
        UUID currentUserId = mentorModeAccessService.getCurrentUserId();
        return ResponseEntity.ok(ApiResponse.success(mentorProfileService.getCurrentApplicationStatus(currentUserId)));
    }

    @GetMapping("/search")
    @Operation(summary = "Search mentors", description = "Search mentors with filters")
    public ResponseEntity<ApiResponse<Page<Map<String, Object>>>> searchMentors(
            @Parameter(description = "Minimum rating") @RequestParam(required = false) BigDecimal minRating,
            @Parameter(description = "Maximum hourly rate") @RequestParam(required = false) BigDecimal maxHourlyRate,
            @Parameter(description = "Availability") @RequestParam(required = false) String availability,
            @Parameter(description = "Primary domain keyword") @RequestParam(required = false) String primaryDomain,
            @Parameter(description = "Skill keyword") @RequestParam(required = false) String skill,
            @Parameter(description = "Page number") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size") @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "Sort by") @RequestParam(defaultValue = "averageRating") String sortBy,
            @Parameter(description = "Sort direction") @RequestParam(defaultValue = "desc") String sortDir) {
        
        Sort sort = mentorSort(sortBy, sortDir, NATIVE_SORT_COLUMNS);
        Pageable pageable = PageRequest.of(page, size, sort);
        
        Page<MentorProfileResponse> mentors = mentorProfileService.getMentorsWithFilters(
                minRating, maxHourlyRate, availability, primaryDomain, skill, pageable);
        return ResponseEntity.ok(ApiResponse.success(mentors.map(this::toPublicProfile)));
    }

    @GetMapping("/search/text")
    @Operation(summary = "Full-text search mentors", description = "Full-text search for mentors")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> searchMentorsFullText(
            @Parameter(description = "Search query") @RequestParam String query) {
        List<MentorProfileResponse> mentors = mentorProfileService.searchMentors(query);
        return ResponseEntity.ok(ApiResponse.success(mentors.stream().map(this::toPublicProfile).toList()));
    }

    private Sort mentorSort(String requestedField, String requestedDirection, Map<String, String> allowedFields) {
        String field = allowedFields.getOrDefault(requestedField, allowedFields.get("averageRating"));
        Sort.Direction direction = "asc".equalsIgnoreCase(requestedDirection)
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;
        return Sort.by(direction, field);
    }

    @GetMapping("/featured")
    @Operation(summary = "Get featured mentors", description = "Get list of featured mentors")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getFeaturedMentors() {
        List<MentorProfileResponse> mentors = mentorProfileService.getFeaturedMentors();
        return ResponseEntity.ok(ApiResponse.success(mentors.stream().map(this::toPublicProfile).toList()));
    }

    @GetMapping("/top-rated")
    @Operation(summary = "Get top-rated mentors", description = "Get paginated list of top-rated mentors")
    public ResponseEntity<ApiResponse<Page<Map<String, Object>>>> getTopRatedMentors(
            @Parameter(description = "Page number") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size") @RequestParam(defaultValue = "10") int size) {
        
        Pageable pageable = PageRequest.of(page, size);
        Page<MentorProfileResponse> mentors = mentorProfileService.getTopRatedMentors(pageable);
        return ResponseEntity.ok(ApiResponse.success(mentors.map(this::toPublicProfile)));
    }

    @GetMapping("/saved")
    @Operation(summary = "Get saved mentors", description = "Get mentors saved by a user")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<MentorProfileResponse>>> getSavedMentors(
            @Parameter(description = "User ID") @RequestParam UUID userId) {
        List<MentorProfileResponse> mentors = mentorProfileService.getSavedMentors(userId);
        return ResponseEntity.ok(ApiResponse.success(mentors));
    }

    @GetMapping("/{mentorUserId}/save-status")
    @Operation(summary = "Check saved mentor status", description = "Check whether a user has saved a mentor")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Boolean>> isMentorSaved(
            @Parameter(description = "Mentor user ID") @PathVariable UUID mentorUserId,
            @Parameter(description = "User ID") @RequestParam UUID userId) {
        boolean saved = mentorProfileService.isMentorSaved(userId, mentorUserId);
        return ResponseEntity.ok(ApiResponse.success(saved));
    }

    @PostMapping("/{mentorUserId}/save")
    @Operation(summary = "Save mentor", description = "Save a mentor for the current user")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Boolean>> saveMentor(
            @Parameter(description = "Mentor user ID") @PathVariable UUID mentorUserId,
            @Parameter(description = "User ID") @RequestParam UUID userId) {
        boolean saved = mentorProfileService.saveMentor(userId, mentorUserId);
        return ResponseEntity.ok(ApiResponse.success("Mentor saved", saved));
    }

    @DeleteMapping("/{mentorUserId}/save")
    @Operation(summary = "Unsave mentor", description = "Remove a mentor from saved mentors")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Boolean>> unsaveMentor(
            @Parameter(description = "Mentor user ID") @PathVariable UUID mentorUserId,
            @Parameter(description = "User ID") @RequestParam UUID userId) {
        boolean saved = mentorProfileService.unsaveMentor(userId, mentorUserId);
        return ResponseEntity.ok(ApiResponse.success("Mentor removed from saved list", saved));
    }

    @PostMapping("/{userId}/approve")
    @Operation(summary = "Approve mentor application", description = "Approve a pending mentor application")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MODERATOR')")
    public ResponseEntity<ApiResponse<MentorProfileResponse>> approveMentorApplication(
            @Parameter(description = "User ID") @PathVariable UUID userId,
            @Parameter(description = "Approver ID") @RequestParam(required = false) UUID approvedBy) {
        UUID approverId = mentorModeAccessService.getCurrentUserId();
        MentorProfileResponse profile = mentorProfileService.approveMentorApplication(userId, approverId);
        return ResponseEntity.ok(ApiResponse.success("Mentor application approved", profile));
    }

    @PostMapping("/{userId}/reject")
    @Operation(summary = "Reject mentor application", description = "Reject a pending mentor application")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MODERATOR')")
    public ResponseEntity<ApiResponse<MentorProfileResponse>> rejectMentorApplication(
            @Parameter(description = "User ID") @PathVariable UUID userId,
            @Parameter(description = "Rejection reason") @RequestParam String reason,
            @Parameter(description = "Rejector ID") @RequestParam(required = false) UUID rejectedBy) {
        UUID rejectorId = mentorModeAccessService.getCurrentUserId();
        MentorProfileResponse profile = mentorProfileService.rejectMentorApplication(userId, reason, rejectorId);
        return ResponseEntity.ok(ApiResponse.success("Mentor application rejected", profile));
    }

    @PostMapping("/{userId}/request-revision")
    @Operation(summary = "Request mentor application revision", description = "Ask a user to supplement or correct mentor application information")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MODERATOR')")
    public ResponseEntity<ApiResponse<MentorProfileResponse>> requestMentorApplicationRevision(
            @Parameter(description = "User ID") @PathVariable UUID userId,
            @Parameter(description = "Revision reason") @RequestParam String reason,
            @Parameter(description = "Reviewer ID") @RequestParam(required = false) UUID requestedBy) {
        UUID reviewerId = mentorModeAccessService.getCurrentUserId();
        MentorProfileResponse profile = mentorProfileService.requestMentorApplicationRevision(userId, reason, reviewerId);
        return ResponseEntity.ok(ApiResponse.success("Mentor application revision requested", profile));
    }

    @PostMapping("/{userId}/suspend")
    @Operation(summary = "Suspend mentor access", description = "Suspend an approved mentor from Mentor Mode")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MODERATOR')")
    public ResponseEntity<ApiResponse<MentorProfileResponse>> suspendMentor(
            @Parameter(description = "User ID") @PathVariable UUID userId,
            @Parameter(description = "Suspension reason") @RequestParam String reason,
            @Parameter(description = "Moderator ID") @RequestParam(required = false) UUID suspendedBy) {
        UUID moderatorId = mentorModeAccessService.getCurrentUserId();
        MentorProfileResponse profile = mentorProfileService.suspendMentor(userId, reason, moderatorId);
        return ResponseEntity.ok(ApiResponse.success("Mentor suspended", profile));
    }

    @PostMapping("/{userId}/reinstate")
    @Operation(summary = "Reinstate mentor access", description = "Reinstate a suspended mentor")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MODERATOR')")
    public ResponseEntity<ApiResponse<MentorProfileResponse>> reinstateMentor(
            @Parameter(description = "User ID") @PathVariable UUID userId,
            @Parameter(description = "Reinstatement note") @RequestParam(required = false, defaultValue = "Kháng nghị thành công") String note,
            @Parameter(description = "Moderator ID") @RequestParam(required = false) UUID reinstatedBy) {
        UUID moderatorId = mentorModeAccessService.getCurrentUserId();
        MentorProfileResponse profile = mentorProfileService.reinstateMentor(userId, note, moderatorId);
        return ResponseEntity.ok(ApiResponse.success("Mentor reinstated", profile));
    }

    @PatchMapping("/{userId}/featured")
    @Operation(summary = "Set featured status", description = "Set mentor featured status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> setFeaturedStatus(
            @Parameter(description = "User ID") @PathVariable UUID userId,
            @Parameter(description = "Featured status") @RequestParam boolean featured) {
        mentorProfileService.setFeaturedStatus(userId, featured);
        return ResponseEntity.ok(ApiResponse.success("Featured status updated", null));
    }

    @GetMapping("/statistics/approved")
    @Operation(summary = "Get approved mentors count", description = "Get number of approved mentors")
    public ResponseEntity<ApiResponse<Long>> getApprovedMentorsCount() {
        long count = mentorProfileService.getApprovedMentorsCount();
        return ResponseEntity.ok(ApiResponse.success(count));
    }

    @GetMapping("/statistics/pending")
    @Operation(summary = "Get pending applications count", description = "Get number of pending mentor applications")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MODERATOR')")
    public ResponseEntity<ApiResponse<Long>> getPendingApplicationsCount() {
        long count = mentorProfileService.getPendingApplicationsCount();
        return ResponseEntity.ok(ApiResponse.success(count));
    }

    private Map<String, Object> toPublicProfile(MentorProfileResponse profile) {
        Map<String, Object> result = new LinkedHashMap<>();
        put(result, "id", profile.id()); put(result, "userId", profile.userId());
        if (profile.user() != null) {
            Map<String, Object> user = new LinkedHashMap<>();
            put(user, "id", profile.user().id()); put(user, "userId", profile.user().id());
            put(user, "fullName", profile.user().fullName()); put(user, "displayName", profile.user().displayName());
            put(user, "avatarUrl", profile.user().avatarUrl()); put(user, "bio", profile.user().bio());
            put(user, "mentorStatus", profile.user().mentorStatus()); result.put("user", user);
        }
        put(result, "headline", profile.headline()); put(result, "hourlyRateMxc", profile.hourlyRateMxc());
        put(result, "yearsOfExperience", profile.yearsOfExperience()); put(result, "availability", profile.availability());
        put(result, "responseTimeHours", profile.responseTimeHours()); put(result, "totalJobsDone", profile.totalJobsDone());
        put(result, "successRate", profile.successRate()); put(result, "averageRating", profile.averageRating());
        put(result, "totalReviews", profile.totalReviews()); put(result, "isFeatured", profile.isFeatured());
        put(result, "portfolioUrl", profile.portfolioUrl()); put(result, "videoIntroUrl", profile.videoIntroUrl());
        put(result, "location", profile.location()); put(result, "languages", profile.languages());
        put(result, "currentTitle", profile.currentTitle()); put(result, "currentCompany", profile.currentCompany());
        put(result, "primaryDomain", profile.primaryDomain()); put(result, "skills", profile.skills());
        put(result, "professionalBio", profile.professionalBio()); put(result, "helpDescription", profile.helpDescription());
        put(result, "linkedinUrl", profile.linkedinUrl()); put(result, "githubUrl", profile.githubUrl());
        put(result, "proofLinks", profile.proofLinks()); put(result, "createdAt", profile.createdAt());
        return result;
    }

    private void put(Map<String, Object> target, String key, Object value) {
        if (value != null) target.put(key, value);
    }
}
