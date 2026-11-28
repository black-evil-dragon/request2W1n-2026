package com.request2w1n.core.models.enums;

/**
 * Статус партии.
 */
public enum GameStatus {
    /** ONLINE-игра создана и ждёт второго игрока. */
    WAITING,
    /** Идёт игра. */
    IN_PROGRESS,
    /** Игра завершена; winner=null означает отмену ожидания до начала партии. */
    FINISHED
}
