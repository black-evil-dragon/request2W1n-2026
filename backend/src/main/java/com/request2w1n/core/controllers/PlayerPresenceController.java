package com.request2w1n.core.controllers;

import com.request2w1n.core.dto.UserPrincipal;
import com.request2w1n.core.services.PlayerPresenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class PlayerPresenceController {
    private final PlayerPresenceService presence;

    @PostMapping("/api/players/heartbeat")
    public OnlinePlayers heartbeat(@AuthenticationPrincipal UserPrincipal principal) {
        return new OnlinePlayers(presence.heartbeat(principal.id()));
    }

    public record OnlinePlayers(long count) {}
}
