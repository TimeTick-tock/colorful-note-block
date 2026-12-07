package dev.colorfulnoteblock;

import net.minecraft.util.math.Vec3d;

/**
 * Trajectory curve styles between the current note block and the "next" note block.
 * Includes the user's drawn ① Parabola and ② Spiral, plus 5 extra decorative trajectories.
 * Automatically separates bidirectional (A <-> B) curves into two distinct lanes so they never overlap.
 */
public enum CurveType {
    PARABOLA(0, "① 抛物线 (经典拱弧)"),
    SPIRAL(1, "② 螺旋线 (单股盘旋)"),
    DOUBLE_HELIX(2, "③ 双螺旋星链 (双股交织)"),
    SINE_WAVE(3, "④ 正弦声波线 (波浪起伏)"),
    SIDE_BOOMERANG(4, "⑤ 侧旋回旋弧 (新月侧绕)"),
    ZIGZAG_SPARK(5, "⑥ 流星折线 (电弧跃迁)"),
    STAR_BRIDGE(6, "⑦ 星尘彩虹桥 (高拱落星)");

    public static final CurveType[] VALUES = values();

    private final int index;
    private final String displayName;

    CurveType(int index, String displayName) {
        this.index = index;
        this.displayName = displayName;
    }

    public int index() {
        return index;
    }

    public String displayName() {
        return displayName;
    }

    public static CurveType byIndex(int idx) {
        if (idx < 0 || idx >= VALUES.length) {
            return PARABOLA;
        }
        return VALUES[idx];
    }

    public int strandCount() {
        return this == DOUBLE_HELIX ? 2 : 1;
    }

    public Vec3d evaluate(Vec3d start, Vec3d end, CurveDirection direction, double t, int strand) {
        return evaluate(start, end, direction, t, strand, 0);
    }

    /**
     * Evaluates the 3D position along the curve at normalized time t in [0.0, 1.0].
     *
     * @param laneMode 0 = normal single link, 1 = bidirectional forward lane, 2 = bidirectional reverse lane
     */
    public Vec3d evaluate(Vec3d start, Vec3d end, CurveDirection direction, double t, int strand, int laneMode) {
        double clampedT = Math.clamp(t, 0.0, 1.0);
        CurveDirection.Basis basis = direction.computeBasis(start, end);
        Vec3d u = basis.primary();
        Vec3d v = basis.secondary();

        double dist = start.distanceTo(end);
        boolean selfLoop = dist < 0.25;
        double archHeight = (selfLoop ? 1.45 : Math.max(1.15, Math.min(6.0, dist * 0.45))) * basis.scale();

        double parabola = 4.0 * clampedT * (1.0 - clampedT);
        double envelope = Math.sin(Math.PI * clampedT);

        // If two blocks are mutually connected (laneMode 1 or 2), separate their height and right-hand lane
        // so both curves are clearly visible side-by-side instead of overlapping!
        Vec3d laneOffset = Vec3d.ZERO;
        if (!selfLoop && laneMode != 0) {
            double sideShift = 0.34 * parabola;
            double heightScale = (laneMode == 1) ? 1.18 : 0.84;
            archHeight *= heightScale;
            laneOffset = v.multiply(sideShift);
        }

        Vec3d base = start.lerp(end, clampedT).add(laneOffset);

        return switch (this) {
            case PARABOLA -> base.add(u.multiply(parabola * archHeight));

            case SPIRAL -> {
                double turns = selfLoop ? 2.5 : Math.max(2.5, Math.min(6.0, dist * 0.9));
                double angle = 2.0 * Math.PI * turns * clampedT;
                double radius = Math.min(0.85, archHeight * 0.42) * envelope;
                Vec3d centerArch = base.add(u.multiply(parabola * archHeight * 0.55));
                yield centerArch
                        .add(u.multiply(Math.cos(angle) * radius))
                        .add(v.multiply(Math.sin(angle) * radius));
            }

            case DOUBLE_HELIX -> {
                double turns = selfLoop ? 2.5 : Math.max(2.5, Math.min(5.5, dist * 0.85));
                double phase = (strand == 1) ? Math.PI : 0.0;
                double angle = 2.0 * Math.PI * turns * clampedT + phase;
                double radius = Math.min(0.75, archHeight * 0.38) * envelope;
                Vec3d centerArch = base.add(u.multiply(parabola * archHeight * 0.6));
                yield centerArch
                        .add(u.multiply(Math.cos(angle) * radius))
                        .add(v.multiply(Math.sin(angle) * radius));
            }

            case SINE_WAVE -> {
                double waves = selfLoop ? 2.0 : Math.max(2.5, Math.min(5.5, dist * 0.85));
                double waveVal = Math.sin(2.0 * Math.PI * waves * clampedT);
                double amp = Math.min(1.1, archHeight * 0.55) * envelope;
                Vec3d centerArch = base.add(u.multiply(parabola * archHeight * 0.45));
                yield centerArch.add(u.multiply(waveVal * amp));
            }

            case SIDE_BOOMERANG -> {
                double sideSweep = Math.sin(Math.PI * clampedT) * archHeight * 0.95;
                double lift = parabola * archHeight * 0.45;
                yield base.add(v.multiply(sideSweep)).add(u.multiply(lift));
            }

            case ZIGZAG_SPARK -> {
                double segments = 6.0;
                double s = clampedT * segments;
                int segIdx = (int) Math.floor(s);
                double frac = s - segIdx;
                double tri = ((segIdx & 1) == 0) ? (2.0 * frac - 1.0) : (1.0 - 2.0 * frac);
                double amp = Math.min(0.75, archHeight * 0.36) * envelope;
                Vec3d centerArch = base.add(u.multiply(parabola * archHeight * 0.65));
                yield centerArch.add(v.multiply(tri * amp)).add(u.multiply(Math.abs(tri) * amp * 0.35));
            }

            case STAR_BRIDGE -> {
                double bridgeHeight = archHeight * 1.35;
                yield base.add(u.multiply(parabola * bridgeHeight));
            }
        };
    }
}
