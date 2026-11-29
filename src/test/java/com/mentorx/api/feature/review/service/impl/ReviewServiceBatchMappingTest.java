package com.mentorx.api.feature.review.service.impl;

import com.mentorx.api.feature.course.entity.Course;
import com.mentorx.api.feature.course.repository.CourseEnrollmentRepository;
import com.mentorx.api.feature.course.repository.CourseRepository;
import com.mentorx.api.feature.job.repository.ContractRepository;
import com.mentorx.api.feature.review.dto.request.ReviewCreateRequest;
import com.mentorx.api.feature.review.entity.Review;
import com.mentorx.api.feature.review.enums.ReviewTargetType;
import com.mentorx.api.feature.review.repository.ReviewRepository;
import com.mentorx.api.feature.review.repository.ReviewVoteRepository;
import com.mentorx.api.feature.user.entity.User;
import com.mentorx.api.feature.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewServiceBatchMappingTest {

    @Mock private ReviewRepository reviewRepository;
    @Mock private UserRepository userRepository;
    @Mock private ContractRepository contractRepository;
    @Mock private CourseRepository courseRepository;
    @Mock private CourseEnrollmentRepository courseEnrollmentRepository;
    @Mock private ReviewVoteRepository reviewVoteRepository;

    @InjectMocks
    private ReviewServiceImpl service;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void mapsOnePageWithOneBatchTargetLookupAndNoAnonymousUserLookup() {
        UUID courseId = UUID.randomUUID();
        Review first = review(courseId, "First reviewer");
        Review second = review(courseId, "Second reviewer");
        PageRequest pageable = PageRequest.of(0, 20);

        when(reviewRepository.findPublicByTargetAndRating(
                ReviewTargetType.COURSE,
                courseId,
                null,
                pageable
        )).thenReturn(new PageImpl<>(List.of(first, second), pageable, 2));

        Course course = new Course();
        course.setId(courseId);
        course.setTitle("Scalable Spring");
        when(courseRepository.findAllById(any())).thenReturn(List.of(course));

        var result = service.getReviewsByTarget(ReviewTargetType.COURSE, courseId, pageable);

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getContent()).allMatch(review -> "Scalable Spring".equals(review.targetTitle()));
        verify(courseRepository).findAllById(any());
        verify(userRepository, never()).findByEmail(any());
        verify(reviewVoteRepository, never()).findByUserIdAndReviewIdIn(any(), any());
    }

    @Test
    void forwardsRatingBucketToThePublicReviewQuery() {
        UUID mentorId = UUID.randomUUID();
        PageRequest pageable = PageRequest.of(0, 10);
        when(reviewRepository.findPublicByTargetAndRating(
                ReviewTargetType.MENTOR,
                mentorId,
                5,
                pageable
        )).thenReturn(new PageImpl<>(List.of(), pageable, 0));

        var result = service.getReviewsByTarget(
                ReviewTargetType.MENTOR,
                mentorId,
                5,
                pageable
        );

        assertThat(result).isEmpty();
        verify(reviewRepository).findPublicByTargetAndRating(
                ReviewTargetType.MENTOR,
                mentorId,
                5,
                pageable
        );
    }

    @Test
    void mapsPublicRatingSummaryWithoutExposingReviewBodies() {
        UUID mentorId = UUID.randomUUID();
        ReviewRepository.RatingSummary projection = mock(ReviewRepository.RatingSummary.class);
        when(projection.getAverageRating()).thenReturn(new BigDecimal("4.8"));
        when(projection.getTotalReviews()).thenReturn(2L);
        when(projection.getFiveStarReviews()).thenReturn(2L);
        when(projection.getFourStarReviews()).thenReturn(0L);
        when(projection.getThreeStarReviews()).thenReturn(0L);
        when(projection.getTwoStarReviews()).thenReturn(0L);
        when(projection.getOneStarReviews()).thenReturn(0L);
        when(reviewRepository.summarizePublicByTarget(ReviewTargetType.MENTOR, mentorId))
                .thenReturn(projection);

        var summary = service.getReviewSummary(ReviewTargetType.MENTOR, mentorId);

        assertThat(summary.averageRating()).isEqualByComparingTo("4.8");
        assertThat(summary.totalReviews()).isEqualTo(2);
        assertThat(summary.fiveStarReviews()).isEqualTo(2);
    }

    @Test
    void permitsMentorReviewWhenReviewerBoughtCourseFromMentor() {
        UUID learnerId = UUID.randomUUID();
        UUID mentorId = UUID.randomUUID();
        when(contractRepository.existsClientMentorRelationshipExcludingStatus(
                learnerId,
                mentorId,
                com.mentorx.api.feature.job.enums.ContractStatus.DRAFT
        )).thenReturn(false);
        when(courseEnrollmentRepository.existsByStudentIdAndCourseInstructorId(learnerId, mentorId))
                .thenReturn(true);

        assertThat(service.canReviewMentor(learnerId, mentorId)).isTrue();
    }

    @Test
    void createsMentorReviewWhenReviewerBoughtCourseFromMentor() {
        UUID learnerId = UUID.randomUUID();
        UUID mentorId = UUID.randomUUID();
        User learner = user(learnerId, "Learner");
        User mentor = user(mentorId, "Mentor");
        ReviewCreateRequest request = new ReviewCreateRequest(
                learnerId,
                ReviewTargetType.MENTOR,
                mentorId,
                new BigDecimal("5.0"),
                null,
                null,
                null,
                null,
                null,
                "Useful course",
                "Great mentor",
                null,
                null,
                false,
                true,
                "vi",
                null
        );

        when(reviewRepository.findByReviewerIdAndTargetTypeAndTargetId(learnerId, ReviewTargetType.MENTOR, mentorId))
                .thenReturn(Optional.empty());
        when(userRepository.findById(learnerId)).thenReturn(Optional.of(learner));
        when(contractRepository.existsClientMentorRelationshipExcludingStatus(
                learnerId,
                mentorId,
                com.mentorx.api.feature.job.enums.ContractStatus.DRAFT
        )).thenReturn(false);
        when(courseEnrollmentRepository.existsByStudentIdAndCourseInstructorId(learnerId, mentorId))
                .thenReturn(true);
        when(reviewRepository.save(any(Review.class))).thenAnswer(invocation -> {
            Review review = invocation.getArgument(0);
            review.setId(UUID.randomUUID());
            review.setCreatedAt(LocalDateTime.now());
            review.setUpdatedAt(LocalDateTime.now());
            return review;
        });
        when(userRepository.findAllById(any())).thenReturn(List.of(mentor));

        var response = service.createReview(learnerId, request);

        assertThat(response.targetType()).isEqualTo(ReviewTargetType.MENTOR);
        assertThat(response.targetId()).isEqualTo(mentorId);
        assertThat(response.reviewText()).isEqualTo("Useful course");
        verify(courseEnrollmentRepository).existsByStudentIdAndCourseInstructorId(learnerId, mentorId);
        verify(reviewRepository).save(any(Review.class));
    }

    private Review review(UUID courseId, String reviewerName) {
        User reviewer = user(UUID.randomUUID(), reviewerName);

        Review review = new Review();
        review.setId(UUID.randomUUID());
        review.setReviewer(reviewer);
        review.setTargetType(ReviewTargetType.COURSE);
        review.setTargetId(courseId);
        review.setOverallRating(new BigDecimal("5.0"));
        review.setIsAnonymous(false);
        review.setIsPublic(true);
        review.setIsFeatured(false);
        review.setIsVerified(false);
        review.setHelpfulCount(0);
        review.setNotHelpfulCount(0);
        review.setReportCount(0);
        review.setIsModerated(false);
        review.setIsHidden(false);
        review.setCreatedAt(LocalDateTime.now());
        review.setUpdatedAt(LocalDateTime.now());
        return review;
    }

    private User user(UUID userId, String name) {
        User user = User.builder()
                .email(name.replace(" ", "") + "@example.com")
                .fullName(name)
                .displayName(name)
                .build();
        user.setId(userId);
        return user;
    }
}
