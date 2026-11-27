package com.request2w1n.core.models.enums;

/**
 * Цвет игрока: чей ход, чья стена, кто предложил завершить.
 */
public enum PlayerColor {
    BLACK,
    RED;

    public PlayerColor opponent() {
        return this == BLACK ? RED : BLACK;
    }
}
