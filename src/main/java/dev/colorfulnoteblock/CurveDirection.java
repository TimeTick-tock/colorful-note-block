package dev.colorfulnoteblock;

import net.minecraft.util.math.Vec3d;

/**
 * Direction in which the parabola / curve bends or arches.
 */
public enum CurveDirection {
    UP(0, "正上方拱起 (默认)"),
    UP_LEFT(1, "左上方倾斜 45°"),
    UP_RIGHT(2, "右上方倾斜 45°"),
    LEFT(3, "水平向左侧弯"),
    RIGHT(4, "水平向右侧弯"),
    HIGH_ARC(5, "高抛拱弧 (1.8倍高)"),
    NORTH(6, "向北倾斜 (-Z)"),
    SOUTH(7, "向南倾斜 (+Z)"),
    EAST(8, "向东倾斜 (+X)"),
    WEST(9, "向西倾斜 (-X)");

    public static final CurveDirection[] VALUES = values();

    private final int index;
    private final String displayName;

    CurveDirection(int index, String displayName) {
        this.index = index;
        this.displayName = displayName;
    }

    public int index() {
        return index;
    }

    public String displayName() {
        return displayName;
    }

    public static CurveDirection byIndex(int idx) {
        if (idx < 0 || idx >= VALUES.length) {
            return UP;
        }
        return VALUES[idx];
    }

    /**
     * Computes the orthogonal basis vectors (primary arch vector U, secondary lateral vector V,
     * and height multiplier) for a trajectory from start to end.
     */
    public Basis computeBasis(Vec3d start, Vec3d end) {
        Vec3d delta = end.subtract(start);
        Vec3d horiz = new Vec3d(delta.x, 0, delta.z);
        Vec3d right;
        if (horiz.lengthSquared() > 1e-4) {
            Vec3d forward = horiz.normalize();
            right = new Vec3d(-forward.z, 0, forward.x);
        } else {
            right = new Vec3d(1, 0, 0);
        }
        Vec3d left = right.multiply(-1.0);
        Vec3d up = new Vec3d(0, 1, 0);

        return switch (this) {
            case UP -> new Basis(up, right, 1.0);
            case HIGH_ARC -> new Basis(up, right, 1.8);
            case UP_LEFT -> new Basis(up.add(left).normalize(), up.subtract(left).normalize(), 1.15);
            case UP_RIGHT -> new Basis(up.add(right).normalize(), up.subtract(right).normalize(), 1.15);
            case LEFT -> new Basis(left, up, 1.1);
            case RIGHT -> new Basis(right, up, 1.1);
            case NORTH -> new Basis(new Vec3d(0, 0.75, -0.66).normalize(), new Vec3d(1, 0, 0), 1.15);
            case SOUTH -> new Basis(new Vec3d(0, 0.75, 0.66).normalize(), new Vec3d(1, 0, 0), 1.15);
            case EAST -> new Basis(new Vec3d(0.66, 0.75, 0).normalize(), new Vec3d(0, 0, 1), 1.15);
            case WEST -> new Basis(new Vec3d(-0.66, 0.75, 0).normalize(), new Vec3d(0, 0, 1), 1.15);
        };
    }

    public record Basis(Vec3d primary, Vec3d secondary, double scale) {
    }
}
