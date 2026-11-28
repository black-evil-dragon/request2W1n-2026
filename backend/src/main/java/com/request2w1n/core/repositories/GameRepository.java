package com.request2w1n.core.repositories;


import com.request2w1n.core.models.Game;
import com.request2w1n.core.models.enums.GameStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GameRepository extends JpaRepository<Game, Long> {

    /**
     * Лобби: открытые ONLINE-игры.
     */
    List<Game> findByStatusOrderByCreatedAtDesc(GameStatus status);
}
