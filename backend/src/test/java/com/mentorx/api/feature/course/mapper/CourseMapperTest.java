package com.mentorx.api.feature.course.mapper;

import com.mentorx.api.feature.course.dto.response.CourseEnrollmentCourseSummaryResponse;
import com.mentorx.api.feature.course.entity.Course;
import com.mentorx.api.feature.user.entity.User;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CourseMapperTest {

    private final CourseMapper mapper = Mappers.getMapper(CourseMapper.class);

    @Test
    void enrollmentCourseSummaryIncludesInstructorUserId() {
        UUID courseId = UUID.randomUUID();
        UUID instructorId = UUID.randomUUID();

        User instructor = new User();
        instructor.setId(instructorId);
        instructor.setFullName("Mentor A");

        Course course = new Course();
        course.setId(courseId);
        course.setInstructor(instructor);
        course.setTitle("Course A");

        CourseEnrollmentCourseSummaryResponse response = mapper.toEnrollmentCourseSummary(course);

        assertThat(response.courseId()).isEqualTo(courseId);
        assertThat(response.instructorId()).isEqualTo(instructorId);
        assertThat(response.instructorName()).isEqualTo("Mentor A");
    }
}
