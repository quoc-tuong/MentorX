package com.mentorx.api.feature.course.service.impl;

import com.mentorx.api.common.exception.AppException;
import com.mentorx.api.common.exception.ErrorCode;
import com.mentorx.api.feature.course.config.CourseDocumentProperties;
import com.mentorx.api.feature.system.config.CloudinaryProperties;
import com.mentorx.api.feature.system.config.FileStorageProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CourseDocumentSourceReaderTest {

    @TempDir
    Path uploadDir;

    private CourseDocumentProperties documentProperties;
    private CourseDocumentSourceReader sourceReader;

    @BeforeEach
    void setUp() {
        FileStorageProperties fileProperties = new FileStorageProperties();
        fileProperties.setUploadDir(uploadDir.toString());

        CloudinaryProperties cloudinaryProperties = new CloudinaryProperties();
        cloudinaryProperties.setCloudName("mentorx-test");

        documentProperties = new CourseDocumentProperties();
        sourceReader = new CourseDocumentSourceReader(
                fileProperties,
                cloudinaryProperties,
                documentProperties
        );
    }

    @Test
    void opensNestedLocalUploadWithoutDroppingItsDirectory() throws Exception {
        Path document = uploadDir.resolve("private/document/lesson.pdf");
        Files.createDirectories(document.getParent());
        Files.write(document, new byte[]{1, 2, 3});

        try (InputStream input = sourceReader.open(
                "http://localhost:8080/uploads/private/document/lesson.pdf?download=true")) {
            assertThat(input.readAllBytes()).containsExactly(1, 2, 3);
        }
    }

    @Test
    void rejectsPathTraversal() {
        assertThatThrownBy(() -> sourceReader.open("../secret.pdf"))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.ACCESS_DENIED));
    }

    @Test
    void rejectsUnapprovedRemoteHostBeforeConnecting() {
        assertThatThrownBy(() -> sourceReader.open("https://example.com/document.pdf"))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.ACCESS_DENIED));
    }

    @Test
    void rejectsAllowedHostWhenItResolvesToLoopback() {
        documentProperties.setAllowedRemoteHosts(Set.of("localhost"));

        assertThatThrownBy(() -> sourceReader.open("https://localhost/document.pdf"))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.ACCESS_DENIED));
    }

    @Test
    void rejectsLocalFileLargerThanConfiguredLimit() throws Exception {
        documentProperties.setMaxSourceBytes(2);
        Path document = uploadDir.resolve("lesson.pdf");
        Files.write(document, new byte[]{1, 2, 3});

        assertThatThrownBy(() -> sourceReader.open("lesson.pdf"))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST));
    }
}
