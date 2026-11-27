package com.request2w1n.core.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

@Configuration
@EnableScheduling
public class CompetitiveConfig {
    @Bean
    public Clock competitiveClock() {
        return Clock.systemUTC();
    }
}
