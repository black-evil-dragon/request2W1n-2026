package com.request2w1n.core.models;


import com.request2w1n.core.models.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Партия игры «Точки».
 */
@Entity
@Table(name = "games")
@NoArgsConstructor
@Getter
@Setter
public class Game {

    @Id
    @Column(name = "id")
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "game_seq")
    @SequenceGenerator(name = "game_seq", sequenceName = "game_id_seq", allocationSize = 1)
    @Getter
    @Setter
    private Long id;

    // На случай, если два игрока сходят одновременно
    @Version
    @Getter
    @Setter
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "size", nullable = false)
    @Getter
    @Setter
    private int size;

    @Enumerated(EnumType.STRING)
    @Column(name = "mode", nullable = false, length = 16)
    @Getter
    @Setter
    private GameMode mode;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    @Getter
    @Setter
    private GameStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "black_player_id")
    @Getter
    @Setter
    private User blackPlayer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "red_player_id")
    @Getter
    @Setter
    private User redPlayer;

    @Enumerated(EnumType.STRING)
    @Column(name = "current_turn", nullable = false, length = 8)
    @Getter
    @Setter
    private PlayerColor currentTurn;

    @Column(name = "extra_turn_used", nullable = false)
    private boolean extraTurnUsed = false;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "board_state", nullable = false, columnDefinition = "jsonb")
    @Getter
    @Setter
    private BoardState boardState = BoardState.empty();

    @Column(name = "black_score", nullable = false)
    @Getter
    @Setter
    private double blackScore;

    @Column(name = "red_score", nullable = false)
    @Getter
    @Setter
    private double redScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "winner", length = 8)
    @Getter
    @Setter
    private GameResult winner;

    @Enumerated(EnumType.STRING)
    @Column(name = "finish_offered_by", length = 8)
    @Getter
    @Setter
    private PlayerColor finishOfferedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    @Getter
    @Setter
    private LocalDateTime createdAt;

    @Column(name = "first_player", nullable = false)
    private FirstPlayer firstPlayer;

    @Column(name = "bonus_points_count", nullable = false)
    private int bonusPointCount;

    @Column(name = "bonus_points", nullable = false)
    private List<BoardState.BonusPoint> bonusPoints;

    public List<BoardState.BonusPoint> getBonusPoints() {
        return bonusPoints;
    }

    public void setBonusPoints(List<BoardState.BonusPoint> bonusPoints) {
        this.bonusPoints = bonusPoints;
    }
}
