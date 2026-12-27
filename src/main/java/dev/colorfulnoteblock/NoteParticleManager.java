package dev.colorfulnoteblock;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Manages client-side flying curve particle trajectories (24 types, density 1..20, speed 1..20),
 * 1-second glowing concentric landing ripples (plus 3D firework bloom bursts),
 * and Musical Staff note pulses (for any note block playing along or under a Stone-Sword staff path).
 */
public final class NoteParticleManager {
    public static final int RIPPLE_DURATION_MS = 1000;
    public static final int STAFF_NOTE_DURATION_MS = 1800;

    private static final List<ActiveFlight> ACTIVE_FLIGHTS = new CopyOnWriteArrayList<>();
    private static final List<LandingRipple> LANDING_RIPPLES = new CopyOnWriteArrayList<>();
    private static final Map<BlockPos, StaffNotePulse> STAFF_NOTE_PULSES = new ConcurrentHashMap<>();

    public static final class ActiveFlight {
        public final BlockPos sourcePos;
        public final BlockPos targetPos;
        public final Vec3d startVec;
        public final Vec3d endVec;
        public final RainbowColor color;
        public final CurveType curveType;
        public final CurveDirection curveDirection;
        public final NoteParticleType particleType;
        public final int particleDensity;
        public final int particleSpeed;
        public final int laneMode;
        public final long startTimeMs;
        public final int durationMs;
        public final boolean previewOnly;
        public double lastSpawnedProgress = 0.0;
        public int tickCounter = 0;

        public ActiveFlight(
                BlockPos sourcePos,
                BlockPos targetPos,
                RainbowColor color,
                CurveType curveType,
                CurveDirection curveDirection,
                NoteParticleType particleType,
                int particleDensity,
                int particleSpeed,
                int laneMode,
                long startTimeMs,
                int durationMs,
                boolean previewOnly
        ) {
            this.sourcePos = sourcePos.toImmutable();
            this.targetPos = targetPos.toImmutable();
            this.startVec = new Vec3d(sourcePos.getX() + 0.5, sourcePos.getY() + 1.05, sourcePos.getZ() + 0.5);
            this.endVec = new Vec3d(targetPos.getX() + 0.5, targetPos.getY() + 1.05, targetPos.getZ() + 0.5);
            this.color = color;
            this.curveType = curveType;
            this.curveDirection = curveDirection;
            this.particleType = particleType != null ? particleType : NoteParticleType.STARLIGHT_COMET;
            this.particleDensity = NoteParticleType.clampDensity(particleDensity);
            this.particleSpeed = NoteParticleType.clampSpeed(particleSpeed);
            this.laneMode = laneMode;
            this.startTimeMs = startTimeMs;
            this.durationMs = Math.max(55, durationMs);
            this.previewOnly = previewOnly;
        }

        public double progress(long nowMs) {
            return Math.clamp((double) (nowMs - startTimeMs) / (double) durationMs, 0.0, 1.0);
        }

        public boolean isFinished(long nowMs) {
            return nowMs >= startTimeMs + durationMs;
        }
    }

    public record LandingRipple(
            BlockPos targetPos,
            Vec3d centerTop,
            RainbowColor color,
            NoteParticleType particleType,
            int particleDensity,
            long startTimeMs,
            int durationMs
    ) {
        public double progress(long nowMs) {
            return Math.clamp((double) (nowMs - startTimeMs) / (double) durationMs, 0.0, 1.0);
        }

        public boolean isFinished(long nowMs) {
            return nowMs >= startTimeMs + durationMs;
        }
    }

    public record StaffNotePulse(
            BlockPos pos,
            int midiNote,
            RainbowColor color,
            long startTimeMs,
            int durationMs
    ) {
        public float progress(long nowMs) {
            if (durationMs <= 0) return 1.0f;
            return Math.clamp((float) (nowMs - startTimeMs) / (float) durationMs, 0.0f, 1.0f);
        }

        public boolean isFinished(long nowMs) {
            return nowMs >= startTimeMs + durationMs;
        }
    }

    private NoteParticleManager() {
    }

    public static List<ActiveFlight> activeFlights() {
        return ACTIVE_FLIGHTS;
    }

    public static List<LandingRipple> landingRipples() {
        return LANDING_RIPPLES;
    }

    public static Map<BlockPos, StaffNotePulse> staffNotePulses() {
        return STAFF_NOTE_PULSES;
    }

    public static StaffNotePulse getActiveStaffPulse(BlockPos pos, long nowMs) {
        StaffNotePulse pulse = STAFF_NOTE_PULSES.get(pos);
        if (pulse == null) {
            return null;
        }
        if (pulse.isFinished(nowMs)) {
            STAFF_NOTE_PULSES.remove(pos, pulse);
            return null;
        }
        return pulse;
    }

    public static void launchNoteParticle(BlockPos pos, NoteBlockData data, int midiNote) {
        long now = System.currentTimeMillis();
        BlockPos immPos = pos.toImmutable();

        if (NoteBlockStateManager.isStaffEnabled() && data.staffMode()) {
            STAFF_NOTE_PULSES.put(immPos, new StaffNotePulse(
                    immPos,
                    midiNote,
                    data.glowColor(),
                    now,
                    STAFF_NOTE_DURATION_MS
            ));
        }

        if (!NoteBlockStateManager.isParticleEnabled()) {
            return;
        }
        List<BlockPos> targets = data.nextPositions();
        int speed = data.particleSpeed();

        if (targets.isEmpty()) {
            int selfFlightMs = NoteParticleType.computeFlightDurationMs(speed, 2.0);
            ACTIVE_FLIGHTS.add(new ActiveFlight(
                    immPos,
                    immPos,
                    data.glowColor(),
                    data.curveType(),
                    data.curveDirection(),
                    data.particleType(),
                    data.particleDensity(),
                    speed,
                    0,
                    now,
                    selfFlightMs,
                    false
            ));
            return;
        }

        for (BlockPos dst : targets) {
            double dist = Math.sqrt(pos.getSquaredDistance(dst));
            int flightMs = NoteParticleType.computeFlightDurationMs(speed, dist);
            int laneMode = NoteBlockStateManager.getLaneMode(pos, dst);
            ACTIVE_FLIGHTS.add(new ActiveFlight(
                    immPos,
                    dst,
                    data.glowColor(),
                    data.curveType(),
                    data.curveDirection(),
                    data.particleType(),
                    data.particleDensity(),
                    speed,
                    laneMode,
                    now,
                    flightMs,
                    false
            ));
        }
    }

    public static void launchLinkPreview(BlockPos from, BlockPos to, NoteBlockData data) {
        long now = System.currentTimeMillis();
        double dist = Math.sqrt(from.getSquaredDistance(to));
        int flightMs = NoteParticleType.computeFlightDurationMs(data.particleSpeed(), dist);
        int laneMode = NoteBlockStateManager.getLaneMode(from, to);
        ACTIVE_FLIGHTS.add(new ActiveFlight(
                from,
                to,
                data.glowColor(),
                data.curveType(),
                data.curveDirection(),
                data.particleType(),
                data.particleDensity(),
                data.particleSpeed(),
                laneMode,
                now,
                flightMs,
                true
        ));
    }

    public static void spawnStaffNoteSparkle(ClientWorld world, Vec3d staffNotePos, RainbowColor color) {
        if (world == null || staffNotePos == null) return;
        world.addImportantParticleClient(
                new DustParticleEffect(0xFFFFFF, 0.72f),
                true,
                staffNotePos.x, staffNotePos.y + 0.03, staffNotePos.z,
                0.0, 0.004, 0.0
        );
        world.addImportantParticleClient(
                new DustParticleEffect(color.rgb(), 0.85f),
                true,
                staffNotePos.x, staffNotePos.y + 0.02, staffNotePos.z,
                0.0, 0.003, 0.0
        );
    }

    public static void tickClient(ClientWorld world) {
        if (world == null) {
            return;
        }
        long now = System.currentTimeMillis();

        for (Map.Entry<BlockPos, NoteBlockStateManager.ActiveGlow> entry : NoteBlockStateManager.activeGlows().entrySet()) {
            NoteBlockStateManager.ActiveGlow glow = entry.getValue();
            if (glow.isExpired(now)) {
                NoteBlockStateManager.activeGlows().remove(entry.getKey(), glow);
            }
        }

        for (Map.Entry<BlockPos, StaffNotePulse> entry : STAFF_NOTE_PULSES.entrySet()) {
            if (entry.getValue().isFinished(now)) {
                STAFF_NOTE_PULSES.remove(entry.getKey(), entry.getValue());
            }
        }

        if (!NoteBlockStateManager.isParticleEnabled()) {
            ACTIVE_FLIGHTS.clear();
            LANDING_RIPPLES.clear();
            return;
        }

        for (Iterator<ActiveFlight> it = ACTIVE_FLIGHTS.iterator(); it.hasNext(); ) {
            ActiveFlight flight = it.next();
            double prevT = flight.lastSpawnedProgress;
            double nowT = flight.progress(now);
            flight.lastSpawnedProgress = nowT;
            flight.tickCounter++;

            spawnInterpolatedFlightParticles(world, flight, prevT, nowT);

            if (flight.isFinished(now)) {
                ACTIVE_FLIGHTS.remove(flight);
                Vec3d landingCenter = new Vec3d(
                        flight.targetPos.getX() + 0.5,
                        flight.targetPos.getY() + 1.02,
                        flight.targetPos.getZ() + 0.5
                );
                LandingRipple ripple = new LandingRipple(
                        flight.targetPos,
                        landingCenter,
                        flight.color,
                        flight.particleType,
                        flight.particleDensity,
                        now,
                        RIPPLE_DURATION_MS
                );
                LANDING_RIPPLES.add(ripple);
                spawnInitialLandingBurst(world, ripple);
            }
        }

        for (LandingRipple ripple : LANDING_RIPPLES) {
            if (ripple.isFinished(now)) {
                LANDING_RIPPLES.remove(ripple);
                continue;
            }
            double p = ripple.progress(now);
            spawnRippleRingParticles(world, ripple, p);
        }
    }

    private static void spawnInterpolatedFlightParticles(
            ClientWorld world,
            ActiveFlight flight,
            double prevT,
            double nowT
    ) {
        int strands = flight.curveType.strandCount();
        int density = flight.particleDensity;
        int samples = Math.max(1, (int) Math.round(density * 0.7));
        double span = Math.max(0.005, nowT - prevT);

        for (int i = 0; i < samples; i++) {
            double frac = (samples == 1) ? 1.0 : (double) (i + 1) / (double) samples;
            double sampleT = Math.clamp(prevT + span * frac, 0.0, 1.0);
            boolean brightBlink = ((flight.tickCounter + i) % 2 == 0);

            for (int s = 0; s < strands; s++) {
                Vec3d pos = flight.curveType.evaluate(
                        flight.startVec,
                        flight.endVec,
                        flight.curveDirection,
                        sampleT,
                        s,
                        flight.laneMode
                );
                flight.particleType.spawnAt(world, pos.x, pos.y, pos.z, flight.color, brightBlink);
            }
        }
    }

    private static void spawnInitialLandingBurst(ClientWorld world, LandingRipple ripple) {
        Vec3d c = ripple.centerTop();
        int burstCount = Math.clamp(ripple.particleDensity() / 2, 2, 12);
        for (int i = 0; i < burstCount; i++) {
            ripple.particleType().spawnAt(world, c.x, c.y + 0.25, c.z, ripple.color(), i % 2 == 0);
        }
        if (ripple.particleType() == NoteParticleType.GRAND_FIREWORK) {
            world.addImportantParticleClient(ParticleTypes.FIREWORK, true, c.x, c.y + 0.45, c.z, 0.0, 0.08, 0.0);
        }
    }

    private static void spawnRippleRingParticles(ClientWorld world, LandingRipple ripple, double progress) {
        double radius = 0.08 + progress * 0.48;
        float scale = (float) (0.85 * (1.0 - progress * 0.65));
        DustParticleEffect dust = new DustParticleEffect(ripple.color().rgb(), Math.max(0.25f, scale));
        Vec3d c = ripple.centerTop();
        int points = Math.clamp(ripple.particleDensity() + 2, 4, 24);
        double angleOffset = progress * Math.PI * 2.0;
        for (int i = 0; i < points; i++) {
            double angle = angleOffset + (2.0 * Math.PI * i) / points;
            double px = c.x + Math.cos(angle) * radius;
            double pz = c.z + Math.sin(angle) * radius;
            world.addImportantParticleClient(dust, true, px, c.y, pz, 0.0, 0.002, 0.0);
            if (i % 4 == 0 && progress < 0.65) {
                ripple.particleType().spawnAt(world, px, c.y + 0.02, pz, ripple.color(), false);
            }
        }
    }
}
