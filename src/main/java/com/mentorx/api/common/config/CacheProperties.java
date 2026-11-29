package com.mentorx.api.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Data
@Configuration
@ConfigurationProperties(prefix = "app.cache")
public class CacheProperties {

    private long maximumSize = 2_000;
    private Duration activeCategoriesTtl = Duration.ofMinutes(30);
    private Duration activeSkillsTtl = Duration.ofMinutes(30);
    private Duration featuredMentorsTtl = Duration.ofMinutes(2);
    private Duration dashboardTtl = Duration.ofMinutes(5);
    private Duration analyticsTtl = Duration.ofMinutes(5);
    private Duration publicMentorProfileTtl = Duration.ofMinutes(2);
    private Duration mentorRatingSummaryTtl = Duration.ofMinutes(5);
    private Duration platformSettingsTtl = Duration.ofMinutes(30);
}
