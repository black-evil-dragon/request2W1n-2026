package com.request2w1n.core.repositories;


import com.request2w1n.core.models.Game;
import com.request2w1n.core.models.enums.GameStatus;
import com.request2w1n.core.models.enums.GameMode;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.Optional;

public interface GameRepository extends JpaRepository<Game, Long>, JpaSpecificationExecutor<Game> {

    /**
     * Лобби: открытые ONLINE-игры.
     */
    @EntityGraph(attributePaths = {"blackPlayer", "redPlayer"})
    List<Game> findByStatusAndModeOrderByCreatedAtDesc(GameStatus status, GameMode mode);

    @Override
    @EntityGraph(attributePaths = {"blackPlayer", "redPlayer"})
    Page<Game> findAll(Specification<Game> specification, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select game from Game game where game.id = :id")
    Optional<Game> findForUpdate(Long id);
}
