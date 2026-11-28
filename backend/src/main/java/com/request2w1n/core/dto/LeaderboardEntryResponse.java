package com.request2w1n.core.dto;

import com.request2w1n.core.models.User;

public record LeaderboardEntryResponse(Long id, String email, int rating) {

    public static LeaderboardEntryResponse from(User user) {
        return new LeaderboardEntryResponse(user.getId(), user.getEmail(), user.getRating());
    }
}