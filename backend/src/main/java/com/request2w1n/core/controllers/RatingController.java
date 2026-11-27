package com.request2w1n.core.controllers;

import com.request2w1n.core.dto.*;
import com.request2w1n.core.services.PlayerRatingService;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import lombok.RequiredArgsConstructor;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/profile/rating")
@RequiredArgsConstructor
@Validated
public class RatingController {
    private final PlayerRatingService ratings;

    @GetMapping
    public RatingDto profile(UserPrincipal principal) {
        return ratings.profile(principal.id());
    }

    @GetMapping("/history")
    public List<RankedHistoryDto> history(
            UserPrincipal principal,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int page) {
        return ratings.history(principal.id(), page);
    }
}
