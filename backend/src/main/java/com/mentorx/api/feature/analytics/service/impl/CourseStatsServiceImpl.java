package com.mentorx.api.feature.analytics.service.impl;

import com.mentorx.api.feature.analytics.dto.response.CourseStatsResponse;
import com.mentorx.api.feature.analytics.dto.response.CourseStatsResponse.CourseBreakdown;
import com.mentorx.api.feature.analytics.service.CourseStatsService;
import com.mentorx.api.feature.course.entity.Course;
import com.mentorx.api.feature.course.repository.CourseEnrollmentRepository;
import com.mentorx.api.feature.course.repository.CourseEnrollmentRepository.CourseEnrollmentStats;
import com.mentorx.api.feature.course.repository.CourseLessonRepository;
import com.mentorx.api.feature.course.repository.CourseLessonRepository.CourseLessonViewStats;
import com.mentorx.api.feature.course.repository.CourseRepository;
import com.mentorx.api.feature.review.enums.ReviewTargetType;
import com.mentorx.api.feature.review.repository.ReviewRepository;
import com.mentorx.api.feature.review.repository.ReviewRepository.CourseRatingStats;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CourseStatsServiceImpl implements CourseStatsService {

    private final CourseRepository courseRepository;
    private final CourseEnrollmentRepository enrollmentRepository;
    private final CourseLessonRepository lessonRepository;
    private final ReviewRepository reviewRepository;

    @Override
    public CourseStatsResponse getStats(UUID userId, UUID courseId) {
        List<Course> courses = listCoursesForInstructor(userId, courseId);

        if (courses.isEmpty()) {
            return new CourseStatsResponse(
                    userId, 0, 0, BigDecimal.ZERO, 0, 0.0, 0L, List.of()
            );
        }

        int totalCourses = courses.size();
        int totalSold = 0;
        BigDecimal totalRevenue = BigDecimal.ZERO;
        long totalEnrollments = 0;
        long totalLessonViews = 0;
        double weightedCompletion = 0.0;
        long completionWeight = 0;
        List<CourseBreakdown> breakdowns = new ArrayList<>(totalCourses);
        List<UUID> courseIds = courses.stream().map(Course::getId).toList();

        Map<UUID, CourseEnrollmentStats> enrollmentsByCourse = enrollmentRepository
                .aggregateStatsByCourseIds(courseIds)
                .stream()
                .collect(Collectors.toMap(CourseEnrollmentStats::getCourseId, Function.identity()));
        Map<UUID, Long> viewsByCourse = lessonRepository
                .aggregateViewsByCourseIds(courseIds)
                .stream()
                .collect(Collectors.toMap(CourseLessonViewStats::getCourseId, CourseLessonViewStats::getViewCount));
        Map<UUID, BigDecimal> ratingsByCourse = reviewRepository
                .aggregateRatingsByCourseIds(ReviewTargetType.COURSE, courseIds)
                .stream()
                .collect(Collectors.toMap(CourseRatingStats::getCourseId, CourseRatingStats::getAverageRating));

        for (Course c : courses) {
            UUID cid = c.getId();
            CourseEnrollmentStats enrollmentStats = enrollmentsByCourse.get(cid);
            long enrolled = enrollmentStats == null ? 0L : enrollmentStats.getEnrollmentCount();
            long sold = enrolled;
            long completed = enrollmentStats == null ? 0L : enrollmentStats.getCompletedCount();
            BigDecimal allRevenue = enrollmentStats == null ? BigDecimal.ZERO : enrollmentStats.getRevenue();
            long lessonViews = viewsByCourse.getOrDefault(cid, 0L);
            BigDecimal avgRating = ratingsByCourse.get(cid);

            double completion = enrolled == 0 ? 0.0 :
                    BigDecimal.valueOf(completed)
                            .divide(BigDecimal.valueOf(enrolled), 4, RoundingMode.HALF_UP)
                            .doubleValue();

            totalSold += (int) sold;
            totalRevenue = totalRevenue.add(allRevenue);
            totalEnrollments += enrolled;
            totalLessonViews += lessonViews;
            weightedCompletion += completion * enrolled;
            completionWeight += enrolled;

            breakdowns.add(new CourseBreakdown(
                    cid,
                    c.getTitle(),
                    (int) sold,
                    allRevenue,
                    (int) enrolled,
                    completion,
                    lessonViews,
                    avgRating == null ? 0.0 : avgRating.doubleValue()
            ));
        }

        double averageCompletion = completionWeight == 0 ? 0.0 :
                BigDecimal.valueOf(weightedCompletion)
                        .divide(BigDecimal.valueOf(completionWeight), 4, RoundingMode.HALF_UP)
                        .doubleValue();

        return new CourseStatsResponse(
                userId, totalCourses, totalSold, totalRevenue,
                (int) totalEnrollments, averageCompletion, totalLessonViews, breakdowns
        );
    }

    private List<Course> listCoursesForInstructor(UUID userId, UUID courseId) {
        if (courseId != null) {
            return courseRepository.findById(courseId)
                    .filter(c -> c.getInstructor() != null
                            && userId.equals(c.getInstructor().getId()))
                    .map(List::of)
                    .orElse(List.of());
        }
        Page<Course> page = courseRepository.findByInstructorIdAndDeletedAtIsNull(
                userId, PageRequest.of(0, Integer.MAX_VALUE));
        return page.getContent();
    }
}
