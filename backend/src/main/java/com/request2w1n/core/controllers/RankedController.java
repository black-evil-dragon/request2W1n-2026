package com.request2w1n.core.controllers;

import com.request2w1n.core.dto.*;
import com.request2w1n.core.services.RankedQueueService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/ranked")
@RequiredArgsConstructor
public class RankedController {
    private final RankedQueueService queue;

    @GetMapping
    public RankedStateDto state(UserPrincipal principal) {
        return queue.state(principal.id());
    }

    @PostMapping("/search")
    public RankedStateDto search(UserPrincipal principal) {
        return queue.search(principal.id());
    }

    @PostMapping("/cancel")
    public RankedStateDto cancel(UserPrincipal principal) {
        return queue.cancel(principal.id());
    }

    @PostMapping("/respond")
    public RankedStateDto respond(
            UserPrincipal principal, @Valid @RequestBody MatchResponse request) {
        return queue.respond(principal.id(), request.matchId(), request.accept());
    }

    public record MatchResponse(@NotNull UUID matchId, @NotNull Boolean accept) {}
}
