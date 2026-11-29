package com.mentorx.api.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.LinkedHashSet;
import java.util.Set;

@Configuration
@ConfigurationProperties(prefix = "app.pagination")
@Data
public class PaginationProperties {

    private int maxPageSize = 100;
    private int publicMaxPageSize = 50;
    private Set<String> publicPathPatterns = new LinkedHashSet<>(Set.of(
            "/api/jobs",
            "/api/jobs/status/**",
            "/api/mentors",
            "/api/mentors/search",
            "/api/courses/published",
            "/api/blogs",
            "/api/v1/blogs",
            "/api/v1/feed/**"
    ));
}
