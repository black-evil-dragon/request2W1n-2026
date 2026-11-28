package com.request2w1n.core.models;

import com.request2w1n.core.models.enums.PlayerColor;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "game_turns")
@Getter
@NoArgsConstructor
public class GameTurn {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long gameId;
    private int turnNumber;
    @Enumerated(EnumType.STRING)
    private PlayerColor actor;
    @Enumerated(EnumType.STRING)
    private PlayerColor nextTurn;
    private Double wallArea;
    private double blackScore;
    private double redScore;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "board_state", columnDefinition = "jsonb")
    private BoardState board;

    public GameTurn(Game game, PlayerColor actor, Double wallArea) {
        gameId = game.getId();
        turnNumber = game.getTurnNumber();
        this.actor = actor;
        nextTurn = game.getCurrentTurn();
        this.wallArea = wallArea;
        blackScore = game.getBlackScore();
        redScore = game.getRedScore();
        board = game.getBoardState();
    }
}
