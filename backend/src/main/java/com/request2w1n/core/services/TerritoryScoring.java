package com.request2w1n.core.services;

import com.request2w1n.core.models.BoardState.Coords;
import com.request2w1n.core.models.BoardState.Wall;
import com.request2w1n.core.models.enums.PlayerColor;
import java.util.List;

final class TerritoryScoring {
    private TerritoryScoring() {}

    static double score(List<Wall> walls, PlayerColor color, List<Coords> treasures) {
        var owned = walls.stream().filter(wall -> wall.owner() == color).map(Wall::boundary).toList();
        double area = owned.stream().mapToDouble(PolygonGeometry::area).sum();
        for (Coords cell : treasures) {
            // Unit wall edges can only partition a cell along its diagonals.
            // Check one interior sample in each quarter to combine adjacent owned halves.
            int quarters = countQuarter(owned, cell.x() + .5, cell.y() + .25)
                    + countQuarter(owned, cell.x() + .75, cell.y() + .5)
                    + countQuarter(owned, cell.x() + .5, cell.y() + .75)
                    + countQuarter(owned, cell.x() + .25, cell.y() + .5);
            if (quarters == 4) area += 4;
            else if (quarters == 2) area += 1.5;
        }
        return area;
    }

    private static int countQuarter(List<List<Coords>> owned, double x, double y) {
        return owned.stream().anyMatch(boundary -> PolygonGeometry.strictlyInside(x, y, boundary)) ? 1 : 0;
    }
}
