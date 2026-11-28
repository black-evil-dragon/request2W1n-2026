package com.request2w1n.core.repositories;

import com.request2w1n.core.models.GameTurn;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GameTurnRepository extends JpaRepository<GameTurn, Long> {
    List<GameTurn> findByGameIdAndTurnNumberGreaterThanOrderByTurnNumber(
            Long gameId, int turnNumber, Pageable pageable);
}
