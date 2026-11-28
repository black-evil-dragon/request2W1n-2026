package com.request2w1n.core.dto.bot;

import com.request2w1n.core.dto.GameStateResponse;

public record BotDemoResponse(GameStateResponse before, BotTurnResponse turn) {}
