package com.request2w1n.core.models;


import com.request2w1n.core.models.enums.BotDifficulty;
import com.request2w1n.core.models.enums.GameMode;
import com.request2w1n.core.models.enums.GameResult;
import com.request2w1n.core.models.enums.GameStatus;
import com.request2w1n.core.models.enums.PlayerColor;
import com.request2w1n.core.models.enums.TurnTime;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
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
    private Long id;

    // На случай, если два игрока сходят одновременно
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "size", nullable = false)
    private int size;

    @Enumerated(EnumType.STRING)
    @Column(name = "mode", nullable = false, length = 16)
    private GameMode mode;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private GameStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "black_player_id")
    private User blackPlayer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "red_player_id")
    private User redPlayer;

    @Enumerated(EnumType.STRING)
    @Column(name = "current_turn", nullable = false, length = 8)
    private PlayerColor currentTurn;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "board_state", nullable = false, columnDefinition = "jsonb")
    private BoardState boardState = BoardState.empty();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "treasures", nullable = false, columnDefinition = "jsonb")
    private List<BoardState.Coords> treasures = List.of();

    @Column(name = "black_score", nullable = false)
    private double blackScore;

    @Column(name = "red_score", nullable = false)
    private double redScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "winner", length = 8)
    private GameResult winner;

    @Enumerated(EnumType.STRING)
    @Column(name = "finish_offered_by", length = 8)
    private PlayerColor finishOfferedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "bot_difficulty", length = 8)
    private BotDifficulty botDifficulty;

    @Enumerated(EnumType.STRING)
    @Column(name = "black_bot_difficulty", length = 8)
    private BotDifficulty blackBotDifficulty;

    @Column(name = "extra_turn", nullable = false)
    private boolean extraTurn;

    @Enumerated(EnumType.STRING)
    @Column(name = "turn_time", nullable = false, length = 12)
    private TurnTime turnTime = TurnTime.UNLIMITED;

    @Column(name = "turn_deadline")
    private Instant turnDeadline;

    @Enumerated(EnumType.STRING)
    @Column(name = "left_by", length = 8)
    private PlayerColor leftBy;

    @Column(name = "black_rating_delta")
    private Integer blackRatingDelta;

    @Column(name = "red_rating_delta")
    private Integer redRatingDelta;

    @Column(name = "replay_enabled", nullable = false)
    private boolean replayEnabled;

    @Column(name = "turn_number", nullable = false)
    private int turnNumber;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
