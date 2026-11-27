package com.request2w1n.core.models;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "player_rating")
@Getter
@NoArgsConstructor
public class PlayerRating {
    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false)
    private int rating = 1000;

    @Column(nullable = false)
    private int played;

    public PlayerRating(Long userId) {
        this.userId = userId;
    }

    public void record(int delta) {
        rating = Math.addExact(rating, delta);
        played = Math.addExact(played, 1);
    }
}
