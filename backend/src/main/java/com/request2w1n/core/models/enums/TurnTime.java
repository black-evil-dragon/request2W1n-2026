package com.request2w1n.core.models.enums;

public enum TurnTime {
    UNLIMITED(0), FAST(10), STANDARD(30), LONG(60);

    private final int seconds;

    TurnTime(int seconds) {
        this.seconds = seconds;
    }

    public int seconds() {
        return seconds;
    }
}
