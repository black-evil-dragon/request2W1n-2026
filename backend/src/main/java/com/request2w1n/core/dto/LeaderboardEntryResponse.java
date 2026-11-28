package com.request2w1n.core.dto;

import com.request2w1n.core.models.User;

public record LeaderboardEntryResponse(Long id, String name, int rating) {
    public static LeaderboardEntryResponse from(User user) {
        String email = user.getEmail();
        return new LeaderboardEntryResponse(user.getId(), email.split("@", 2)[0], user.getRating());
    }
}
