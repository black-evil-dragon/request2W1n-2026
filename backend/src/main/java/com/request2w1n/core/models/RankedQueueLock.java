package com.request2w1n.core.models;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;

/** Одна блокируемая строка сериализует очередь между экземплярами API. */
@Entity
@Table(name = "ranked_queue_lock")
@Getter
@NoArgsConstructor
public class RankedQueueLock {
    @Id private Integer id;

    @Column(name = "next_position", nullable = false)
    private long nextPosition;

    @Column(name = "front_position", nullable = false)
    private long frontPosition;

    @Column(nullable = false)
    private long revision;

    public long append() {
        return ++nextPosition;
    }

    public long prepend() {
        return --frontPosition;
    }

    public long nextRevision() {
        return ++revision;
    }
}
