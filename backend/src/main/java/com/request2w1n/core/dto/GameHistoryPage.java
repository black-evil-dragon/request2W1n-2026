package com.request2w1n.core.dto;

import com.request2w1n.core.models.enums.GameResult;
import com.request2w1n.core.models.enums.GameStatus;
import com.request2w1n.core.models.enums.PlayerColor;
import java.util.List;

public record GameHistoryPage(List<Entry> games, boolean hasNext) {
    public record Entry(Long id, int size, GameStatus status, GameResult winner, PlayerColor leftBy,
                        Long blackPlayerId, Long redPlayerId) {}
}
