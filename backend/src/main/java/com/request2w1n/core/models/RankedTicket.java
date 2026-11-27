package com.request2w1n.core.models;

import com.request2w1n.core.models.enums.RankedTicketStatus;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ranked_ticket")
@Getter
@Setter
@NoArgsConstructor
public class RankedTicket {
    @Id
    @Column(name = "user_id")
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RankedTicketStatus status = RankedTicketStatus.IDLE;

    @Column(name = "room_id")
    private UUID roomId;

    @Column(name = "match_id")
    private UUID matchId;

    @Column(name = "queue_position", nullable = false)
    private long queuePosition;

    @Column(name = "queued_at")
    private Instant queuedAt;

    @Column(name = "seen_at")
    private Instant seenAt;

    @Column(name = "blocked_until")
    private Instant blockedUntil;

    @Column(name = "notice")
    private String notice;

    public RankedTicket(Long userId) {
        this.userId = userId;
    }
}
