package com.request2w1n.core.repositories;

import com.request2w1n.core.models.Game;
import com.request2w1n.core.models.enums.GameMode;
import com.request2w1n.core.models.enums.GameStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface GameRepository extends JpaRepository<Game, Long>, JpaSpecificationExecutor<Game> {

    /**
     * Лобби: открытые ONLINE-игры.
     */
    @EntityGraph(attributePaths = {"blackPlayer", "redPlayer"})
    List<Game> findByStatusAndModeOrderByCreatedAtDesc(GameStatus status, GameMode mode);

    @EntityGraph(attributePaths = {"blackPlayer", "redPlayer"})
    @Query("""
        SELECT g FROM Game g
        WHERE (g.blackPlayer.id = :userId OR g.redPlayer.id = :userId)
          AND g.status IN ('WAITING', 'IN_PROGRESS')
        ORDER BY g.createdAt DESC
        """)
    List<Game> findActiveByUserId(@Param("userId") Long userId);

    @Override
    @EntityGraph(attributePaths = {"blackPlayer", "redPlayer"})
    Page<Game> findAll(Specification<Game> specification, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select game from Game game where game.id = :id")
    Optional<Game> findForUpdate(Long id);
}