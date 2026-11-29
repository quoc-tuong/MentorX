package com.mentorx.api.feature.course.service;

import com.mentorx.api.feature.course.dto.request.CourseLessonCreateRequest;
import com.mentorx.api.feature.course.dto.request.CourseLessonUpdateRequest;
import com.mentorx.api.feature.course.dto.response.CourseLessonResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface CourseLessonService {
    
    CourseLessonResponse createLesson(CourseLessonCreateRequest request);
    
    CourseLessonResponse getLessonById(UUID id);
    
    List<CourseLessonResponse> getLessonsBySectionId(UUID sectionId);
    
    Page<CourseLessonResponse> getLessonsBySectionId(UUID sectionId, Pageable pageable);
    
    List<CourseLessonResponse> getAllLessonsByCourseId(UUID courseId);
    
    CourseLessonResponse updateLesson(UUID id, CourseLessonUpdateRequest request);
    
    void deleteLesson(UUID id);
    
    Long countLessonsBySectionId(UUID sectionId);
    
    List<CourseLessonResponse> getFreePreviewLessonsByCourseId(UUID courseId);

    /**
     * Public course outline: every published lesson across all sections, visible to anonymous
     * and non-enrolled callers, with gated content fields (video/article/resource/metadata)
     * redacted for lessons the caller isn't entitled to (not free-preview, not enrolled/owner/admin).
     */
    List<CourseLessonResponse> getCourseOutlineByCourseId(UUID courseId);

    void incrementViewCount(UUID lessonId);
}
