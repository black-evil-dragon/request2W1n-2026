package com.request2w1n.core.dto.bot;

import jakarta.validation.constraints.*;

public record BotOption(
        @NotBlank @Size(max = 100) String id,
        @DecimalMin("0") @DecimalMax("10000") double gain,
        @DecimalMin("0") @DecimalMax("10000") double removed,
        @DecimalMin("0") @DecimalMax("10000") double threat,
        @Min(0) @Max(100) int friendly,
        @Min(0) @Max(100) int future,
        @Min(0) @Max(100) int enemy,
        @DecimalMin("0") @DecimalMax("1") double centrality,
        @Min(0) @Max(1000) int length) {}
