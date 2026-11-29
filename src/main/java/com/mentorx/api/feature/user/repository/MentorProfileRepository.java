package com.mentorx.api.feature.user.repository;

import com.mentorx.api.common.enums.MentorStatus;
import com.mentorx.api.common.enums.UserStatus;
import com.mentorx.api.common.enums.VerificationStatus;
import com.mentorx.api.feature.user.entity.MentorProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MentorProfileRepository extends JpaRepository<MentorProfile, UUID> {

    @EntityGraph(attributePaths = {"user"})
    Optional<MentorProfile> findByUserId(UUID userId);

    @Query("SELECT mp FROM MentorProfile mp WHERE mp.user.mentorStatus = :status")
    Page<MentorProfile> findByMentorStatus(@Param("status") MentorStatus status, Pageable pageable);

    @Query("SELECT mp FROM MentorProfile mp WHERE mp.user.mentorStatus != 'NOT_APPLIED' AND mp.user.mentorStatus != 'NONE'")
    Page<MentorProfile> findSubmittedApplications(Pageable pageable);

    @Query("SELECT mp FROM MentorProfile mp " +
           "WHERE mp.user.mentorStatus = 'APPROVED' " +
           "AND (:minRating IS NULL OR mp.averageRating >= :minRating) " +
           "AND (:maxHourlyRate IS NULL OR mp.hourlyRateMxc <= :maxHourlyRate) " +
           "AND (:availability IS NULL OR LOWER(mp.availability) = LOWER(:availability))")
    Page<MentorProfile> findApprovedWithFilters(@Param("minRating") BigDecimal minRating,
                                                @Param("maxHourlyRate") BigDecimal maxHourlyRate,
                                                @Param("availability") String availability,
                                                Pageable pageable);

    @Query(
            value = "SELECT mp.* FROM mentor_profiles mp " +
                    "JOIN users u ON u.id = mp.user_id " +
                    "WHERE u.mentor_status = 'APPROVED' " +
                    "AND (:minRating IS NULL OR mp.average_rating >= :minRating) " +
                    "AND (:maxHourlyRate IS NULL OR mp.hourly_rate_mxc <= :maxHourlyRate) " +
                    "AND (:availability IS NULL OR LOWER(mp.availability) = LOWER(:availability)) " +
                    "AND (:primaryDomain IS NULL OR LOWER(mp.primary_domain) LIKE LOWER(CONCAT('%', :primaryDomain, '%'))) " +
                    "AND (:skillKeyword IS NULL OR LOWER(CAST(mp.skills AS text)) LIKE LOWER(CONCAT('%', :skillKeyword, '%')))",
            countQuery = "SELECT COUNT(*) FROM mentor_profiles mp " +
                    "JOIN users u ON u.id = mp.user_id " +
                    "WHERE u.mentor_status = 'APPROVED' " +
                    "AND (:minRating IS NULL OR mp.average_rating >= :minRating) " +
                    "AND (:maxHourlyRate IS NULL OR mp.hourly_rate_mxc <= :maxHourlyRate) " +
                    "AND (:availability IS NULL OR LOWER(mp.availability) = LOWER(:availability)) " +
                    "AND (:primaryDomain IS NULL OR LOWER(mp.primary_domain) LIKE LOWER(CONCAT('%', :primaryDomain, '%'))) " +
                    "AND (:skillKeyword IS NULL OR LOWER(CAST(mp.skills AS text)) LIKE LOWER(CONCAT('%', :skillKeyword, '%')))",
            nativeQuery = true
    )
    Page<MentorProfile> findApprovedWithAdvancedFilters(@Param("minRating") BigDecimal minRating,
                                                        @Param("maxHourlyRate") BigDecimal maxHourlyRate,
                                                        @Param("availability") String availability,
                                                        @Param("primaryDomain") String primaryDomain,
                                                        @Param("skillKeyword") String skillKeyword,
                                                        Pageable pageable);

    @EntityGraph(attributePaths = "user")
    @Query("SELECT mp FROM MentorProfile mp WHERE mp.user.mentorStatus = 'APPROVED' AND mp.isFeatured = true")
    List<MentorProfile> findFeatured();

    @EntityGraph(attributePaths = "user")
    @Query("SELECT mp FROM MentorProfile mp WHERE mp.user.mentorStatus = 'APPROVED'")
    Page<MentorProfile> findApproved(Pageable pageable);

    @EntityGraph(attributePaths = "user")
    @Query("SELECT mp FROM MentorProfile mp " +
           "WHERE mp.user.mentorStatus = :mentorStatus " +
           "AND mp.user.status = :userStatus " +
           "AND mp.user.deletedAt IS NULL " +
           "AND mp.user.profileIsPublic = true " +
           "AND mp.user.id <> :excludedUserId")
    Page<MentorProfile> findRecommendationCandidates(
            @Param("mentorStatus") MentorStatus mentorStatus,
            @Param("userStatus") UserStatus userStatus,
            @Param("excludedUserId") UUID excludedUserId,
            Pageable pageable);

    @EntityGraph(attributePaths = "user")
    @Query("SELECT mp FROM MentorProfile mp WHERE mp.user.mentorStatus = 'APPROVED' " +
           "AND (LOWER(mp.headline) LIKE LOWER(CONCAT('%', :query, '%')) " +
           "OR LOWER(mp.user.fullName) LIKE LOWER(CONCAT('%', :query, '%')) " +
           "OR LOWER(COALESCE(mp.user.bio, '')) LIKE LOWER(CONCAT('%', :query, '%')))")
    List<MentorProfile> search(@Param("query") String query, Pageable pageable);

    @Query("SELECT COUNT(mp) FROM MentorProfile mp WHERE mp.user.mentorStatus = :status")
    long countByMentorStatus(@Param("status") MentorStatus status);

    @Query("SELECT mp FROM MentorProfile mp WHERE mp.payoutStatus IN :statuses")
    Page<MentorProfile> findByPayoutStatuses(@Param("statuses") List<VerificationStatus> statuses, Pageable pageable);
}
