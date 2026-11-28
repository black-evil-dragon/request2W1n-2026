package com.request2w1n.core.services;

import com.request2w1n.core.models.BoardState.Coords;

import java.util.List;

/** Общая геометрия проверки, захвата и подсчёта. Граница не является внутренностью. */
public final class PolygonGeometry {
    private static final double EPSILON = 1e-9;

    private PolygonGeometry() {}

    public static List<Coords> normalize(List<Coords> boundary) {
        if (boundary.size() > 1 && boundary.getFirst().equals(boundary.getLast()))
            return List.copyOf(boundary.subList(0, boundary.size() - 1));
        return List.copyOf(boundary);
    }

    public static boolean onBoundary(double x, double y, List<Coords> boundary) {
        for (int i = 0; i < boundary.size(); i++) {
            Coords a = boundary.get(i), b = boundary.get((i + 1) % boundary.size());
            double cross = (x - a.x()) * (b.y() - a.y()) - (y - a.y()) * (b.x() - a.x());
            if (Math.abs(cross) < EPSILON
                    && x >= Math.min(a.x(), b.x())
                    && x <= Math.max(a.x(), b.x())
                    && y >= Math.min(a.y(), b.y())
                    && y <= Math.max(a.y(), b.y())) return true;
        }
        return false;
    }

    public static boolean strictlyInside(double x, double y, List<Coords> boundary) {
        if (onBoundary(x, y, boundary)) return false;
        boolean inside = false;
        for (int i = 0, j = boundary.size() - 1; i < boundary.size(); j = i++) {
            Coords a = boundary.get(i), b = boundary.get(j);
            if ((a.y() > y) != (b.y() > y)
                    && x < (double) (b.x() - a.x()) * (y - a.y()) / (b.y() - a.y()) + a.x())
                inside = !inside;
        }
        return inside;
    }

    public static boolean properIntersection(Coords a, Coords b, Coords c, Coords d) {
        long one = cross(a, b, c),
                two = cross(a, b, d),
                three = cross(c, d, a),
                four = cross(c, d, b);
        return one != 0
                && two != 0
                && three != 0
                && four != 0
                && Long.signum(one) != Long.signum(two)
                && Long.signum(three) != Long.signum(four);
    }

    private static long cross(Coords a, Coords b, Coords c) {
        return (long) (b.x() - a.x()) * (c.y() - a.y()) - (long) (b.y() - a.y()) * (c.x() - a.x());
    }

    /** Для соседних узлов: учитывает внутренность ребра и пересечение диагоналей. */
    public static boolean entersPolygon(Coords a, Coords b, List<Coords> boundary) {
        if (strictlyInside(a.x(), a.y(), boundary)
                || strictlyInside(b.x(), b.y(), boundary)
                || strictlyInside((a.x() + b.x()) / 2.0, (a.y() + b.y()) / 2.0, boundary))
            return true;
        for (int i = 0; i < boundary.size(); i++)
            if (properIntersection(a, b, boundary.get(i), boundary.get((i + 1) % boundary.size())))
                return true;
        return false;
    }

    public static double area(List<Coords> boundary) {
        long twiceArea = 0;
        for (int i = 0; i < boundary.size(); i++) {
            Coords a = boundary.get(i), b = boundary.get((i + 1) % boundary.size());
            twiceArea += (long) a.x() * b.y() - (long) b.x() * a.y();
        }
        return Math.abs(twiceArea) / 2.0;
    }
}
