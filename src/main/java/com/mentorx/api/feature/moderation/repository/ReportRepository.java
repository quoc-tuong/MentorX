package com.mentorx.api.feature.moderation.repository;

import com.mentorx.api.feature.moderation.entity.Report;
import com.mentorx.api.feature.moderation.enums.ReportCategory;
import com.mentorx.api.feature.moderation.enums.ReportStatus;
import com.mentorx.api.feature.moderation.enums.ReportTargetType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface ReportRepository extends JpaRepository<Report, UUID> {

    // === User queries ===

    /** Find reports submitted by a specific reporter */
    Page<Report> findByReporterIdOrderByCreatedAtDesc(UUID reporterId, Pageable pageable);

    // === Moderator queue queries ===

    /** Find reports by status (for queue dashboard) */
    Page<Report> findByStatus(ReportStatus status, Pageable pageable);

    /** Moderator queue: priority-first, SLA-aware ordering */
    @Query("SELECT r FROM Report r WHERE r.status IN :statuses " +
           "ORDER BY r.priorityLevel ASC, r.createdAt ASC")
    Page<Report> findByStatusInOrderByPriority(
            @Param("statuses") List<ReportStatus> statuses, Pageable pageable);

    /** Find reports assigned to a specific moderator */
    Page<Report> findByAssignedToAdminIdAndStatusIn(
            UUID moderatorId, List<ReportStatus> statuses, Pageable pageable);

    /** Unassigned pending reports (for MOD claim) */
    @Query("SELECT r FROM Report r WHERE r.status = 'PENDING' AND r.assignedToAdmin IS NULL " +
           "ORDER BY r.priorityLevel ASC, r.createdAt ASC")
    Page<Report> findUnassignedPendingReports(Pageable pageable);

    /** Find urgent reports that are not yet resolved */
    @Query("SELECT r FROM Report r WHERE r.isUrgent = true AND r.status NOT IN ('RESOLVED', 'DISMISSED', 'CLOSED') " +
           "ORDER BY r.priorityLevel ASC, r.createdAt ASC")
    Page<Report> findUrgentUnresolvedReports(Pageable pageable);

    // === Duplicate detection ===

    /** Check for duplicate: same reporter, same target, within time window */
    @Query("SELECT r FROM Report r WHERE r.reporter.id = :reporterId " +
           "AND r.targetType = :targetType AND r.targetId = :targetId " +
           "AND r.createdAt > :since AND r.status NOT IN ('DISMISSED', 'CLOSED')")
    List<Report> findDuplicates(
            @Param("reporterId") UUID reporterId,
            @Param("targetType") ReportTargetType targetType,
            @Param("targetId") UUID targetId,
            @Param("since") LocalDateTime since);

    /** Count reports for a target that are not yet resolved (for auto-priority escalation) */
    @Query("SELECT COUNT(r) FROM Report r WHERE r.targetType = :targetType AND r.targetId = :targetId " +
           "AND r.status NOT IN ('DISMISSED', 'CLOSED')")
    long countActiveReportsForTarget(
            @Param("targetType") ReportTargetType targetType,
            @Param("targetId") UUID targetId);

    // === Admin queries ===

    /** Find escalated reports */
    Page<Report> findByStatusOrderByEscalatedAtDesc(ReportStatus status, Pageable pageable);

    /** Find reports by category */
    Page<Report> findByReportCategory(ReportCategory category, Pageable pageable);

    /** Find SLA-breached reports */
    @Query("SELECT r FROM Report r WHERE r.slaDeadline < :now " +
           "AND r.status NOT IN ('RESOLVED', 'DISMISSED', 'CLOSED') " +
           "ORDER BY r.slaDeadline ASC")
    Page<Report> findSlaBreachedReports(@Param("now") LocalDateTime now, Pageable pageable);

    // === Stats queries ===

    long countByStatus(ReportStatus status);

    long countByIsUrgentTrueAndStatusNotIn(List<ReportStatus> excludeStatuses);

    @Query("SELECT COUNT(r) FROM Report r WHERE r.slaDeadline < :now " +
           "AND r.status NOT IN ('RESOLVED', 'DISMISSED', 'CLOSED')")
    long countSlaBreached(@Param("now") LocalDateTime now);

    @Query("SELECT r.reportCategory, COUNT(r) FROM Report r GROUP BY r.reportCategory")
    List<Object[]> countByCategory();

    @Query("SELECT r.targetType, COUNT(r) FROM Report r GROUP BY r.targetType")
    List<Object[]> countByTargetType();

    @Query("SELECT AVG(r.resolutionTimeHours) FROM Report r WHERE r.resolutionTimeHours IS NOT NULL")
    Double averageResolutionTimeHours();

    // === Moderator dashboard: filtered query ===

    @Query("SELECT r FROM Report r WHERE " +
           "(:status IS NULL OR r.status = :status) " +
           "AND (:category IS NULL OR r.reportCategory = :category) " +
           "AND (:targetType IS NULL OR r.targetType = :targetType) " +
           "AND (:isUrgent IS NULL OR r.isUrgent = :isUrgent) " +
           "AND (:assignedToId IS NULL OR r.assignedToAdmin.id = :assignedToId) " +
           "ORDER BY r.priorityLevel ASC, r.createdAt ASC")
    Page<Report> findWithFilters(
            @Param("status") ReportStatus status,
            @Param("category") ReportCategory category,
            @Param("targetType") ReportTargetType targetType,
            @Param("isUrgent") Boolean isUrgent,
            @Param("assignedToId") UUID assignedToId,
            Pageable pageable);
}
