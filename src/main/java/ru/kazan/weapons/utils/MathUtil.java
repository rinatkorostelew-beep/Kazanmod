package ru.kazan.weapons.utils;

import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

public final class MathUtil {
    private MathUtil() {}

    public static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    /** Ближайшая к точке p точка внутри/на поверхности bounding box. */
    public static Vector nearest(Vector p, BoundingBox bb) {
        return new Vector(
                clamp(p.getX(), bb.getMinX(), bb.getMaxX()),
                clamp(p.getY(), bb.getMinY(), bb.getMaxY()),
                clamp(p.getZ(), bb.getMinZ(), bb.getMaxZ()));
    }
}
