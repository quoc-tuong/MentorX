package com.mentorx.api.feature.review.repository;

import com.mentorx.api.feature.review.entity.Review;
import com.mentorx.api.feature.review.enums.ReviewTargetType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ReviewRepository extends JpaRepository<Review, UUID> {

    interface CourseRatingStats {
        UUID getCourseId();
        BigDecimal getAverageRating();
    }

    interface RatingSummary {
        BigDecimal getAverageRating();
        Long getTotalReviews();
        Long getFiveStarReviews();
        Long getFourStarReviews();
        Long getThreeStarReviews();
        Long getTwoStarReviews();
        Long getOneStarReviews();
    }

    @EntityGraph(attributePaths = "reviewer")
    Page<Review> findByTargetTypeAndTargetIdAndIsHiddenFalseAndIsPublicTrue(ReviewTargetType targetType, UUID targetId, Pageable pageable);

    @EntityGraph(attributePaths = "reviewer")
    @Query("""
            SELECT r
            FROM Review r
            WHERE r.targetType = :targetType
              AND r.targetId = :targetId
              AND r.isHidden = false
              AND r.isPublic = true
              AND (
                    :ratingBucket IS NULL
                    OR (:ratingBucket = 5 AND r.overallRating >= 4.5)
                    OR (:ratingBucket = 4 AND r.overallRating >= 3.5 AND r.overallRating < 4.5)
                    OR (:ratingBucket = 3 AND r.overallRating >= 2.5 AND r.overallRating < 3.5)
                    OR (:ratingBucket = 2 AND r.overallRating >= 1.5 AND r.overallRating < 2.5)
                    OR (:ratingBucket = 1 AND r.overallRating < 1.5)
              )
            """)
    Page<Review> findPublicByTargetAndRating(
            @Param("targetType") ReviewTargetType targetType,
            @Param("targetId") UUID targetId,
            @Param("ratingBucket") Integer ratingBucket,
            Pageable pageable
    );

    @Query("""
            SELECT AVG(r.overallRating) AS averageRating,
                   COUNT(r) AS totalReviews,
                   SUM(CASE WHEN r.overallRating >= 4.5 THEN 1 ELSE 0 END) AS fiveStarReviews,
                   SUM(CASE WHEN r.overallRating >= 3.5 AND r.overallRating < 4.5 THEN 1 ELSE 0 END) AS fourStarReviews,
                   SUM(CASE WHEN r.overallRating >= 2.5 AND r.overallRating < 3.5 THEN 1 ELSE 0 END) AS threeStarReviews,
                   SUM(CASE WHEN r.overallRating >= 1.5 AND r.overallRating < 2.5 THEN 1 ELSE 0 END) AS twoStarReviews,
                   SUM(CASE WHEN r.overallRating < 1.5 THEN 1 ELSE 0 END) AS oneStarReviews
            FROM Review r
            WHERE r.targetType = :targetType
              AND r.targetId = :targetId
              AND r.isHidden = false
              AND r.isPublic = true
            """)
    RatingSummary summarizePublicByTarget(
            @Param("targetType") ReviewTargetType targetType,
            @Param("targetId") UUID targetId
    );

    @EntityGraph(attributePaths = "reviewer")
    Page<Review> findByReviewerId(UUID reviewerId, Pageable pageable);
    Optional<Review> findByReviewerIdAndTargetTypeAndTargetId(UUID reviewerId, ReviewTargetType targetType, UUID targetId);

    @Query("SELECT COUNT(r) FROM Review r WHERE r.targetType = :targetType AND r.targetId = :targetId AND r.isHidden = false AND r.isPublic = true")
    Long countPublicByTarget(@Param("targetType") ReviewTargetType targetType, @Param("targetId") UUID targetId);

    @Query("SELECT AVG(r.overallRating) FROM Review r WHERE r.targetType = :targetType AND r.targetId = :targetId AND r.isHidden = false AND r.isPublic = true")
    BigDecimal averagePublicRatingByTarget(@Param("targetType") ReviewTargetType targetType, @Param("targetId") UUID targetId);

    @Query("""
            SELECT r.targetId AS courseId,
                   AVG(r.overallRating) AS averageRating
            FROM Review r
            WHERE r.targetType = :targetType
              AND r.targetId IN :courseIds
              AND r.isHidden = false
              AND r.isPublic = true
            GROUP BY r.targetId
            """)
    List<CourseRatingStats> aggregateRatingsByCourseIds(
            @Param("targetType") ReviewTargetType targetType,
            @Param("courseIds") Collection<UUID> courseIds
    );
}
