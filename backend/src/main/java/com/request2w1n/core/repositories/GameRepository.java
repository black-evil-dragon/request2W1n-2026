package com.request2w1n.core.repositories;


import com.request2w1n.core.models.Game;
import com.request2w1n.core.models.enums.GameStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;
import java.util.Optional;

import java.util.List;

public interface GameRepository extends JpaRepository<Game, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select game from Game game where game.id = :id")
    Optional<Game> findForUpdate(Long id);

    /**
     * Лобби: открытые ONLINE-игры.
     */
    List<Game> findByStatusOrderByCreatedAtDesc(GameStatus status);
}
