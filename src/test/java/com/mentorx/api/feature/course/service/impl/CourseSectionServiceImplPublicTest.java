package com.mentorx.api.feature.course.service.impl;

import com.mentorx.api.common.enums.CourseStatus;
import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.feature.course.entity.Course;
import com.mentorx.api.feature.course.mapper.CourseMapper;
import com.mentorx.api.feature.course.repository.CourseRepository;
import com.mentorx.api.feature.course.repository.CourseSectionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourseSectionServiceImplPublicTest {

    @Mock
    private CourseSectionRepository sectionRepository;

    @Mock
    private CourseRepository courseRepository;

    @Mock
    private CourseMapper mapper;

    @InjectMocks
    private CourseSectionServiceImpl service;

    @Test
    void rejectsPublishedSectionLookupForArchivedCourse() {
        UUID courseId = UUID.randomUUID();
        Course course = Course.builder()
                .status(CourseStatus.ARCHIVED)
                .build();
        when(courseRepository.findByIdAndDeletedAtIsNull(courseId)).thenReturn(Optional.of(course));

        assertThrows(AppException.class, () -> service.getPublishedSectionsByCourseId(courseId));

        verifyNoInteractions(sectionRepository, mapper);
    }
}
