package com.request2w1n.core.repositories;


import com.request2w1n.core.models.Game;
import com.request2w1n.core.models.enums.GameStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface GameRepository extends JpaRepository<Game, Long> {

    /**
     * Лобби: открытые ONLINE-игры.
     */
    List<Game> findByStatusOrderByCreatedAtDesc(GameStatus status);

    @Query("""
    SELECT g FROM Game g
    WHERE (g.blackPlayer.id = :userId OR g.redPlayer.id = :userId)
      AND g.status IN ('WAITING', 'IN_PROGRESS')
    ORDER BY g.createdAt DESC
    """)
    List<Game> findActiveByUserId(@Param("userId") Long userId);
}
