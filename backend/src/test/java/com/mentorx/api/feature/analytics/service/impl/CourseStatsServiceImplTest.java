package com.mentorx.api.feature.analytics.service.impl;

import com.mentorx.api.feature.analytics.dto.response.CourseStatsResponse;
import com.mentorx.api.feature.course.entity.Course;
import com.mentorx.api.feature.course.repository.CourseEnrollmentRepository;
import com.mentorx.api.feature.course.repository.CourseEnrollmentRepository.CourseEnrollmentStats;
import com.mentorx.api.feature.course.repository.CourseLessonRepository;
import com.mentorx.api.feature.course.repository.CourseLessonRepository.CourseLessonViewStats;
import com.mentorx.api.feature.course.repository.CourseRepository;
import com.mentorx.api.feature.review.enums.ReviewTargetType;
import com.mentorx.api.feature.review.repository.ReviewRepository;
import com.mentorx.api.feature.review.repository.ReviewRepository.CourseRatingStats;
import com.mentorx.api.feature.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * M12.2 Phase H3: unit tests for CourseStatsServiceImpl.
 * Covers batched aggregate queries and the zero-enrollment edge case.
 */
class CourseStatsServiceImplTest {

    private CourseRepository courseRepository;
    private CourseEnrollmentRepository enrollmentRepository;
    private CourseLessonRepository lessonRepository;
    private ReviewRepository reviewRepository;

    private CourseStatsServiceImpl service;

    @BeforeEach
    void setUp() {
        courseRepository = mock(CourseRepository.class);
        enrollmentRepository = mock(CourseEnrollmentRepository.class);
        lessonRepository = mock(CourseLessonRepository.class);
        reviewRepository = mock(ReviewRepository.class);

        service = new CourseStatsServiceImpl(courseRepository, enrollmentRepository, lessonRepository, reviewRepository);
    }

    // Regression: each metric is fetched once for all courses.

    @Test
    void getStats_usesOneAggregateQueryPerMetric() {
        UUID userId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        Course course = buildCourse(courseId, userId);
        CourseEnrollmentStats enrollmentStats = mock(CourseEnrollmentStats.class);
        CourseLessonViewStats lessonStats = mock(CourseLessonViewStats.class);
        CourseRatingStats ratingStats = mock(CourseRatingStats.class);

        when(courseRepository.findByInstructorIdAndDeletedAtIsNull(eq(userId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(course)));
        when(enrollmentStats.getCourseId()).thenReturn(courseId);
        when(enrollmentStats.getEnrollmentCount()).thenReturn(5L);
        when(enrollmentStats.getCompletedCount()).thenReturn(3L);
        when(enrollmentStats.getRevenue()).thenReturn(new BigDecimal("1500.00"));
        when(enrollmentRepository.aggregateStatsByCourseIds(List.of(courseId)))
                .thenReturn(List.of(enrollmentStats));
        when(lessonStats.getCourseId()).thenReturn(courseId);
        when(lessonStats.getViewCount()).thenReturn(200L);
        when(lessonRepository.aggregateViewsByCourseIds(List.of(courseId)))
                .thenReturn(List.of(lessonStats));
        when(ratingStats.getCourseId()).thenReturn(courseId);
        when(ratingStats.getAverageRating()).thenReturn(new BigDecimal("4.50"));
        when(reviewRepository.aggregateRatingsByCourseIds(ReviewTargetType.COURSE, List.of(courseId)))
                .thenReturn(List.of(ratingStats));

        CourseStatsResponse result = service.getStats(userId, null);

        verify(enrollmentRepository).aggregateStatsByCourseIds(List.of(courseId));
        verify(lessonRepository).aggregateViewsByCourseIds(List.of(courseId));
        verify(reviewRepository).aggregateRatingsByCourseIds(ReviewTargetType.COURSE, List.of(courseId));
        verify(enrollmentRepository, never()).countByCourseId(any());
        verify(enrollmentRepository, never()).findByCourseId(eq(courseId), any(Pageable.class));

        assertThat(result.totalRevenueMxc()).isEqualByComparingTo(new BigDecimal("1500.00"));
        assertThat(result.totalCoursesSold()).isEqualTo(5);
        assertThat(result.totalLessonViews()).isEqualTo(200L);
        assertThat(result.courses().get(0).averageRating()).isEqualTo(4.5);
    }

    // Zero enrollments must not cause division by zero.

    @Test
    void getStats_completionRateHandlesZeroEnrollments() {
        UUID userId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        Course course = buildCourse(courseId, userId);

        when(courseRepository.findByInstructorIdAndDeletedAtIsNull(eq(userId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(course)));
        when(enrollmentRepository.aggregateStatsByCourseIds(List.of(courseId))).thenReturn(List.of());
        when(lessonRepository.aggregateViewsByCourseIds(List.of(courseId))).thenReturn(List.of());
        when(reviewRepository.aggregateRatingsByCourseIds(ReviewTargetType.COURSE, List.of(courseId)))
                .thenReturn(List.of());

        CourseStatsResponse result = service.getStats(userId, null);

        // No exception thrown, completion rate is 0
        assertThat(result.totalCourses()).isEqualTo(1);
        assertThat(result.totalCoursesSold()).isZero();
        assertThat(result.totalRevenueMxc()).isEqualByComparingTo(BigDecimal.ZERO);
        // Verify breakdowns exist
        assertThat(result.courses()).hasSize(1);
        assertThat(result.courses().get(0).completionRate()).isZero();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private Course buildCourse(UUID courseId, UUID instructorId) {
        User instructor = new User();
        instructor.setId(instructorId);
        Course course = new Course();
        course.setId(courseId);
        course.setTitle("Test Course");
        course.setInstructor(instructor);
        return course;
    }
}
