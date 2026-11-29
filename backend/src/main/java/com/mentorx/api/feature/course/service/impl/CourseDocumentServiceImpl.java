package com.mentorx.api.feature.course.service.impl;

import com.mentorx.api.common.enums.CourseStatus;
import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.feature.course.config.CourseDocumentProperties;
import com.mentorx.api.feature.course.entity.Course;
import com.mentorx.api.feature.course.entity.CourseDownloadAudit;
import com.mentorx.api.feature.course.entity.CourseLesson;
import com.mentorx.api.feature.course.repository.CourseEnrollmentRepository;
import com.mentorx.api.feature.course.repository.CourseDownloadAuditRepository;
import com.mentorx.api.feature.course.repository.CourseLessonRepository;
import com.mentorx.api.feature.course.service.CourseDocumentPayload;
import com.mentorx.api.feature.course.service.CourseDocumentService;
import com.mentorx.api.feature.user.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.io.MemoryUsageSetting;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState;
import org.apache.pdfbox.util.Matrix;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class CourseDocumentServiceImpl implements CourseDocumentService {

    private static final int PREVIEW_PAGE_LIMIT = 2;
    private static final float WATERMARK_FONT_SIZE = 48f;
    private static final float WATERMARK_OPACITY = 0.15f;

    private final CourseLessonRepository lessonRepository;
    private final CourseEnrollmentRepository enrollmentRepository;
    private final CourseDownloadAuditRepository downloadAuditRepository;
    private final CourseDocumentSourceReader sourceReader;
    private final CourseDocumentProperties documentProperties;

    @Override
    public CourseDocumentPayload getPreview(UUID lessonId, User viewer) {
        CourseLesson lesson = requireLesson(lessonId);
        Course course = lesson.getSection().getCourse();

        boolean hasFullAccess = hasFullAccess(course, viewer);
        if (!hasFullAccess && !Boolean.TRUE.equals(lesson.getIsFreePreview())) {
            throw new AppException(ErrorCode.ACCESS_DENIED);
        }

        return buildDocumentPayload(lesson, course, viewer, !hasFullAccess);
    }

    @Override
    public CourseDocumentPayload getDownload(UUID lessonId, User viewer, String ipAddress, String userAgent) {
        if (viewer == null) {
            throw new AppException(ErrorCode.ACCESS_DENIED);
        }

        CourseLesson lesson = requireLesson(lessonId);
        Course course = lesson.getSection().getCourse();

        if (!hasFullAccess(course, viewer)) {
            throw new AppException(ErrorCode.ACCESS_DENIED);
        }

        CourseDocumentPayload payload = buildDocumentPayload(lesson, course, viewer, false);
        downloadAuditRepository.save(CourseDownloadAudit.builder()
                .course(course)
                .lesson(lesson)
                .user(viewer)
                .fileUrl(lesson.getResourceUrl())
                .ipAddress(ipAddress)
                .userAgent(userAgent)
                .downloadedAt(LocalDateTime.now())
                .build());
        return payload;
    }

    private CourseLesson requireLesson(UUID lessonId) {
        CourseLesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new AppException(ErrorCode.LESSON_NOT_FOUND));

        if (lesson.getIsPublished() == null || !lesson.getIsPublished()) {
            throw new AppException(ErrorCode.ACCESS_DENIED);
        }

        Course course = lesson.getSection().getCourse();
        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw new AppException(ErrorCode.COURSE_NOT_PUBLISHED);
        }

        return lesson;
    }

    private boolean hasFullAccess(Course course, User viewer) {
        if (viewer == null) {
            return false;
        }
        if (course.getInstructor() != null && viewer.getId().equals(course.getInstructor().getId())) {
            return true;
        }
        if (viewer.getUserRoles() != null && viewer.getUserRoles().stream()
                .anyMatch(userRole -> userRole.getRole() != null
                        && "ADMIN".equalsIgnoreCase(userRole.getRole().getRoleName()))) {
            return true;
        }
        return enrollmentRepository.existsByCourseIdAndStudentId(course.getId(), viewer.getId());
    }

    private CourseDocumentPayload buildDocumentPayload(CourseLesson lesson, Course course, User viewer, boolean previewOnly) {
        String watermark = buildWatermarkText(viewer);
        String fileName = buildFileName(course.getTitle(), lesson.getTitle());

        MemoryUsageSetting memoryUsage = MemoryUsageSetting.setupMixed(
                documentProperties.getMaxMainMemoryBytes(),
                documentProperties.getMaxSourceBytes() * 4
        );
        try (InputStream inputStream = sourceReader.open(lesson.getResourceUrl());
             PDDocument source = PDDocument.load(inputStream, memoryUsage)) {
            validateDocument(source);
            if (previewOnly) {
                try (PDDocument preview = new PDDocument()) {
                    int limit = Math.min(PREVIEW_PAGE_LIMIT, source.getNumberOfPages());
                    for (int i = 0; i < limit; i++) {
                        preview.importPage(source.getPage(i));
                    }
                    return renderDocument(preview, watermark, fileName);
                }
            }
            return renderDocument(source, watermark, fileName);
        } catch (IOException ex) {
            log.error("Failed to generate document for lesson {}", lesson.getId(), ex);
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR, "Failed to render document", ex);
        }
    }

    private void validateDocument(PDDocument document) {
        int pageCount = document.getNumberOfPages();
        if (pageCount < 1 || pageCount > documentProperties.getMaxPageCount()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Document page count is outside the allowed range");
        }
    }

    private CourseDocumentPayload renderDocument(PDDocument document, String watermark, String fileName) throws IOException {
        applyWatermark(document, watermark);
        SizeLimitedOutputStream outputStream = new SizeLimitedOutputStream(documentProperties.getMaxOutputBytes());
        document.save(outputStream);
        return new CourseDocumentPayload(outputStream.toByteArray(), fileName);
    }

    private void applyWatermark(PDDocument document, String watermarkText) throws IOException {
        PDExtendedGraphicsState graphicsState = new PDExtendedGraphicsState();
        graphicsState.setNonStrokingAlphaConstant(WATERMARK_OPACITY);

        for (PDPage page : document.getPages()) {
            PDRectangle mediaBox = page.getMediaBox();
            float centerX = mediaBox.getWidth() / 2;
            float centerY = mediaBox.getHeight() / 2;

            try (PDPageContentStream contentStream = new PDPageContentStream(
                    document,
                    page,
                    PDPageContentStream.AppendMode.APPEND,
                    true,
                    true
            )) {
                contentStream.setGraphicsStateParameters(graphicsState);
                contentStream.setFont(PDType1Font.HELVETICA_BOLD, WATERMARK_FONT_SIZE);
                contentStream.setNonStrokingColor(150, 150, 150);
                contentStream.beginText();
                contentStream.setTextMatrix(Matrix.getRotateInstance(Math.toRadians(45), centerX, centerY));
                contentStream.showText(watermarkText);
                contentStream.endText();
            }
        }
    }

    private String buildWatermarkText(User viewer) {
        if (viewer == null) {
            return "MentorX Preview";
        }
        return "MentorX - " + viewer.getEmail() + " - " + LocalDateTime.now();
    }

    private String buildFileName(String courseTitle, String lessonTitle) {
        String baseName = (courseTitle + "-" + lessonTitle).trim();
        String sanitized = baseName.replaceAll("[^a-zA-Z0-9\\-_.]", "-");
        String collapsed = sanitized.replaceAll("-{2,}", "-");
        if (collapsed.isBlank()) {
            return "mentorx-document.pdf";
        }
        return collapsed + ".pdf";
    }

    private static final class SizeLimitedOutputStream extends OutputStream {
        private final ByteArrayOutputStream delegate = new ByteArrayOutputStream();
        private final long maxBytes;
        private long bytesWritten;

        private SizeLimitedOutputStream(long maxBytes) {
            this.maxBytes = maxBytes;
        }

        @Override
        public void write(int value) throws IOException {
            reserve(1);
            delegate.write(value);
        }

        @Override
        public void write(byte[] buffer, int offset, int length) throws IOException {
            reserve(length);
            delegate.write(buffer, offset, length);
        }

        private byte[] toByteArray() {
            return delegate.toByteArray();
        }

        private void reserve(int count) throws IOException {
            if (bytesWritten + count > maxBytes) {
                throw new IOException("Rendered document exceeds the maximum allowed size");
            }
            bytesWritten += count;
        }
    }
}
