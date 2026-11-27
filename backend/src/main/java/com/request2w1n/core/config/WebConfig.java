package com.request2w1n.core.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.web.config.EnableSpringDataWebSupport;

/**
 * Настройки web-слоя.
 * VIA_DTO — сериализация Page через стабильный DTO (без предупреждений Spring Data).
 */
@Configuration
@EnableSpringDataWebSupport(
        pageSerializationMode = EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO
)
public class WebConfig {
}
