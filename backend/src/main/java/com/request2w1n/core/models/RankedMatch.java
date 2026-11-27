package com.request2w1n.core.models;

import com.request2w1n.core.game.RankedGameResult.FinishReason;
import com.request2w1n.core.models.enums.RankedMatchStatus;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ranked_match")
@Getter
@Setter
@NoArgsConstructor
public class RankedMatch {
    @Id private UUID id;

    @Column(name = "room_id", nullable = false, unique = true)
    private UUID roomId;

    @Column(name = "first_player_id", nullable = false)
    private Long firstPlayerId;

    @Column(name = "second_player_id", nullable = false)
    private Long secondPlayerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RankedMatchStatus status;

    @Column(name = "first_accepted", nullable = false)
    private boolean firstAccepted;

    @Column(name = "second_accepted", nullable = false)
    private boolean secondAccepted;

    @Column(name = "deadline", nullable = false)
    private Instant deadline;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "first_rating")
    private Integer firstRating;

    @Column(name = "second_rating")
    private Integer secondRating;

    @Column(name = "winner_id")
    private Long winnerId;

    @Column(name = "abandoned_by")
    private Long abandonedBy;

    @Column(name = "first_area")
    private Double firstArea;

    @Column(name = "second_area")
    private Double secondArea;

    @Column(name = "first_delta")
    private Integer firstDelta;

    @Column(name = "second_delta")
    private Integer secondDelta;

    @Enumerated(EnumType.STRING)
    @Column(name = "finish_reason")
    private FinishReason finishReason;

    @Column(name = "finished_at")
    private Instant finishedAt;

    public boolean contains(Long userId) {
        return firstPlayerId.equals(userId) || secondPlayerId.equals(userId);
    }
}
