package com.request2w1n.bot.controllers;

import com.request2w1n.bot.dto.*;
import com.request2w1n.bot.services.BotStrategy;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
public class BotController {
    private final BotStrategy strategy;

    public BotController(BotStrategy strategy) {
        this.strategy = strategy;
    }

    @GetMapping("/health")
    public Health health() {
        return new Health("request2w1n-bot", 1);
    }

    @PostMapping("/choose")
    public BotDecision choose(@Valid @RequestBody BotChoiceRequest request) {
        return strategy.choose(request);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse invalidChoice(IllegalArgumentException error) {
        return new ErrorResponse("BAD_REQUEST", error.getMessage());
    }

    public record Health(String service, int protocol) {}

    public record ErrorResponse(String code, String message) {}
}
