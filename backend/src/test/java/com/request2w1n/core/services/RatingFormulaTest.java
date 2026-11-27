package com.request2w1n.core.services;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RatingFormulaTest {
    @Test
    void equalPlayersGain25() {
        assertEquals(25, RatingFormula.winnerGain(1000, 1000, 1, 1));
    }

    @Test
    void strongerOpponentMeansHigherReward() {
        assertTrue(
                RatingFormula.winnerGain(1000, 1400, 2, 1)
                        > RatingFormula.winnerGain(1000, 1000, 2, 1));
        assertTrue(
                RatingFormula.winnerGain(1000, 600, 2, 1)
                        < RatingFormula.winnerGain(1000, 1000, 2, 1));
    }

    @Test
    void largerFinalAreaIncreasesRewardWithoutRandomness() {
        int gain = RatingFormula.winnerGain(1000, 1100, 10, 1);
        assertEquals(gain, RatingFormula.winnerGain(1000, 1100, 10, 1));
        assertTrue(gain > RatingFormula.winnerGain(1000, 1100, 1, 10));
    }

    @Test
    void extremeRatingDifferencesStayWithin10To40() {
        for (int opponent :
                new int[] {Integer.MIN_VALUE, -100000, 0, 1000, 100000, Integer.MAX_VALUE}) {
            int delta = RatingFormula.winnerGain(1000, opponent, 100, 0);
            assertTrue(delta >= 10 && delta <= 40);
        }
    }
}
