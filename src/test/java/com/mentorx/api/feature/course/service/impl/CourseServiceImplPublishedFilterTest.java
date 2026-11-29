package com.mentorx.api.feature.course.service.impl;

import com.mentorx.api.common.security.MentorModeAccessService;
import com.mentorx.api.common.util.CloudinaryMediaService;
import com.mentorx.api.feature.course.repository.CourseEnrollmentRepository;
import com.mentorx.api.feature.course.repository.CourseRepository;
import com.mentorx.api.feature.course.service.CourseCurriculumService;
import com.mentorx.api.feature.system.repository.SkillRepository;
import com.mentorx.api.feature.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourseServiceImplPublishedFilterTest {

    @Mock
    private CourseRepository courseRepository;

    @Mock
    private CourseEnrollmentRepository courseEnrollmentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private MentorModeAccessService mentorModeAccessService;

    @Mock
    private SkillRepository skillRepository;

    @Mock
    private CloudinaryMediaService cloudinaryMediaService;

    @Mock
    private CourseCurriculumService courseCurriculumService;

    @InjectMocks
    private CourseServiceImpl courseService;

    @Test
    void getPublishedForwardsInstructorFilterToRepository() {
        UUID instructorId = UUID.randomUUID();
        Pageable pageable = PageRequest.of(0, 6);

        when(courseRepository.findPublishedWithFilters(
                "PUBLISHED",
                null,
                instructorId,
                null,
                null,
                null,
                null,
                pageable
        )).thenReturn(Page.empty(pageable));

        var result = courseService.getPublished(
                null,
                instructorId,
                null,
                null,
                null,
                null,
                pageable
        );

        assertThat(result).isEmpty();
        verify(courseRepository).findPublishedWithFilters(
                "PUBLISHED",
                null,
                instructorId,
                null,
                null,
                null,
                null,
                pageable
        );
    }
}
