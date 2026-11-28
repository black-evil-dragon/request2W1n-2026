package com.request2w1n.core.services;

import static com.request2w1n.core.models.enums.PlayerColor.*;
import static com.request2w1n.core.services.GameFixtures.coords;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.request2w1n.core.models.BoardState.Coords;
import com.request2w1n.core.models.BoardState.Wall;
import java.util.List;
import org.junit.jupiter.api.Test;

class TerritoryScoringTest {
    private final List<Coords> treasure = List.of(new Coords(0, 0));

    @Test
    void scoresWholeAndHalfCellsWithoutAddingTheOrdinaryAreaTwice() {
        var square = coords(0, 0, 1, 0, 1, 1, 0, 1);
        var triangle = coords(0, 0, 1, 0, 0, 1);
        assertEquals(5, TerritoryScoring.score(List.of(new Wall(RED, square)), RED, treasure));
        assertEquals(2, TerritoryScoring.score(List.of(new Wall(RED, triangle)), RED, treasure));
        assertEquals(1, TerritoryScoring.score(List.of(new Wall(RED, square)), RED, List.of(new Coords(1, 0))));
    }

    @Test
    void creditsBothSidesOfADiagonalToTheirOwners() {
        var upper = new Wall(RED, coords(0, 0, 1, 0, 0, 1));
        var lower = coords(1, 0, 1, 1, 0, 1);
        assertEquals(2, TerritoryScoring.score(List.of(upper, new Wall(BLACK, lower)), RED, treasure));
        assertEquals(2, TerritoryScoring.score(List.of(upper, new Wall(BLACK, lower)), BLACK, treasure));
        assertEquals(5, TerritoryScoring.score(List.of(upper, new Wall(RED, lower)), RED, treasure));
    }
}
