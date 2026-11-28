package com.request2w1n.core.dto;

import com.request2w1n.core.models.BoardState;
import com.request2w1n.core.models.GameTurn;
import com.request2w1n.core.models.enums.PlayerColor;
import java.util.List;

public record GameReplayPage(int totalTurns, List<Frame> frames) {
    public record Frame(int number, PlayerColor actor, PlayerColor nextTurn,
                        Double wallArea, double blackScore, double redScore, BoardState board) {
        public static Frame from(GameTurn turn) {
            return new Frame(turn.getTurnNumber(), turn.getActor(), turn.getNextTurn(),
                    turn.getWallArea(), turn.getBlackScore(), turn.getRedScore(), turn.getBoard());
        }
    }
}
