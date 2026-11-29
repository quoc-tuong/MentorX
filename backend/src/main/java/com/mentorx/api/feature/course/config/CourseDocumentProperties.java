package com.mentorx.api.feature.course.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.LinkedHashSet;
import java.util.Set;

@Configuration
@ConfigurationProperties(prefix = "app.course-document")
@Data
public class CourseDocumentProperties {

    private int connectTimeoutMillis = 3_000;
    private int readTimeoutMillis = 10_000;
    private long maxSourceBytes = 15L * 1024 * 1024;
    private long maxOutputBytes = 20L * 1024 * 1024;
    private long maxMainMemoryBytes = 8L * 1024 * 1024;
    private int maxPageCount = 250;
    private Set<String> allowedRemoteHosts = new LinkedHashSet<>(Set.of("res.cloudinary.com"));
}
