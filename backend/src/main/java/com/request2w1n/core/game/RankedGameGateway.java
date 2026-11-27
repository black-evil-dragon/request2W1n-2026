package com.request2w1n.core.game;

import java.util.UUID;

/**
 * Реализуется модулем игры как Spring bean. Методы идемпотентны по roomId и участвуют в транзакции
 * вызывающего сервиса. Часы запускаются только в start().
 */
public interface RankedGameGateway {
    void reserve(UUID roomId, Long ownerId);

    void start(RankedGameStart match);

    void discard(UUID roomId);
}
