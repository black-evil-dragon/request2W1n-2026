package com.request2w1n.core.dto;

import com.request2w1n.core.models.enums.RoleType;

public record AuthResponse(
    UserItemDto user,
    String token,
    RoleType role
) {}
