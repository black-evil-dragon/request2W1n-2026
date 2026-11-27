package com.request2w1n.core.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;


@Data
@Configuration
@ConfigurationProperties(prefix = "app.security.cookie")
public class CookieConfig {
    private boolean secure;
    private String sameSite;
}
