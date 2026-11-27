package com.request2w1n.core.services;

/** Результат, разница стартовых рейтингов и доля территории; без случайных поправок. */
public final class RatingFormula {
    private RatingFormula() {}

    public static int winnerGain(
            int winnerRating, int loserRating, double winnerArea, double loserArea) {
        double difference = Math.clamp(((double) loserRating - winnerRating) / 400.0, -20, 20);
        double expected = 1.0 / (1.0 + Math.pow(10, difference));
        double performance = (winnerArea + 1) / (winnerArea + loserArea + 2);
        return Math.clamp((int) Math.round(10 + 26 * (1 - expected) + 4 * performance), 10, 40);
    }
}
