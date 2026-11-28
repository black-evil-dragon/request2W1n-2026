package com.request2w1n.core.dto.bot;

import com.request2w1n.core.dto.GameStateResponse;
import com.request2w1n.core.dto.MoveRequest;

public record BotTurnResponse(GameStateResponse game, MoveRequest move, BotOption features) {}
