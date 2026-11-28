package com.request2w1n.core.services;

import com.request2w1n.core.dto.MoveRequest;
import com.request2w1n.core.dto.MoveRequest.Coordinate;
import com.request2w1n.core.dto.bot.BotChoiceRequest;
import com.request2w1n.core.dto.bot.BotOption;
import com.request2w1n.core.models.BoardState;
import com.request2w1n.core.models.BoardState.Coords;
import com.request2w1n.core.models.enums.BotDifficulty;
import com.request2w1n.core.models.enums.PlayerColor;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class BotMovePlanner {
    private static final int MAX_OPTIONS = 100;
    private static final int SEARCH_STEPS = 160;
    private static final int MAX_PATH = 18;

    private final PolygonValidationService validator;

    public BotMovePlanner(PolygonValidationService validator) {
        this.validator = validator;
    }

    public record Candidate(MoveRequest move, BotOption option) {}

    public List<Candidate> candidates(BoardState board, int size, PlayerColor color,
                                      BotDifficulty difficulty, long seed, List<Coords> treasures) {
        Map<Coords, PlayerColor> points = colors(board);
        List<Candidate> moves = new ArrayList<>();
        for (int y = 0; y <= size; y++) {
            for (int x = 0; x <= size; x++) {
                Coords point = new Coords(x, y);
                if (points.containsKey(point) || blocked(board, point)) continue;
                int friendly = count(points, point, color, 1);
                int enemy = count(points, point, color.opponent(), 1);
                double center = 1 - (Math.abs(x - size / 2.0) + Math.abs(y - size / 2.0)) / size;
                int future = count(points, point, color, 2);
                double threat = 0;
                if (difficulty == BotDifficulty.MAX && enemy >= 2) {
                    var attack = bestWall(board, size, points, point, color.opponent(), true, treasures);
                    if (attack != null) threat = attack.gain() + attack.removed();
                }
                moves.add(candidate(moves.size(), point, null, friendly, future, enemy, center, threat));
                if (friendly >= 2) {
                    var wall = bestWall(board, size, points, point, color, true, treasures);
                    if (wall != null) {
                        moves.add(candidate(moves.size(), point, wall, friendly, future, enemy, center, threat));
                    }
                }
            }
        }
        Set<Set<Coords>> seenWalls = new HashSet<>();
        for (BoardState.Point point : board.points()) {
            if (point.color() != color) continue;
            var wall = bestWall(board, size, points, new Coords(point.x(), point.y()), color, false, treasures);
            if (wall != null && seenWalls.add(Set.copyOf(wall.boundary()))) {
                moves.add(candidate(moves.size(), null, wall, 0, 0, 0, 0, 0));
            }
        }
        if (moves.size() <= MAX_OPTIONS) return moves;
        if (difficulty == BotDifficulty.EASY) {
            Collections.shuffle(moves, new Random(seed ^ 0x39da4ef7L));
        } else {
            moves.sort(Comparator.comparingDouble((Candidate c) ->
                    priority(c.option(), difficulty)).reversed());
        }
        return new ArrayList<>(moves.subList(0, MAX_OPTIONS));
    }

    public BotChoiceRequest request(List<Candidate> moves, BotDifficulty difficulty, long seed,
                                    double ownScore, double enemyScore) {
        return new BotChoiceRequest(seed, difficulty.name(), "move", ownScore, enemyScore,
                moves.stream().map(Candidate::option).toList());
    }

    Candidate wallOnly(BoardState board, int size, PlayerColor color, List<Coords> boundary, List<Coords> treasures) {
        var wall = scoreWall(board, size, color, boundary, treasures);
        return wall == null ? null : candidate(0, null, wall, 0, 0, 0, 0, 0);
    }

    private WallChoice scoreWall(BoardState board, int size, PlayerColor color, List<Coords> boundary,
                                 List<Coords> treasures) {
        double gain = PolygonGeometry.area(boundary);
        if (gain == 0) return null;
        var validation = validator.validateAndCapture(size, board.points(), board.walls(), boundary, color);
        if (!validation.valid()) return null;
        if (!treasures.isEmpty()) {
            var remaining = new ArrayList<>(board.walls());
            validation.capturedWalls().reversed().forEach(number -> remaining.remove(number - 1));
            remaining.add(new BoardState.Wall(color, validation.boundary()));
            double gained = TerritoryScoring.score(remaining, color, treasures)
                    - TerritoryScoring.score(board.walls(), color, treasures);
            double lost = TerritoryScoring.score(board.walls(), color.opponent(), treasures)
                    - TerritoryScoring.score(remaining, color.opponent(), treasures);
            return new WallChoice(validation.boundary(), Math.max(0, gained), Math.max(0, lost));
        }
        double removed = 0;
        for (int number : validation.capturedWalls()) {
            var wall = board.walls().get(number - 1);
            double area = PolygonGeometry.area(wall.boundary());
            if (wall.owner() == color) gain -= area;
            else removed += area;
        }
        return new WallChoice(validation.boundary(), Math.max(0, gain), removed);
    }

    static boolean blocked(BoardState board, Coords point) {
        return board.walls().stream()
                .anyMatch(w -> PolygonGeometry.strictlyInside(point.x(), point.y(), w.boundary()));
    }

    private double priority(BotOption option, BotDifficulty difficulty) {
        double score = option.gain() * 100 + option.removed() * 150
                + option.friendly() * 4 + option.centrality() * 2;
        return difficulty == BotDifficulty.MAX
                ? score + option.threat() * 90 + option.future() * 1.8
                        - option.enemy() * 0.8 - option.length() * 0.04
                : score;
    }

    private Candidate candidate(int index, Coords placed, WallChoice wall, int friendly,
                                int future, int enemy, double center, double threat) {
        var boundary = wall == null ? List.<Coordinate>of() : wall.boundary().stream()
                .map(p -> new Coordinate(p.x(), p.y())).toList();
        var move = new MoveRequest(placed == null ? null : placed.x(), placed == null ? null : placed.y(), boundary);
        return new Candidate(move, new BotOption("m" + index,
                wall == null ? 0 : wall.gain(), wall == null ? 0 : wall.removed(), threat,
                friendly, future, enemy, center, boundary.size()));
    }

    private record WallChoice(List<Coords> boundary, double gain, double removed) {
        double impact() {
            return gain + removed * 1.5;
        }
    }

    private WallChoice bestWall(BoardState board, int size, Map<Coords, PlayerColor> points,
                                Coords anchor, PlayerColor color, boolean place, List<Coords> treasures) {
        if (count(points, anchor, color, 1) < 2) return null;
        var positioned = place ? board.withPoint(new BoardState.Point(anchor.x(), anchor.y(), color)) : board;
        return new WallSearch(positioned, size, points, anchor, color, treasures).find();
    }

    private final class WallSearch {
        private final BoardState board;
        private final int size;
        private final Map<Coords, PlayerColor> points;
        private final Coords anchor;
        private final PlayerColor color;
        private final List<Coords> treasures;
        private final List<Coords> path = new ArrayList<>();
        private final Set<Coords> visited = new HashSet<>();
        private int remaining;
        private WallChoice best;
        private boolean reachedPathLimit;

        WallSearch(BoardState board, int size, Map<Coords, PlayerColor> points, Coords anchor, PlayerColor color,
                   List<Coords> treasures) {
            this.board = board;
            this.size = size;
            this.points = points;
            this.anchor = anchor;
            this.color = color;
            this.treasures = treasures;
        }

        WallChoice find() {
            path.add(anchor);
            visited.add(anchor);
            for (Coords first : neighbors(anchor)) {
                if (points.get(first) != color || !validEdge(anchor, first)) continue;
                remaining = SEARCH_STEPS / 8;
                explore(first);
                if (best == null && reachedPathLimit) findLongerCycles(first);
            }
            return best;
        }

        private void explore(Coords point) {
            if (remaining-- <= 0) return;
            path.add(point);
            visited.add(point);
            if (path.size() >= 3 && adjacent(point, anchor) && validEdge(point, anchor)) {
                evaluate();
            }
            if (path.size() == MAX_PATH) reachedPathLimit = true;
            if (path.size() < MAX_PATH) {
                for (Coords next : neighbors(point)) {
                    if (remaining <= 0) break;
                    if (points.get(next) == color && !visited.contains(next) && validEdge(point, next)) {
                        explore(next);
                    }
                }
            }
            visited.remove(point);
            path.removeLast();
        }

        private void findLongerCycles(Coords first) {
            Map<Coords, Coords> parent = new HashMap<>();
            Queue<Coords> queue = new ArrayDeque<>();
            parent.put(first, anchor);
            queue.add(first);
            while (!queue.isEmpty()) {
                Coords point = queue.remove();
                for (Coords next : neighbors(point)) {
                    if (next.equals(anchor) || parent.containsKey(next) || points.get(next) != color
                            || !validEdge(point, next)) continue;
                    parent.put(next, point);
                    queue.add(next);
                }
            }
            for (Coords end : neighbors(anchor)) {
                if (end.equals(first) || !parent.containsKey(end) || !validEdge(end, anchor)) continue;
                List<Coords> route = new ArrayList<>();
                for (Coords p = end; !p.equals(anchor); p = parent.get(p)) route.add(p);
                Collections.reverse(route);
                path.addAll(route);
                evaluate();
                path.subList(1, path.size()).clear();
            }
        }

        private boolean validEdge(Coords from, Coords to) {
            for (BoardState.Wall wall : board.walls()) {
                if (PolygonGeometry.entersPolygon(from, to, wall.boundary())) return false;
            }
            for (int i = 1; i < path.size(); i++) {
                if (PolygonGeometry.properIntersection(from, to, path.get(i - 1), path.get(i))) return false;
            }
            return true;
        }

        private void evaluate() {
            var option = scoreWall(board, size, color, path, treasures);
            if (option != null && (best == null || option.impact() > best.impact())) best = option;
        }
    }

    private static List<Coords> neighbors(Coords point) {
        List<Coords> neighbors = new ArrayList<>(8);
        for (int y = -1; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                if (x != 0 || y != 0) neighbors.add(new Coords(point.x() + x, point.y() + y));
            }
        }
        return neighbors;
    }

    private static boolean adjacent(Coords a, Coords b) {
        return Math.max(Math.abs(a.x() - b.x()), Math.abs(a.y() - b.y())) == 1;
    }

    private static int count(Map<Coords, PlayerColor> points, Coords point, PlayerColor color, int range) {
        int count = 0;
        for (int y = -range; y <= range; y++) {
            for (int x = -range; x <= range; x++) {
                if ((x != 0 || y != 0) && points.get(new Coords(point.x() + x, point.y() + y)) == color) count++;
            }
        }
        return count;
    }

    private static Map<Coords, PlayerColor> colors(BoardState board) {
        Map<Coords, PlayerColor> colors = new HashMap<>();
        board.points().forEach(p -> colors.put(new Coords(p.x(), p.y()), p.color()));
        return colors;
    }
}
