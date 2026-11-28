package com.request2w1n.core.repositories;


import com.request2w1n.core.models.Game;
import com.request2w1n.core.dto.GameHistoryPage;
import com.request2w1n.core.models.enums.GameStatus;
import com.request2w1n.core.models.enums.GameMode;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.Optional;
import java.time.Instant;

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

    @Query("""
            select game.id from Game game
            where game.status = :status and game.turnDeadline <= :now
            order by game.turnDeadline, game.id
            """)
    List<Long> findDueTurns(GameStatus status, Instant now, Pageable page);

    @Query(value = """
            select new com.request2w1n.core.dto.GameHistoryPage$Entry(
                game.id, game.size, game.status, game.winner, game.leftBy, black.id, red.id,
                black.email, red.email, game.createdAt, game.mode,
                case when black.id = :userId then game.blackRatingDelta else game.redRatingDelta end)
            from Game game left join game.blackPlayer black left join game.redPlayer red
            where black.id = :userId or red.id = :userId
            order by game.createdAt desc, game.id desc
            """,
            countQuery = """
            select count(game) from Game game left join game.blackPlayer black left join game.redPlayer red
            where black.id = :userId or red.id = :userId
            """)
    Page<GameHistoryPage.Entry> findHistory(Long userId, Pageable page);
}
