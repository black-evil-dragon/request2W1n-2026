package com.request2w1n.core.services;

import com.request2w1n.core.models.enums.GameStatus;
import com.request2w1n.core.repositories.GameRepository;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class GameClockScheduler {
    private final GameRepository games;
    private final GameService service;

    @Scheduled(fixedDelay = 300)
    public void expireDueTurns() {
        for (Long id : games.findDueTurns(GameStatus.IN_PROGRESS, Instant.now(), PageRequest.of(0, 64))) {
            try {
                service.expireTurn(id);
            } catch (RuntimeException error) {
                log.warn("Не удалось передать ход по таймеру партии {}", id, error);
            }
        }
    }
}
