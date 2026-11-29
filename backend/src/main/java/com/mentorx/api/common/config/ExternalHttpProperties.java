package com.mentorx.api.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app.http-client")
@Data
public class ExternalHttpProperties {

    private int connectTimeoutMillis = 3_000;
    private int readTimeoutMillis = 10_000;
}
