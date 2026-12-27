package dev.colorfulnoteblock;

import net.minecraft.block.BlockState;
import net.minecraft.block.NoteBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Renders:
 * 1. Shader-compatible Soft Neon Emissive Glow (using RenderLayers.beaconBeam + pure white texture so
 *    Iris / MakeUp / BSL / Complementary shaders render fullbright pure RGB via gbuffers_beaconbeam
 *    without warm-yellow candle light tinting or night darkening!) + 4 side-face glowing pitch emblems.
 * 2. Top-face musical note icon (♪) + real-time Instrument & Pitch text.
 * 3. Wooden Sword (particle trajectory) & Stone Sword (musical staff) link guides.
 * 4. 3D Curved Particle Musical Staff along Stone-Sword connected chains + auto-projected intermediate notes.
 * 5. 3D Particles (Starlight Comet + ☆, 3D Spherical Fireworks, Star Bead Chain, Electric Arc) & Ripples.
 *
 * IMPORTANT: VertexConsumerProvider.Immediate only keeps one non-sequenced RenderLayer active at a time.
 * Never hold two VertexConsumers simultaneously or across textRenderer.draw().
 */
public final class NoteBlockWorldRenderer {
    private static final int FULL_BRIGHT_LIGHT = 0xF000F0;
    private static final Identifier WHITE_TEXTURE = Identifier.of(SampledNotesMod.MOD_ID, "textures/misc/white.png");

    // Treble Clef diatonic index of E4 (MIDI 64): octave 4 * 7 + E(2) = 30
    private static final int E4_DIATONIC_INDEX = 30;
    private static final int[] MIDI_SEMITONE_TO_DIATONIC = {0, 0, 1, 1, 2, 3, 3, 4, 4, 5, 5, 6};
    private static final boolean[] MIDI_SEMITONE_IS_SHARP = {false, true, false, true, false, false, true, false, true, false, true, false};

    private static final Vec3d[] FIREWORK_SPHERE_DIRS = buildFibonacciSphere(32);

    private NoteBlockWorldRenderer() {
    }

    private static RenderLayer glowQuadLayer() {
        return RenderLayers.beaconBeam(WHITE_TEXTURE, true);
    }

    private static void emitGlowVertex(
            VertexConsumer vc,
            MatrixStack.Entry entry,
            float x, float y, float z,
            int argb,
            float nx, float ny, float nz
    ) {
        vc.vertex(entry, x, y, z)
                .color(argb)
                .texture(0.5f, 0.5f)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(FULL_BRIGHT_LIGHT)
                .normal(entry, nx, ny, nz);
    }

    private static void emitGlowQuadDoubleSided(
            VertexConsumer vc,
            MatrixStack.Entry entry,
            float ax, float ay, float az, int cA,
            float bx, float by, float bz, int cB,
            float cx, float cy, float cz, int cC,
            float dx, float dy, float dz, int cD
    ) {
        float ux = bx - ax, uy = by - ay, uz = bz - az;
        float vx = dx - ax, vy = dy - ay, vz = dz - az;
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        float lenSq = nx * nx + ny * ny + nz * nz;
        if (lenSq > 1e-8f) {
            float invLen = (float) (1.0 / Math.sqrt(lenSq));
            nx *= invLen;
            ny *= invLen;
            nz *= invLen;
        } else {
            nx = 0.0f;
            ny = 1.0f;
            nz = 0.0f;
        }

        // Front winding
        emitGlowVertex(vc, entry, ax, ay, az, cA, nx, ny, nz);
        emitGlowVertex(vc, entry, bx, by, bz, cB, nx, ny, nz);
        emitGlowVertex(vc, entry, cx, cy, cz, cC, nx, ny, nz);
        emitGlowVertex(vc, entry, dx, dy, dz, cD, nx, ny, nz);

        // Back winding (safe with beaconBeam cull=true: visible from any camera side, zero double-overdraw)
        emitGlowVertex(vc, entry, dx, dy, dz, cD, -nx, -ny, -nz);
        emitGlowVertex(vc, entry, cx, cy, cz, cC, -nx, -ny, -nz);
        emitGlowVertex(vc, entry, bx, by, bz, cB, -nx, -ny, -nz);
        emitGlowVertex(vc, entry, ax, ay, az, cA, -nx, -ny, -nz);
    }

    private static Vec3d[] buildFibonacciSphere(int count) {
        Vec3d[] dirs = new Vec3d[count];
        double goldenAngle = Math.PI * (3.0 - Math.sqrt(5.0));
        for (int i = 0; i < count; i++) {
            double y = 1.0 - (i / (double) (count - 1)) * 2.0;
            double radius = Math.sqrt(Math.max(0.0, 1.0 - y * y));
            double theta = goldenAngle * i;
            dirs[i] = new Vec3d(Math.cos(theta) * radius, y, Math.sin(theta) * radius);
        }
        return dirs;
    }

    public static void render(
            MatrixStack matrices,
            VertexConsumerProvider.Immediate vertexConsumers,
            WorldRenderState renderState
    ) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientWorld world = mc.world;
        if (world == null || renderState == null || renderState.cameraRenderState == null) {
            return;
        }
        Vec3d camPos = renderState.cameraRenderState.pos;
        if (camPos == null) {
            return;
        }

        long nowMs = System.currentTimeMillis();
        boolean holdingWoodenSword = mc.player != null
                && (mc.player.getMainHandStack().isOf(Items.WOODEN_SWORD)
                || mc.player.getOffHandStack().isOf(Items.WOODEN_SWORD));
        boolean holdingStoneSword = mc.player != null
                && (mc.player.getMainHandStack().isOf(Items.STONE_SWORD)
                || mc.player.getOffHandStack().isOf(Items.STONE_SWORD));
        boolean showTopText = NoteBlockStateManager.isTopTextEnabled();

        // 1. Scan nearby NoteBlocks (within 14 blocks)
        BlockPos playerBlockPos = BlockPos.ofFloored(camPos);
        int scanRadius = 14;
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int dx = -scanRadius; dx <= scanRadius; dx++) {
            for (int dy = -6; dy <= 6; dy++) {
                for (int dz = -scanRadius; dz <= scanRadius; dz++) {
                    mutable.set(playerBlockPos.getX() + dx, playerBlockPos.getY() + dy, playerBlockPos.getZ() + dz);
                    BlockState state = world.getBlockState(mutable);
                    if (NoteBlockStateManager.isNoteBlock(state)) {
                        NoteBlockStateManager.getOrCreate(world, mutable);
                    }
                }
            }
        }

        // 2. Render each NoteBlock's soft neon glow, side pitch emblems, top-face info, and sword link guides
        for (Map.Entry<BlockPos, NoteBlockData> entry : NoteBlockStateManager.allData().entrySet()) {
            BlockPos pos = entry.getKey();
            double distSq = pos.getSquaredDistance(camPos);
            if (distSq > 36.0 * 36.0) {
                continue;
            }
            BlockState state = world.getBlockState(pos);
            if (!NoteBlockStateManager.isNoteBlock(state)) {
                continue;
            }
            NoteBlockData data = entry.getValue();

            // 2a. Soft Neon Glow (beaconBeam shader-safe fullbright true RGB!)
            NoteBlockStateManager.ActiveGlow glow = NoteBlockStateManager.getActiveGlow(pos);
            if (glow != null && NoteBlockStateManager.isGlowEnabled()) {
                String noteName = NoteBlockStateManager.isVanillaSoundEnabled()
                        ? (state.get(NoteBlock.INSTRUMENT).canBePitched() ? GmInstruments.midiToNoteName(VanillaNote.midi(state)) : "♪")
                        : GmInstruments.midiToNoteName(data.midiNote());
                renderSoftNeonGlowBlock(matrices, vertexConsumers, mc.textRenderer, camPos, pos, noteName, glow, nowMs);
            }

            // 2b. Top-Face Musical Note Icon + Instrument & Pitch
            if (showTopText && distSq <= 20.0 * 20.0) {
                renderTopFaceOverlay(matrices, vertexConsumers, mc.textRenderer, camPos, pos, data, state, glow != null);
            }

            // 2c. Wooden Sword particle guide
            if (holdingWoodenSword) {
                List<BlockPos> targets = data.nextPositions();
                for (int slot = 0; slot < targets.size(); slot++) {
                    renderWoodenSwordLinkGuide(matrices, vertexConsumers, camPos, pos, targets.get(slot), data, slot);
                }
            }

            // 2d. Stone Sword musical staff guide
            if (holdingStoneSword && data.staffNextPos() != null) {
                renderStoneSwordLinkGuide(matrices, vertexConsumers, camPos, pos, data.staffNextPos());
            }
        }

        // 2e. Highlight pending Wooden Sword / Stone Sword start block
        if (mc.player != null) {
            if (holdingWoodenSword) {
                BlockPos pendingStart = NoteBlockStateManager.getPendingSwordLink(mc.player.getUuid());
                if (pendingStart != null && NoteBlockStateManager.isNoteBlock(world.getBlockState(pendingStart))) {
                    renderPendingStartHighlight(matrices, vertexConsumers, camPos, pendingStart, 0xFFFFD800);
                }
            }
            if (holdingStoneSword) {
                BlockPos pendingStaff = NoteBlockStateManager.getPendingStaffLink(mc.player.getUuid());
                if (pendingStaff != null && NoteBlockStateManager.isNoteBlock(world.getBlockState(pendingStaff))) {
                    renderPendingStartHighlight(matrices, vertexConsumers, camPos, pendingStaff, 0xFF00E5FF);
                }
            }
        }

        // 3. Render 3D Curved Musical Staff (Stone-Sword chains + auto-projected intermediate notes)
        if (NoteBlockStateManager.isStaffEnabled()) {
            renderConnectedMusicalStaffs(matrices, vertexConsumers, world, camPos, nowMs);
        }

        // 4. Render 3D Particles & Ripples
        if (NoteBlockStateManager.isParticleEnabled()) {
            renderAll3DFlightsAndRipples(matrices, vertexConsumers, camPos, nowMs);
        }
    }

    // =========================================================================
    //  3D Particle Rendering (Strictly 2-Pass: beaconBeam Quads then Lines)
    // =========================================================================

    private static void renderAll3DFlightsAndRipples(
            MatrixStack matrices,
            VertexConsumerProvider vertexConsumers,
            Vec3d camPos,
            long nowMs
    ) {
        List<NoteParticleManager.ActiveFlight> flights = NoteParticleManager.activeFlights();
        List<NoteParticleManager.LandingRipple> ripples = NoteParticleManager.landingRipples();
        if (flights.isEmpty() && ripples.isEmpty()) {
            return;
        }
        MatrixStack.Entry entry = matrices.peek();

        // Pass 1: All Quads via RenderLayers.beaconBeam(WHITE_TEXTURE, true) -> fullbright pure RGB in shaders!
        {
            VertexConsumer quadVc = vertexConsumers.getBuffer(glowQuadLayer());
            for (NoteParticleManager.ActiveFlight flight : flights) {
                double headT = flight.progress(nowMs);
                int strands = flight.curveType.strandCount();

                for (int s = 0; s < strands; s++) {
                    Vec3d headPos = flight.curveType.evaluate(flight.startVec, flight.endVec, flight.curveDirection, headT, s, flight.laneMode);

                    switch (flight.particleType) {
                        case STARLIGHT_COMET -> {
                            drawBillboardGlowOrb(quadVc, entry, camPos, headPos, 0.28,
                                    0xFFFFF8D0, 0xFFFEE46B, 0x9933C8FF, 0x0033C8FF);
                            drawCometRibbonQuads(quadVc, entry, camPos, flight, s, headT, 0.36, 16,
                                    0xEECCF2FF, 0xCC33C8FF, 0x002299FF);
                        }
                        case GRAND_FIREWORK -> {
                            drawBillboardGlowOrb(quadVc, entry, camPos, headPos, 0.22,
                                    mixWhiteArgb(flight.color.rgb(), 0.35f, 250),
                                    mixWhiteArgb(flight.color.rgb(), 0.15f, 225),
                                    flight.color.argb(125),
                                    flight.color.argb(0));
                        }
                        case STAR_BEAD_CHAIN -> {
                            drawBillboardGlowOrb(quadVc, entry, camPos, headPos, 0.22,
                                    0xFFFFF490, 0xFFFFD840, flight.color.argb(135), flight.color.argb(0));
                        }
                        case CHERRY_LEAVES -> {
                            drawBillboardGlowOrb(quadVc, entry, camPos, headPos, 0.20,
                                    0xFFFFD6EC, 0xFFFF77BB, 0xAAFF4499, 0x00FF4499);
                        }
                        default -> {
                            int core = mixWhiteArgb(flight.color.rgb(), 0.32f, 245);
                            int inner = mixWhiteArgb(flight.color.rgb(), 0.12f, 215);
                            drawBillboardGlowOrb(quadVc, entry, camPos, headPos, 0.17,
                                    core, inner, flight.color.argb(115), flight.color.argb(0));
                        }
                    }
                }
            }

            // Ripples + 3D Firework Burst Flash on landing
            for (NoteParticleManager.LandingRipple ripple : ripples) {
                double p = ripple.progress(nowMs);
                RainbowColor color = ripple.color();
                Vec3d center = ripple.centerTop();
                float cx = (float) (center.x - camPos.x);
                float cy = (float) (center.y - camPos.y);
                float cz = (float) (center.z - camPos.z);

                if (ripple.particleType() == NoteParticleType.GRAND_FIREWORK && p < 0.55) {
                    float flashFade = (float) (1.0 - p / 0.55);
                    Vec3d burstCenter = center.add(0.0, 0.52 + p * 0.45, 0.0);
                    drawBillboardGlowOrb(quadVc, entry, camPos, burstCenter, 0.38 * (0.6 + p),
                            mixWhiteArgb(color.rgb(), 0.35f, (int) (240 * flashFade)),
                            mixWhiteArgb(color.rgb(), 0.15f, (int) (190 * flashFade)),
                            color.argb((int) (95 * flashFade)),
                            color.argb(0));
                }

                for (int ring = 0; ring < 3; ring++) {
                    double ringDelay = ring * 0.18;
                    if (p < ringDelay) continue;
                    double ringP = Math.min(1.0, (p - ringDelay) / (1.0 - ringDelay));
                    float fade = (float) (1.0 - ringP);
                    float radius = (float) (0.06 + ringP * 0.46);
                    float thickness = 0.036f * fade + 0.010f;
                    int quadAlpha = (int) (185 * fade * fade);
                    int ringColor = (ring == 0) ? mixWhiteArgb(color.rgb(), 0.20f, quadAlpha) : color.argb(quadAlpha);
                    drawHorizontalRingQuads(quadVc, entry, cx, cy + ring * 0.002f, cz, radius, thickness, ringColor);
                }
            }
        }

        // Pass 2: All Lines (3D Stars ☆, 3D Spherical Firework Rays, Star Bead Chains, 3D Lightning, Trails, Ripple Rings)
        {
            VertexConsumer lineVc = vertexConsumers.getBuffer(RenderLayers.lines());
            for (NoteParticleManager.ActiveFlight flight : flights) {
                double headT = flight.progress(nowMs);
                RainbowColor color = flight.color;
                int strands = flight.curveType.strandCount();
                double blinkWave = 0.5 + 0.5 * Math.sin((nowMs - flight.startTimeMs) * 0.042);

                for (int s = 0; s < strands; s++) {
                    Vec3d headPos = flight.curveType.evaluate(flight.startVec, flight.endVec, flight.curveDirection, headT, s, flight.laneMode);

                    switch (flight.particleType) {
                        case STARLIGHT_COMET -> {
                            int tailSteps = 18;
                            double tailLen = 0.38;
                            for (int i = 0; i < tailSteps; i++) {
                                double t0 = Math.max(0.0, headT - ((double) (i + 1) / tailSteps) * tailLen);
                                double t1 = Math.max(0.0, headT - ((double) i / tailSteps) * tailLen);
                                if (t1 <= t0) continue;
                                Vec3d p0 = flight.curveType.evaluate(flight.startVec, flight.endVec, flight.curveDirection, t0, s, flight.laneMode);
                                Vec3d p1 = flight.curveType.evaluate(flight.startVec, flight.endVec, flight.curveDirection, t1, s, flight.laneMode);
                                float ratio = 1.0f - ((float) i / tailSteps);
                                int c = (i < 4)
                                        ? mixWhiteArgb(0x33C8FF, 0.45f, (int) (245 * ratio))
                                        : ((0xFF & (int) (215 * ratio)) << 24) | 0x33C8FF;
                                drawLineSegment(lineVc, entry, camPos, p0, p1, c, 3.6f * ratio + 0.8f);
                            }

                            for (int starIdx = 0; starIdx < 4; starIdx++) {
                                double starT = headT - 0.04 - starIdx * 0.085;
                                if (starT <= 0.01) continue;
                                Vec3d starCenter = flight.curveType.evaluate(flight.startVec, flight.endVec, flight.curveDirection, starT, s, flight.laneMode);
                                double angle = (nowMs * 0.004) + starIdx * 1.3;
                                double starRadius = (0.14 - starIdx * 0.02);
                                float starFade = 1.0f - starIdx * 0.20f;
                                int starGold = mixWhiteArgb(0xFFD840, 0.25f, (int) (245 * starFade));
                                int starCore = mixWhiteArgb(0xFFF0A0, 0.40f, (int) (210 * starFade));
                                Vec3d jitterOffset = new Vec3d(
                                        Math.cos(starIdx * 2.4 + s) * 0.14,
                                        Math.sin(starIdx * 1.9) * 0.12,
                                        Math.sin(starIdx * 2.4 + s) * 0.14
                                );
                                Vec3d sc = starCenter.add(jitterOffset);
                                draw3DFivePointedStar(lineVc, entry, camPos, sc, starRadius, angle, starGold, 2.2f);
                                draw3DFivePointedStar(lineVc, entry, camPos, sc, starRadius * 0.55, angle, starCore, 1.4f);
                            }
                        }
                        case GRAND_FIREWORK -> {
                            drawStandardCometTailLines(lineVc, entry, camPos, flight, s, headT, color, blinkWave, 14, 0.25);
                            draw3DSphericalFireworkRays(lineVc, entry, camPos, headPos,
                                    0.12 + 0.28 * ((flight.tickCounter % 8) / 8.0), 0.35, color, 220, 1.8f);
                        }
                        case STAR_BEAD_CHAIN -> {
                            int beads = 26;
                            for (int i = 0; i < beads; i++) {
                                double t0 = (double) i / beads;
                                double t1 = Math.min(1.0, t0 + 0.014);
                                Vec3d p0 = flight.curveType.evaluate(flight.startVec, flight.endVec, flight.curveDirection, t0, s, flight.laneMode);
                                Vec3d p1 = flight.curveType.evaluate(flight.startVec, flight.endVec, flight.curveDirection, t1, s, flight.laneMode);
                                boolean passed = t0 <= headT;
                                int beadColor = passed
                                        ? mixWhiteArgb(color.rgb(), 0.28f, 240)
                                        : color.argb(135);
                                drawLineSegment(lineVc, entry, camPos, p0, p1, beadColor, passed ? 3.2f : 1.8f);
                            }
                            draw3DFivePointedStar(lineVc, entry, camPos, headPos, 0.15, nowMs * 0.006, 0xFFFFE055, 2.4f);
                        }
                        case ELECTRIC_SPARK -> {
                            int segs = 14;
                            double tailLen = 0.42;
                            double startT = Math.max(0.0, headT - tailLen);
                            Vec3d prev = flight.curveType.evaluate(flight.startVec, flight.endVec, flight.curveDirection, startT, s, flight.laneMode);
                            long seedBase = (nowMs / 45L) + s * 97L + flight.startTimeMs;
                            for (int i = 1; i <= segs; i++) {
                                double t = startT + ((headT - startT) * i / segs);
                                Vec3d p = flight.curveType.evaluate(flight.startVec, flight.endVec, flight.curveDirection, t, s, flight.laneMode);
                                if (i < segs) {
                                    double jx = Math.sin(seedBase * 1.7 + i * 3.1) * 0.14;
                                    double jy = Math.cos(seedBase * 2.3 + i * 4.7) * 0.14;
                                    double jz = Math.sin(seedBase * 3.1 + i * 2.9) * 0.14;
                                    p = p.add(jx, jy, jz);
                                }
                                drawLineSegment(lineVc, entry, camPos, prev, p, 0xFF33D8FF, 3.2f);
                                drawLineSegment(lineVc, entry, camPos, prev, p, 0xFFCCF6FF, 1.5f);
                                prev = p;
                            }
                        }
                        case CHERRY_LEAVES -> {
                            drawStandardCometTailLines(lineVc, entry, camPos, flight, s, headT, RainbowColor.RED, blinkWave, 14, 0.28);
                            for (int starIdx = 0; starIdx < 3; starIdx++) {
                                double starT = headT - 0.03 - starIdx * 0.09;
                                if (starT <= 0.01) continue;
                                Vec3d sc = flight.curveType.evaluate(flight.startVec, flight.endVec, flight.curveDirection, starT, s, flight.laneMode);
                                draw3DFivePointedStar(lineVc, entry, camPos, sc, 0.12 - starIdx * 0.02, nowMs * 0.005 + starIdx, 0xFFFF66B2, 2.0f);
                            }
                        }
                        default -> drawStandardCometTailLines(lineVc, entry, camPos, flight, s, headT, color, blinkWave, 16, 0.24);
                    }
                }
            }

            // Landing Ripples + Full 3D Spherical Firework Explosion
            for (NoteParticleManager.LandingRipple ripple : ripples) {
                double p = ripple.progress(nowMs);
                RainbowColor color = ripple.color();
                Vec3d center = ripple.centerTop();
                float cx = (float) (center.x - camPos.x);
                float cy = (float) (center.y - camPos.y);
                float cz = (float) (center.z - camPos.z);

                if (ripple.particleType() == NoteParticleType.GRAND_FIREWORK) {
                    double fwP = Math.min(1.0, p / 0.92);
                    float fwFade = (float) Math.pow(1.0 - fwP, 0.75);
                    Vec3d burstOrigin = center.add(0.0, 0.55 + fwP * 0.45, 0.0);
                    double burstRadius = 0.25 + fwP * 1.45;
                    draw3DSphericalFireworkRays(lineVc, entry, camPos, burstOrigin,
                            burstRadius, fwP, color, (int) (250 * fwFade), 2.4f * fwFade + 0.7f);
                }

                for (int ring = 0; ring < 3; ring++) {
                    double ringDelay = ring * 0.18;
                    if (p < ringDelay) continue;
                    double ringP = Math.min(1.0, (p - ringDelay) / (1.0 - ringDelay));
                    float fade = (float) (1.0 - ringP);
                    float radius = (float) (0.06 + ringP * 0.46);
                    int lineAlpha = (int) (245 * fade);
                    int lineColor = mixWhiteArgb(color.rgb(), 0.22f, lineAlpha);
                    drawHorizontalRingLines(lineVc, entry, cx, cy + ring * 0.002f, cz, radius, lineColor);
                }
            }
        }
    }

    private static void drawStandardCometTailLines(
            VertexConsumer lineVc,
            MatrixStack.Entry entry,
            Vec3d camPos,
            NoteParticleManager.ActiveFlight flight,
            int strand,
            double headT,
            RainbowColor color,
            double blinkWave,
            int tailSteps,
            double tailLength
    ) {
        for (int i = 0; i < tailSteps; i++) {
            double t0 = Math.max(0.0, headT - ((double) (i + 1) / tailSteps) * tailLength);
            double t1 = Math.max(0.0, headT - ((double) i / tailSteps) * tailLength);
            if (t1 <= t0) continue;
            Vec3d p0 = flight.curveType.evaluate(flight.startVec, flight.endVec, flight.curveDirection, t0, strand, flight.laneMode);
            Vec3d p1 = flight.curveType.evaluate(flight.startVec, flight.endVec, flight.curveDirection, t1, strand, flight.laneMode);
            float ratio = 1.0f - ((float) i / tailSteps);
            int segAlpha = (int) (220 * ratio * (0.65 + 0.35 * blinkWave));
            int lineColor = (i < 3) ? mixWhiteArgb(color.rgb(), 0.25f, segAlpha) : color.argb(segAlpha);
            drawLineSegment(lineVc, entry, camPos, p0, p1, lineColor, 2.8f * ratio + 0.8f);
        }
    }

    private static void drawBillboardGlowOrb(
            VertexConsumer quadVc,
            MatrixStack.Entry entry,
            Vec3d camPos,
            Vec3d worldCenter,
            double radius,
            int coreColor,
            int innerColor,
            int outerColor,
            int zeroColor
    ) {
        Vec3d toCam = camPos.subtract(worldCenter);
        if (toCam.lengthSquared() < 1e-6) {
            toCam = new Vec3d(0.0, 0.0, 1.0);
        } else {
            toCam = toCam.normalize();
        }
        Vec3d refUp = Math.abs(toCam.y) > 0.92 ? new Vec3d(1.0, 0.0, 0.0) : new Vec3d(0.0, 1.0, 0.0);
        Vec3d right = refUp.crossProduct(toCam).normalize();
        Vec3d up = toCam.crossProduct(right).normalize();

        float cx = (float) (worldCenter.x - camPos.x);
        float cy = (float) (worldCenter.y - camPos.y);
        float cz = (float) (worldCenter.z - camPos.z);

        int segs = 14;
        double r1 = radius * 0.36;
        double r2 = radius;
        for (int i = 0; i < segs; i++) {
            double a0 = (2.0 * Math.PI * i) / segs;
            double a1 = (2.0 * Math.PI * (i + 1)) / segs;

            Vec3d d0 = right.multiply(Math.cos(a0)).add(up.multiply(Math.sin(a0)));
            Vec3d d1 = right.multiply(Math.cos(a1)).add(up.multiply(Math.sin(a1)));

            float x10 = (float) (cx + d0.x * r1), y10 = (float) (cy + d0.y * r1), z10 = (float) (cz + d0.z * r1);
            float x11 = (float) (cx + d1.x * r1), y11 = (float) (cy + d1.y * r1), z11 = (float) (cz + d1.z * r1);

            float x20 = (float) (cx + d0.x * r2), y20 = (float) (cy + d0.y * r2), z20 = (float) (cz + d0.z * r2);
            float x21 = (float) (cx + d1.x * r2), y21 = (float) (cy + d1.y * r2), z21 = (float) (cz + d1.z * r2);

            emitGlowQuadDoubleSided(quadVc, entry,
                    cx, cy, cz, coreColor,
                    x10, y10, z10, innerColor,
                    x11, y11, z11, innerColor,
                    cx, cy, cz, coreColor);

            emitGlowQuadDoubleSided(quadVc, entry,
                    x10, y10, z10, outerColor,
                    x20, y20, z20, zeroColor,
                    x21, y21, z21, zeroColor,
                    x11, y11, z11, outerColor);
        }
    }

    private static void drawCometRibbonQuads(
            VertexConsumer quadVc,
            MatrixStack.Entry entry,
            Vec3d camPos,
            NoteParticleManager.ActiveFlight flight,
            int strand,
            double headT,
            double tailLen,
            int steps,
            int coreColor,
            int edgeColor,
            int zeroColor
    ) {
        for (int i = 0; i < steps; i++) {
            double t0 = Math.max(0.0, headT - ((double) (i + 1) / steps) * tailLen);
            double t1 = Math.max(0.0, headT - ((double) i / steps) * tailLen);
            if (t1 <= t0) continue;

            Vec3d p0 = flight.curveType.evaluate(flight.startVec, flight.endVec, flight.curveDirection, t0, strand, flight.laneMode);
            Vec3d p1 = flight.curveType.evaluate(flight.startVec, flight.endVec, flight.curveDirection, t1, strand, flight.laneMode);
            Vec3d dir = p1.subtract(p0);
            if (dir.lengthSquared() < 1e-6) continue;
            Vec3d toCam = camPos.subtract(p1).normalize();
            Vec3d side = dir.crossProduct(toCam);
            if (side.lengthSquared() < 1e-6) continue;
            side = side.normalize();

            float r0 = 1.0f - ((float) (i + 1) / steps);
            float r1 = 1.0f - ((float) i / steps);
            double w0 = 0.085 * r0;
            double w1 = 0.085 * r1;

            int cCore0 = (coreColor & 0x00FFFFFF) | (Math.clamp((int) (((coreColor >>> 24) & 0xFF) * r0), 0, 255) << 24);
            int cCore1 = (coreColor & 0x00FFFFFF) | (Math.clamp((int) (((coreColor >>> 24) & 0xFF) * r1), 0, 255) << 24);
            int cEdge0 = (edgeColor & 0x00FFFFFF) | (Math.clamp((int) (((edgeColor >>> 24) & 0xFF) * r0), 0, 255) << 24);
            int cEdge1 = (edgeColor & 0x00FFFFFF) | (Math.clamp((int) (((edgeColor >>> 24) & 0xFF) * r1), 0, 255) << 24);

            emitRibbonSegment(quadVc, entry, camPos, p0, p1, side, w0, w1, cCore0, cCore1, cEdge0, cEdge1, zeroColor);
        }
    }

    private static void emitRibbonSegment(
            VertexConsumer quadVc,
            MatrixStack.Entry entry,
            Vec3d camPos,
            Vec3d p0,
            Vec3d p1,
            Vec3d side,
            double w0,
            double w1,
            int cCore0, int cCore1,
            int cEdge0, int cEdge1,
            int zeroColor
    ) {
        float x0 = (float) (p0.x - camPos.x), y0 = (float) (p0.y - camPos.y), z0 = (float) (p0.z - camPos.z);
        float x1 = (float) (p1.x - camPos.x), y1 = (float) (p1.y - camPos.y), z1 = (float) (p1.z - camPos.z);

        float sx0 = (float) (side.x * w0), sy0 = (float) (side.y * w0), sz0 = (float) (side.z * w0);
        float sx1 = (float) (side.x * w1), sy1 = (float) (side.y * w1), sz1 = (float) (side.z * w1);

        emitGlowQuadDoubleSided(quadVc, entry,
                x0, y0, z0, cCore0,
                x1, y1, z1, cCore1,
                x1 + sx1, y1 + sy1, z1 + sz1, cEdge1,
                x0 + sx0, y0 + sy0, z0 + sz0, cEdge0);

        emitGlowQuadDoubleSided(quadVc, entry,
                x0 + sx0, y0 + sy0, z0 + sz0, cEdge0,
                x1 + sx1, y1 + sy1, z1 + sz1, cEdge1,
                x1 + sx1 * 2.2f, y1 + sy1 * 2.2f, z1 + sz1 * 2.2f, zeroColor,
                x0 + sx0 * 2.2f, y0 + sy0 * 2.2f, z0 + sz0 * 2.2f, zeroColor);

        emitGlowQuadDoubleSided(quadVc, entry,
                x0 - sx0, y0 - sy0, z0 - sz0, cEdge0,
                x1 - sx1, y1 - sy1, z1 - sz1, cEdge1,
                x1, y1, z1, cCore1,
                x0, y0, z0, cCore0);

        emitGlowQuadDoubleSided(quadVc, entry,
                x0 - sx0 * 2.2f, y0 - sy0 * 2.2f, z0 - sz0 * 2.2f, zeroColor,
                x1 - sx1 * 2.2f, y1 - sy1 * 2.2f, z1 - sz1 * 2.2f, zeroColor,
                x1 - sx1, y1 - sy1, z1 - sz1, cEdge1,
                x0 - sx0, y0 - sy0, z0 - sz0, cEdge0);
    }

    private static void draw3DFivePointedStar(
            VertexConsumer lineVc,
            MatrixStack.Entry entry,
            Vec3d camPos,
            Vec3d center,
            double radius,
            double rotationRad,
            int color,
            float width
    ) {
        Vec3d toCam = camPos.subtract(center);
        if (toCam.lengthSquared() < 1e-6) {
            toCam = new Vec3d(0.0, 0.0, 1.0);
        } else {
            toCam = toCam.normalize();
        }
        Vec3d refUp = Math.abs(toCam.y) > 0.92 ? new Vec3d(1.0, 0.0, 0.0) : new Vec3d(0.0, 1.0, 0.0);
        Vec3d right = refUp.crossProduct(toCam).normalize();
        Vec3d up = toCam.crossProduct(right).normalize();

        Vec3d[] pts = new Vec3d[5];
        for (int i = 0; i < 5; i++) {
            double angle = rotationRad + (2.0 * Math.PI * i) / 5.0;
            pts[i] = center.add(right.multiply(Math.cos(angle) * radius)).add(up.multiply(Math.sin(angle) * radius));
        }
        int[] order = {0, 2, 4, 1, 3, 0};
        for (int i = 0; i < 5; i++) {
            drawLineSegment(lineVc, entry, camPos, pts[order[i]], pts[order[i + 1]], color, width);
        }
    }

    private static void draw3DSphericalFireworkRays(
            VertexConsumer lineVc,
            MatrixStack.Entry entry,
            Vec3d camPos,
            Vec3d origin,
            double radius,
            double progress,
            RainbowColor primaryColor,
            int alpha,
            float width
    ) {
        int a = Math.clamp(alpha, 0, 255);
        int innerCore = mixWhiteArgb(primaryColor.rgb(), 0.45f, a);
        int goldColor = (a << 24) | 0xFFD840;
        int mainColor = primaryColor.argb(a);
        int cyanAccent = (a << 24) | 0x00DCFF;

        double innerFrac = Math.max(0.0, progress * 0.48);
        double gravityDroop = progress * progress * 0.38;

        for (int i = 0; i < FIREWORK_SPHERE_DIRS.length; i++) {
            Vec3d dir = FIREWORK_SPHERE_DIRS[i];
            Vec3d pStart = origin.add(dir.multiply(radius * innerFrac)).add(0.0, -gravityDroop * 0.35, 0.0);
            Vec3d pMid = origin.add(dir.multiply(radius * (innerFrac + (1.0 - innerFrac) * 0.55))).add(0.0, -gravityDroop * 0.65, 0.0);
            Vec3d pEnd = origin.add(dir.multiply(radius)).add(0.0, -gravityDroop, 0.0);

            int tipColor = (i % 3 == 0) ? mainColor : ((i % 3 == 1) ? goldColor : cyanAccent);
            drawLineSegment(lineVc, entry, camPos, pStart, pMid, innerCore, width * 0.85f);
            drawLineSegment(lineVc, entry, camPos, pMid, pEnd, tipColor, width);
        }
    }

    // =========================================================================
    //  3D Curved Particle Musical Staff (Stone-Sword Chains + Auto-Projection)
    // =========================================================================

    private static final class StaffChain {
        final List<BlockPos> nodes;
        final boolean closedLoop;

        StaffChain(List<BlockPos> nodes, boolean closedLoop) {
            this.nodes = nodes;
            this.closedLoop = closedLoop;
        }
    }

    private record SplineSample(
            Vec3d center,
            Vec3d forward,
            Vec3d side,
            Vec3d up,
            double arcDist
    ) {
    }

    private record ProjectedNote(
            BlockPos sourcePos,
            NoteParticleManager.StaffNotePulse pulse,
            SplineSample sample
    ) {
    }

    private static List<StaffChain> collectStoneSwordStaffChains(ClientWorld world, Vec3d camPos) {
        List<StaffChain> chains = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();

        for (Map.Entry<BlockPos, NoteBlockData> entry : NoteBlockStateManager.allData().entrySet()) {
            BlockPos start = entry.getKey();
            if (visited.contains(start)) continue;
            if (entry.getValue().staffNextPos() == null) continue;

            BlockPos incoming = NoteBlockStateManager.getSingleIncomingStaffLink(start);
            if (incoming != null && NoteBlockStateManager.getIfPresent(incoming) != null) {
                continue;
            }

            List<BlockPos> path = new ArrayList<>();
            boolean loop = false;
            BlockPos curr = start;
            while (curr != null && !visited.contains(curr)) {
                if (!NoteBlockStateManager.isNoteBlock(world.getBlockState(curr))) {
                    break;
                }
                visited.add(curr);
                path.add(curr);
                NoteBlockData currData = NoteBlockStateManager.getIfPresent(curr);
                BlockPos next = (currData != null) ? currData.staffNextPos() : null;
                if (next != null && next.equals(start) && path.size() >= 2) {
                    loop = true;
                    break;
                }
                curr = next;
            }
            if (path.size() >= 2 && isChainNearCamera(path, camPos)) {
                chains.add(new StaffChain(path, loop));
            }
        }

        for (Map.Entry<BlockPos, NoteBlockData> entry : NoteBlockStateManager.allData().entrySet()) {
            BlockPos start = entry.getKey();
            if (visited.contains(start) || entry.getValue().staffNextPos() == null) continue;

            List<BlockPos> path = new ArrayList<>();
            boolean loop = false;
            BlockPos curr = start;
            while (curr != null && !visited.contains(curr)) {
                if (!NoteBlockStateManager.isNoteBlock(world.getBlockState(curr))) {
                    break;
                }
                visited.add(curr);
                path.add(curr);
                NoteBlockData currData = NoteBlockStateManager.getIfPresent(curr);
                BlockPos next = (currData != null) ? currData.staffNextPos() : null;
                if (next != null && next.equals(start) && path.size() >= 2) {
                    loop = true;
                    break;
                }
                curr = next;
            }
            if (path.size() >= 2 && isChainNearCamera(path, camPos)) {
                chains.add(new StaffChain(path, loop));
            }
        }

        return chains;
    }

    private static boolean isChainNearCamera(List<BlockPos> path, Vec3d camPos) {
        boolean anyStaffMode = false;
        boolean near = false;
        for (BlockPos p : path) {
            NoteBlockData d = NoteBlockStateManager.getIfPresent(p);
            if (d != null && d.staffMode()) {
                anyStaffMode = true;
            }
            if (p.getSquaredDistance(camPos) <= 64.0 * 64.0) {
                near = true;
            }
        }
        return anyStaffMode && near;
    }

    private static Vec3d staffAnchor(BlockPos pos) {
        return new Vec3d(pos.getX() + 0.5, pos.getY() + 1.85, pos.getZ() + 0.5);
    }

    private static Vec3d evalCatmullRom(Vec3d p0, Vec3d p1, Vec3d p2, Vec3d p3, double t) {
        double t2 = t * t;
        double t3 = t2 * t;
        double x = 0.5 * ((2.0 * p1.x) + (-p0.x + p2.x) * t + (2.0 * p0.x - 5.0 * p1.x + 4.0 * p2.x - p3.x) * t2 + (-p0.x + 3.0 * p1.x - 3.0 * p2.x + p3.x) * t3);
        double y = 0.5 * ((2.0 * p1.y) + (-p0.y + p2.y) * t + (2.0 * p0.y - 5.0 * p1.y + 4.0 * p2.y - p3.y) * t2 + (-p0.y + 3.0 * p1.y - 3.0 * p2.y + p3.y) * t3);
        double z = 0.5 * ((2.0 * p1.z) + (-p0.z + p2.z) * t + (2.0 * p0.z - 5.0 * p1.z + 4.0 * p2.z - p3.z) * t2 + (-p0.z + 3.0 * p1.z - 3.0 * p2.z + p3.z) * t3);
        return new Vec3d(x, y, z);
    }

    private static Vec3d evalCatmullRomTangent(Vec3d p0, Vec3d p1, Vec3d p2, Vec3d p3, double t) {
        double t2 = t * t;
        double dx = 0.5 * ((-p0.x + p2.x) + 2.0 * (2.0 * p0.x - 5.0 * p1.x + 4.0 * p2.x - p3.x) * t + 3.0 * (-p0.x + 3.0 * p1.x - 3.0 * p2.x + p3.x) * t2);
        double dy = 0.5 * ((-p0.y + p2.y) + 2.0 * (2.0 * p0.y - 5.0 * p1.y + 4.0 * p2.y - p3.y) * t + 3.0 * (-p0.y + 3.0 * p1.y - 3.0 * p2.y + p3.y) * t2);
        double dz = 0.5 * ((-p0.z + p2.z) + 2.0 * (2.0 * p0.z - 5.0 * p1.z + 4.0 * p2.z - p3.z) * t + 3.0 * (-p0.z + 3.0 * p1.z - 3.0 * p2.z + p3.z) * t2);
        Vec3d tan = new Vec3d(dx, dy, dz);
        return tan.lengthSquared() > 1e-6 ? tan.normalize() : p2.subtract(p1).normalize();
    }

    private static Vec3d computeHorizontalSide(Vec3d forward, Vec3d fallbackSide) {
        Vec3d side = new Vec3d(-forward.z, 0.0, forward.x);
        if (side.lengthSquared() < 1e-5) {
            return fallbackSide;
        }
        return side.normalize();
    }

    private static int computeStaffStep(int midiNote) {
        int clampedMidi = Math.clamp(midiNote, 21, 108);
        int octave = (clampedMidi / 12) - 1;
        int semitone = Math.floorMod(clampedMidi, 12);
        int diatonicIdx = octave * 7 + MIDI_SEMITONE_TO_DIATONIC[semitone];
        int step = diatonicIdx - E4_DIATONIC_INDEX;
        while (step < -4) step += 7;
        while (step > 12) step -= 7;
        return step;
    }

    private static List<SplineSample> buildSplineSamples(StaffChain chain) {
        List<SplineSample> samples = new ArrayList<>();
        int n = chain.nodes.size();
        List<Vec3d> anchors = new ArrayList<>(n);
        for (BlockPos p : chain.nodes) {
            anchors.add(staffAnchor(p));
        }

        int segCount = chain.closedLoop ? n : (n - 1);
        Vec3d lastSide = new Vec3d(1.0, 0.0, 0.0);
        double accumArc = 0.0;
        Vec3d prevPt = null;

        for (int seg = 0; seg < segCount; seg++) {
            Vec3d p1 = anchors.get(seg);
            Vec3d p2 = anchors.get((seg + 1) % n);
            Vec3d p0 = chain.closedLoop
                    ? anchors.get((seg - 1 + n) % n)
                    : (seg == 0 ? p1.add(p1.subtract(p2)) : anchors.get(seg - 1));
            Vec3d p3 = chain.closedLoop
                    ? anchors.get((seg + 2) % n)
                    : (seg + 2 >= n ? p2.add(p2.subtract(p1)) : anchors.get(seg + 2));

            double approxLen = p1.distanceTo(p2);
            int subSteps = Math.clamp((int) Math.ceil(approxLen * 2.5), 14, 160);
            int startStep = (seg == 0) ? 0 : 1;

            for (int s = startStep; s <= subSteps; s++) {
                double t = (double) s / subSteps;
                Vec3d pt = evalCatmullRom(p0, p1, p2, p3, t);
                Vec3d tan = evalCatmullRomTangent(p0, p1, p2, p3, t);
                Vec3d side = computeHorizontalSide(tan, lastSide);
                lastSide = side;
                Vec3d up = side.crossProduct(tan);
                if (up.lengthSquared() < 1e-6) {
                    up = new Vec3d(0.0, 1.0, 0.0);
                } else {
                    up = up.normalize();
                    if (up.y < 0) up = up.multiply(-1.0);
                }
                if (prevPt != null) {
                    accumArc += prevPt.distanceTo(pt);
                }
                prevPt = pt;
                samples.add(new SplineSample(pt, tan, side, up, accumArc));
            }
        }
        return samples;
    }

    private static void renderConnectedMusicalStaffs(
            MatrixStack matrices,
            VertexConsumerProvider vertexConsumers,
            ClientWorld world,
            Vec3d camPos,
            long nowMs
    ) {
        List<StaffChain> chains = collectStoneSwordStaffChains(world, camPos);
        if (chains.isEmpty()) {
            return;
        }

        final double lineGap = 0.27;
        MatrixStack.Entry entry = matrices.peek();

        List<List<SplineSample>> allSplines = new ArrayList<>(chains.size());
        for (StaffChain chain : chains) {
            allSplines.add(buildSplineSamples(chain));
        }

        List<List<ProjectedNote>> chainProjectedNotes = new ArrayList<>(chains.size());
        for (int cIdx = 0; cIdx < chains.size(); cIdx++) {
            chainProjectedNotes.add(new ArrayList<>());
        }

        for (Map.Entry<BlockPos, NoteParticleManager.StaffNotePulse> pEntry : NoteParticleManager.staffNotePulses().entrySet()) {
            NoteParticleManager.StaffNotePulse pulse = pEntry.getValue();
            if (pulse.isFinished(nowMs)) continue;

            BlockPos notePos = pulse.pos();
            NoteBlockData data = NoteBlockStateManager.getIfPresent(notePos);
            if (data != null && !data.staffMode()) continue;

            double bx = notePos.getX() + 0.5;
            double by = notePos.getY() + 0.5;
            double bz = notePos.getZ() + 0.5;

            int bestChain = -1;
            SplineSample bestSample = null;
            double bestHorizSq = 1.35 * 1.35;

            for (int cIdx = 0; cIdx < allSplines.size(); cIdx++) {
                for (SplineSample sample : allSplines.get(cIdx)) {
                    double dy = sample.center.y - by;
                    if (dy < -0.6 || dy > 4.0) continue;
                    double dx = sample.center.x - bx;
                    double dz = sample.center.z - bz;
                    double hSq = dx * dx + dz * dz;
                    if (hSq <= bestHorizSq) {
                        bestHorizSq = hSq;
                        bestChain = cIdx;
                        bestSample = sample;
                    }
                }
            }

            if (bestChain >= 0 && bestSample != null) {
                chainProjectedNotes.get(bestChain).add(new ProjectedNote(notePos, pulse, bestSample));
            }
        }

        for (List<ProjectedNote> notes : chainProjectedNotes) {
            notes.sort(Comparator.comparingDouble(n -> n.sample.arcDist));
        }

        // Pass 1: Glowing Notehead Ovals via beaconBeam (fullbright pure RGB!)
        {
            VertexConsumer quadVc = vertexConsumers.getBuffer(glowQuadLayer());
            for (int cIdx = 0; cIdx < chains.size(); cIdx++) {
                for (ProjectedNote pn : chainProjectedNotes.get(cIdx)) {
                    float p = pn.pulse.progress(nowMs);
                    float fade = p < 0.72f ? 1.0f : (1.0f - (p - 0.72f) / 0.28f);
                    float burstScale = p < 0.18f ? (0.85f + 0.55f * (1.0f - p / 0.18f)) : 1.0f;

                    SplineSample sample = pn.sample;
                    int step = computeStaffStep(pn.pulse.midiNote());
                    double lineFloat = step * 0.5;
                    double lateralOffset = (lineFloat - 2.0) * lineGap;
                    Vec3d noteCenter = sample.center
                            .add(sample.side.multiply(lateralOffset))
                            .add(sample.up.multiply(0.03));

                    int coreColor = mixWhiteArgb(pn.pulse.color().rgb(), 0.24f, (int) (255 * fade));
                    int haloColor = mixWhiteArgb(pn.pulse.color().rgb(), 0.06f, (int) (185 * fade));
                    int zeroColor = pn.pulse.color().argb(0);

                    drawStaffNoteheadOvalQuads(
                            quadVc, entry, camPos,
                            noteCenter, sample.forward, sample.side,
                            0.21 * burstScale, 0.135 * burstScale,
                            coreColor, haloColor, zeroColor
                    );
                }
            }
        }

        // Pass 2: Staff Lines, Bar Lines, Note Outlines, Ledger Lines, Stems, Flags, # Sharps, & Slurs
        {
            VertexConsumer lineVc = vertexConsumers.getBuffer(RenderLayers.lines());

            for (int cIdx = 0; cIdx < chains.size(); cIdx++) {
                StaffChain chain = chains.get(cIdx);
                List<SplineSample> spline = allSplines.get(cIdx);
                List<ProjectedNote> notes = chainProjectedNotes.get(cIdx);
                if (spline.size() < 2) continue;

                boolean anyActiveOnChain = !notes.isEmpty();
                int staffCoreColor = anyActiveOnChain ? 0xE8B8ECFF : 0xB88AD0FF;
                int staffGlowColor = anyActiveOnChain ? 0x6040C4FF : 0x383090DD;
                float staffCoreWidth = anyActiveOnChain ? 2.3f : 1.75f;

                Vec3d[] prevLinePts = new Vec3d[5];
                double nextBarArc = 4.0;
                for (int s = 0; s < spline.size(); s++) {
                    SplineSample sp = spline.get(s);
                    Vec3d[] currLinePts = new Vec3d[5];
                    for (int k = 0; k < 5; k++) {
                        double offset = (k - 2.0) * lineGap;
                        currLinePts[k] = sp.center.add(sp.side.multiply(offset));
                        if (s > 0) {
                            drawLineSegment(lineVc, entry, camPos, prevLinePts[k], currLinePts[k], staffGlowColor, staffCoreWidth * 2.0f);
                            drawLineSegment(lineVc, entry, camPos, prevLinePts[k], currLinePts[k], staffCoreColor, staffCoreWidth);
                        }
                    }

                    if (s == 0 || s == spline.size() - 1 || sp.arcDist >= nextBarArc) {
                        drawLineSegment(lineVc, entry, camPos, currLinePts[0], currLinePts[4], 0xCCA8E0FF, 1.8f);
                        if (sp.arcDist >= nextBarArc) {
                            nextBarArc += 4.0;
                        }
                    }
                    prevLinePts = currLinePts;
                }

                for (BlockPos nodePos : chain.nodes) {
                    Vec3d anchor = staffAnchor(nodePos);
                    SplineSample nearest = null;
                    double bestSq = Double.MAX_VALUE;
                    for (SplineSample sp : spline) {
                        double sq = sp.center.squaredDistanceTo(anchor);
                        if (sq < bestSq) {
                            bestSq = sq;
                            nearest = sp;
                        }
                    }
                    if (nearest != null) {
                        Vec3d barL = nearest.center.add(nearest.side.multiply(-2.0 * lineGap));
                        Vec3d barR = nearest.center.add(nearest.side.multiply(2.0 * lineGap));
                        drawLineSegment(lineVc, entry, camPos, barL, barR, 0xDDBBEBFF, 2.0f);
                    }
                }

                for (int ni = 0; ni < notes.size(); ni++) {
                    ProjectedNote pn = notes.get(ni);
                    SplineSample sample = pn.sample;
                    float p = pn.pulse.progress(nowMs);
                    float fade = p < 0.72f ? 1.0f : (1.0f - (p - 0.72f) / 0.28f);

                    int brightColor = mixWhiteArgb(pn.pulse.color().rgb(), 0.28f, (int) (255 * fade));
                    int accentColor = mixWhiteArgb(pn.pulse.color().rgb(), 0.08f, (int) (240 * fade));

                    int step = computeStaffStep(pn.pulse.midiNote());
                    boolean isSharp = MIDI_SEMITONE_IS_SHARP[Math.floorMod(pn.pulse.midiNote(), 12)];
                    double lineFloat = step * 0.5;
                    double lateralOffset = (lineFloat - 2.0) * lineGap;
                    Vec3d noteCenter = sample.center
                            .add(sample.side.multiply(lateralOffset))
                            .add(sample.up.multiply(0.032));

                    if (step <= -2) {
                        for (int led = -2; led >= step; led -= 2) {
                            double ledOffset = (led * 0.5 - 2.0) * lineGap;
                            Vec3d lc = sample.center.add(sample.side.multiply(ledOffset));
                            drawLineSegment(lineVc, entry, camPos,
                                    lc.subtract(sample.forward.multiply(0.32)),
                                    lc.add(sample.forward.multiply(0.32)),
                                    brightColor, 2.6f);
                        }
                    } else if (step >= 10) {
                        for (int led = 10; led <= step; led += 2) {
                            double ledOffset = (led * 0.5 - 2.0) * lineGap;
                            Vec3d lc = sample.center.add(sample.side.multiply(ledOffset));
                            drawLineSegment(lineVc, entry, camPos,
                                    lc.subtract(sample.forward.multiply(0.32)),
                                    lc.add(sample.forward.multiply(0.32)),
                                    brightColor, 2.6f);
                        }
                    }

                    drawStaffNoteheadOutline(lineVc, entry, camPos, noteCenter, sample.forward, sample.side, 0.21, 0.135, brightColor);
                    if (p < 0.45f) {
                        float sparkFade = 1.0f - (p / 0.45f);
                        int sparkColor = mixWhiteArgb(pn.pulse.color().rgb(), 0.24f, (int) (245 * sparkFade));
                        drawStaffStarburstLines(lineVc, entry, camPos, noteCenter, sample.forward, sample.side, sample.up, 0.42 * (0.7 + p), sparkColor);
                    }

                    double stemDirSign = (step < 4) ? 1.0 : -1.0;
                    double stemLen = 0.76;
                    Vec3d stemBase = noteCenter
                            .add(sample.forward.multiply(-0.11 * stemDirSign))
                            .add(sample.side.multiply(0.08 * stemDirSign));
                    Vec3d stemTip = stemBase.add(sample.side.multiply(stemLen * stemDirSign));
                    drawLineSegment(lineVc, entry, camPos, stemBase, stemTip, brightColor, 3.6f);

                    Vec3d flagMid = stemTip.add(sample.forward.multiply(0.22)).subtract(sample.side.multiply(0.18 * stemDirSign));
                    Vec3d flagEnd = stemTip.add(sample.forward.multiply(0.35)).subtract(sample.side.multiply(0.42 * stemDirSign));
                    drawLineSegment(lineVc, entry, camPos, stemTip, flagMid, brightColor, 3.3f);
                    drawLineSegment(lineVc, entry, camPos, flagMid, flagEnd, accentColor, 2.6f);

                    if (isSharp) {
                        Vec3d sharpCenter = noteCenter.subtract(sample.forward.multiply(0.32));
                        drawStaffSharpSign(lineVc, entry, camPos, sharpCenter, sample.forward, sample.side, brightColor);
                    }

                    if (ni + 1 < notes.size()) {
                        ProjectedNote nextPn = notes.get(ni + 1);
                        double arcGap = nextPn.sample.arcDist - sample.arcDist;
                        if (arcGap > 0.2 && arcGap < 7.0) {
                            int nextStep = computeStaffStep(nextPn.pulse.midiNote());
                            double nextLat = (nextStep * 0.5 - 2.0) * lineGap;
                            Vec3d nextNoteCenter = nextPn.sample.center
                                    .add(nextPn.sample.side.multiply(nextLat))
                                    .add(nextPn.sample.up.multiply(0.032));
                            drawStaffSlurArc(lineVc, entry, camPos, noteCenter, nextNoteCenter, sample.side, sample.up, stemDirSign, accentColor);
                        }
                    }
                }
            }
        }
    }

    private static void drawStaffNoteheadOvalQuads(
            VertexConsumer quadVc,
            MatrixStack.Entry entry,
            Vec3d camPos,
            Vec3d center,
            Vec3d forward,
            Vec3d side,
            double rx,
            double rz,
            int coreColor,
            int haloColor,
            int zeroColor
    ) {
        int segs = 16;
        double cosA = 0.906;
        double sinA = 0.422;
        float cx = (float) (center.x - camPos.x);
        float cy = (float) (center.y - camPos.y);
        float cz = (float) (center.z - camPos.z);

        for (int i = 0; i < segs; i++) {
            double a0 = (2.0 * Math.PI * i) / segs;
            double a1 = (2.0 * Math.PI * (i + 1)) / segs;

            double u0 = rx * Math.cos(a0);
            double v0 = rz * Math.sin(a0);
            double u1 = rx * Math.cos(a1);
            double v1 = rz * Math.sin(a1);

            double f0 = u0 * cosA - v0 * sinA;
            double s0 = u0 * sinA + v0 * cosA;
            double f1 = u1 * cosA - v1 * sinA;
            double s1 = u1 * sinA + v1 * cosA;

            float x0 = (float) (cx + forward.x * f0 + side.x * s0);
            float y0 = (float) (cy + forward.y * f0 + side.y * s0);
            float z0 = (float) (cz + forward.z * f0 + side.z * s0);

            float x1 = (float) (cx + forward.x * f1 + side.x * s1);
            float y1 = (float) (cy + forward.y * f1 + side.y * s1);
            float z1 = (float) (cz + forward.z * f1 + side.z * s1);

            float hx0 = (float) (cx + forward.x * f0 * 2.1 + side.x * s0 * 2.1);
            float hy0 = (float) (cy + forward.y * f0 * 2.1 + side.y * s0 * 2.1);
            float hz0 = (float) (cz + forward.z * f0 * 2.1 + side.z * s0 * 2.1);

            float hx1 = (float) (cx + forward.x * f1 * 2.1 + side.x * s1 * 2.1);
            float hy1 = (float) (cy + forward.y * f1 * 2.1 + side.y * s1 * 2.1);
            float hz1 = (float) (cz + forward.z * f1 * 2.1 + side.z * s1 * 2.1);

            emitGlowQuadDoubleSided(quadVc, entry,
                    cx, cy, cz, coreColor,
                    x0, y0, z0, coreColor,
                    x1, y1, z1, coreColor,
                    cx, cy, cz, coreColor);

            emitGlowQuadDoubleSided(quadVc, entry,
                    x0, y0, z0, haloColor,
                    hx0, hy0, hz0, zeroColor,
                    hx1, hy1, hz1, zeroColor,
                    x1, y1, z1, haloColor);
        }
    }

    private static void drawStaffNoteheadOutline(
            VertexConsumer lineVc,
            MatrixStack.Entry entry,
            Vec3d camPos,
            Vec3d center,
            Vec3d forward,
            Vec3d side,
            double rx,
            double rz,
            int color
    ) {
        int segs = 16;
        double cosA = 0.906;
        double sinA = 0.422;
        Vec3d prev = null;
        Vec3d first = null;
        for (int i = 0; i <= segs; i++) {
            double a = (2.0 * Math.PI * i) / segs;
            double u = rx * Math.cos(a);
            double v = rz * Math.sin(a);
            double f = u * cosA - v * sinA;
            double s = u * sinA + v * cosA;
            Vec3d pt = center.add(forward.multiply(f)).add(side.multiply(s));
            if (prev != null) {
                drawLineSegment(lineVc, entry, camPos, prev, pt, color, 2.8f);
            } else {
                first = pt;
            }
            prev = pt;
        }
        if (prev != null && first != null) {
            drawLineSegment(lineVc, entry, camPos, prev, first, color, 2.8f);
        }
    }

    private static void drawStaffStarburstLines(
            VertexConsumer lineVc,
            MatrixStack.Entry entry,
            Vec3d camPos,
            Vec3d center,
            Vec3d forward,
            Vec3d side,
            Vec3d up,
            double radius,
            int color
    ) {
        int rays = 10;
        for (int i = 0; i < rays; i++) {
            double a = (Math.PI * 2.0 * i) / rays;
            double len = (i % 2 == 0) ? radius : radius * 0.62;
            Vec3d dir = forward.multiply(Math.cos(a)).add(side.multiply(Math.sin(a)));
            Vec3d tip = center.add(dir.multiply(len)).add(up.multiply(0.03));
            drawLineSegment(lineVc, entry, camPos, center, tip, color, 2.2f);
        }
        drawLineSegment(lineVc, entry, camPos, center, center.add(up.multiply(radius * 1.15)), color, 2.5f);
    }

    private static void drawStaffSharpSign(
            VertexConsumer lineVc,
            MatrixStack.Entry entry,
            Vec3d camPos,
            Vec3d c,
            Vec3d forward,
            Vec3d side,
            int color
    ) {
        drawLineSegment(lineVc, entry, camPos,
                c.add(forward.multiply(-0.06)).add(side.multiply(-0.14)),
                c.add(forward.multiply(-0.06)).add(side.multiply(0.14)), color, 2.3f);
        drawLineSegment(lineVc, entry, camPos,
                c.add(forward.multiply(0.06)).add(side.multiply(-0.14)),
                c.add(forward.multiply(0.06)).add(side.multiply(0.14)), color, 2.3f);

        drawLineSegment(lineVc, entry, camPos,
                c.add(forward.multiply(-0.12)).add(side.multiply(-0.05)),
                c.add(forward.multiply(0.12)).add(side.multiply(-0.02)), color, 2.5f);
        drawLineSegment(lineVc, entry, camPos,
                c.add(forward.multiply(-0.12)).add(side.multiply(0.04)),
                c.add(forward.multiply(0.12)).add(side.multiply(0.07)), color, 2.5f);
    }

    private static void drawStaffSlurArc(
            VertexConsumer lineVc,
            MatrixStack.Entry entry,
            Vec3d camPos,
            Vec3d a,
            Vec3d b,
            Vec3d side,
            Vec3d up,
            double stemDirSign,
            int color
    ) {
        int segs = 12;
        Vec3d prev = a;
        Vec3d archOffset = side.multiply(-0.42 * stemDirSign).add(up.multiply(0.10));
        for (int i = 1; i <= segs; i++) {
            double t = (double) i / segs;
            double arch = Math.sin(t * Math.PI);
            Vec3d curr = a.lerp(b, t).add(archOffset.multiply(arch));
            drawLineSegment(lineVc, entry, camPos, prev, curr, color, 2.2f);
            prev = curr;
        }
    }

    // =========================================================================
    //  Shader-Safe True-Color Soft Neon Emissive Glow + Top Face + Link Guides
    // =========================================================================

    private static int mixWhiteArgb(int rgb, float whiteRatio, int alpha) {
        int a = Math.clamp(alpha, 0, 255);
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        int nr = Math.clamp((int) (r + (255 - r) * whiteRatio), 0, 255);
        int ng = Math.clamp((int) (g + (255 - g) * whiteRatio), 0, 255);
        int nb = Math.clamp((int) (b + (255 - b) * whiteRatio), 0, 255);
        return (a << 24) | (nr << 16) | (ng << 8) | nb;
    }

    private static void renderSoftNeonGlowBlock(
            MatrixStack matrices,
            VertexConsumerProvider vertexConsumers,
            TextRenderer textRenderer,
            Vec3d camPos,
            BlockPos pos,
            String noteName,
            NoteBlockStateManager.ActiveGlow glow,
            long nowMs
    ) {
        float progress = glow.progress(nowMs);
        float attack = progress < 0.06f ? (progress / 0.06f) : 1.0f;
        float release = progress < 0.78f ? 1.0f : (1.0f - (progress - 0.78f) / 0.22f);
        float pulse = 0.90f + 0.10f * (float) Math.sin((nowMs - glow.startTimeMs()) * 0.022);
        float intensity = Math.clamp(attack * release * pulse, 0.04f, 1.0f);

        RainbowColor color = glow.color();
        int baseRgb = color.rgb();

        // Low white-mix preserves pure vivid hue under both Vanilla & Shader HDR Bloom/Tonemap!
        int coreEdgeColor = mixWhiteArgb(baseRgb, 0.14f, (int) (238 * intensity));
        int frameNeon = mixWhiteArgb(baseRgb, 0.03f, (int) (198 * intensity));
        int sideWashNeon = color.argb((int) (86 * intensity));
        int topWashNeon = color.argb((int) (54 * intensity));
        int floorHaloNeon = color.argb((int) (145 * intensity));
        int softNeon = color.argb((int) (102 * intensity));
        int zeroNeon = color.argb(0);

        float bx = (float) (pos.getX() - camPos.x);
        float by = (float) (pos.getY() - camPos.y);
        float bz = (float) (pos.getZ() - camPos.z);

        // Pass 1: Soft Neon Frames + Translucent Face Glow Wash + Outward 3D Floor Halo via beaconBeam
        {
            VertexConsumer quadVc = vertexConsumers.getBuffer(glowQuadLayer());
            MatrixStack.Entry entry = matrices.peek();

            float eps = 0.0025f;
            drawNeonFaceFrame(quadVc, entry, bx, by, bz - eps, 1, 0, 0, 0, 1, 0,
                    coreEdgeColor, frameNeon, sideWashNeon, softNeon, zeroNeon, true);
            drawNeonFaceFrame(quadVc, entry, bx, by, bz + 1.0f + eps, 1, 0, 0, 0, 1, 0,
                    coreEdgeColor, frameNeon, sideWashNeon, softNeon, zeroNeon, true);
            drawNeonFaceFrame(quadVc, entry, bx - eps, by, bz, 0, 0, 1, 0, 1, 0,
                    coreEdgeColor, frameNeon, sideWashNeon, softNeon, zeroNeon, true);
            drawNeonFaceFrame(quadVc, entry, bx + 1.0f + eps, by, bz, 0, 0, 1, 0, 1, 0,
                    coreEdgeColor, frameNeon, sideWashNeon, softNeon, zeroNeon, true);
            drawNeonFaceFrame(quadVc, entry, bx, by + 1.0f + eps, bz, 1, 0, 0, 0, 0, 1,
                    coreEdgeColor, frameNeon, topWashNeon, softNeon, zeroNeon, false);
            drawNeonFaceFrame(quadVc, entry, bx, by - eps, bz, 1, 0, 0, 0, 0, 1,
                    coreEdgeColor, frameNeon, sideWashNeon, softNeon, zeroNeon, false);

            drawOutward3DBloomHalo(quadVc, entry, bx, by, bz, frameNeon, floorHaloNeon, zeroNeon);
        }

        // Pass 2: Colored Neon Cube Edges (no stark white wireframe lines)
        {
            VertexConsumer lineVc = vertexConsumers.getBuffer(RenderLayers.lines());
            MatrixStack.Entry entry = matrices.peek();
            float eCore = 0.0035f;
            drawBoxLines(lineVc, entry,
                    bx - eCore, by - eCore, bz - eCore,
                    bx + 1.0f + eCore, by + 1.0f + eCore, bz + 1.0f + eCore,
                    coreEdgeColor, 2.4f);
            float eAura = 0.011f;
            drawBoxLines(lineVc, entry,
                    bx - eAura, by - eAura, bz - eAura,
                    bx + 1.0f + eAura, by + 1.0f + eAura, bz + 1.0f + eAura,
                    color.argb((int) (125 * intensity)), 1.6f);
        }

        // Pass 3: 4 Side-Face Glowing Pitch Emblems (vivid note color, never bleached to yellow)
        renderFourSidePitchEmblems(
                matrices, vertexConsumers, textRenderer, camPos, pos, noteName,
                mixWhiteArgb(baseRgb, 0.28f, (int) (255 * intensity)),
                color.argb((int) (230 * intensity)),
                color.argb((int) (185 * intensity))
        );
    }

    private static void drawNeonFaceFrame(
            VertexConsumer vc,
            MatrixStack.Entry entry,
            float ox, float oy, float oz,
            float ux, float uy, float uz,
            float vx, float vy, float vz,
            int coreEdgeColor,
            int frameNeon,
            int faceWashNeon,
            int softNeon,
            int zeroNeon,
            boolean withCenterPlaque
    ) {
        drawFaceRingGradient(vc, entry, ox, oy, oz, ux, uy, uz, vx, vy, vz, 0.0f, 0.08f, coreEdgeColor, frameNeon);
        drawFaceRingGradient(vc, entry, ox, oy, oz, ux, uy, uz, vx, vy, vz, 0.08f, 0.20f, softNeon, faceWashNeon);
        // Subtle full-face colored glow wash across the center (wood lattice stays clearly visible beneath!)
        drawFaceRectGradient(vc, entry, ox, oy, oz, ux, uy, uz, vx, vy, vz, 0.20f, 0.20f, 0.80f, 0.80f, faceWashNeon, faceWashNeon);

        float toothIn0 = 0.08f;
        float toothIn1 = 0.145f;
        int numTeeth = 5;
        for (int i = 0; i < numTeeth; i++) {
            float s0 = 0.14f + i * 0.155f;
            float s1 = s0 + 0.075f;
            drawFaceRectGradient(vc, entry, ox, oy, oz, ux, uy, uz, vx, vy, vz, s0, toothIn0, s1, toothIn1, coreEdgeColor, frameNeon);
            drawFaceRectGradient(vc, entry, ox, oy, oz, ux, uy, uz, vx, vy, vz, s0, 1.0f - toothIn1, s1, 1.0f - toothIn0, frameNeon, coreEdgeColor);
            drawFaceRectGradient(vc, entry, ox, oy, oz, ux, uy, uz, vx, vy, vz, toothIn0, s0, toothIn1, s1, coreEdgeColor, frameNeon);
            drawFaceRectGradient(vc, entry, ox, oy, oz, ux, uy, uz, vx, vy, vz, 1.0f - toothIn1, s0, 1.0f - toothIn0, s1, frameNeon, coreEdgeColor);
        }

        if (withCenterPlaque) {
            drawFaceRingGradient(vc, entry, ox, oy, oz, ux, uy, uz, vx, vy, vz, 0.22f, 0.255f, frameNeon, coreEdgeColor);
            drawFaceRingGradient(vc, entry, ox, oy, oz, ux, uy, uz, vx, vy, vz, 0.255f, 0.285f, coreEdgeColor, zeroNeon);
        }
    }

    private static void drawFaceRingGradient(
            VertexConsumer vc,
            MatrixStack.Entry entry,
            float ox, float oy, float oz,
            float ux, float uy, float uz,
            float vx, float vy, float vz,
            float outerInset,
            float innerInset,
            int cOuter,
            int cInner
    ) {
        float u0 = outerInset, u1 = 1.0f - outerInset;
        float v0 = outerInset, v1 = 1.0f - outerInset;
        float iu0 = innerInset, iu1 = 1.0f - innerInset;
        float iv0 = innerInset, iv1 = 1.0f - innerInset;

        emitFaceQuad(vc, entry, ox, oy, oz, ux, uy, uz, vx, vy, vz, u0, v0, cOuter, u1, v0, cOuter, iu1, iv0, cInner, iu0, iv0, cInner);
        emitFaceQuad(vc, entry, ox, oy, oz, ux, uy, uz, vx, vy, vz, iu0, iv1, cInner, iu1, iv1, cInner, u1, v1, cOuter, u0, v1, cOuter);
        emitFaceQuad(vc, entry, ox, oy, oz, ux, uy, uz, vx, vy, vz, u0, v0, cOuter, iu0, iv0, cInner, iu0, iv1, cInner, u0, v1, cOuter);
        emitFaceQuad(vc, entry, ox, oy, oz, ux, uy, uz, vx, vy, vz, iu1, iv0, cInner, u1, v0, cOuter, u1, v1, cOuter, iu1, iv1, cInner);
    }

    private static void drawFaceRectGradient(
            VertexConsumer vc,
            MatrixStack.Entry entry,
            float ox, float oy, float oz,
            float ux, float uy, float uz,
            float vx, float vy, float vz,
            float u0, float v0, float u1, float v1,
            int c0, int c1
    ) {
        emitFaceQuad(vc, entry, ox, oy, oz, ux, uy, uz, vx, vy, vz, u0, v0, c0, u1, v0, c0, u1, v1, c1, u0, v1, c1);
    }

    private static void emitFaceQuad(
            VertexConsumer vc,
            MatrixStack.Entry entry,
            float ox, float oy, float oz,
            float ux, float uy, float uz,
            float vx, float vy, float vz,
            float uA, float vA, int cA,
            float uB, float vB, int cB,
            float uC, float vC, int cC,
            float uD, float vD, int cD
    ) {
        float ax = ox + uA * ux + vA * vx, ay = oy + uA * uy + vA * vy, az = oz + uA * uz + vA * vz;
        float bx = ox + uB * ux + vB * vx, by = oy + uB * uy + vB * vy, bz = oz + uB * uz + vB * vz;
        float cx = ox + uC * ux + vC * vx, cy = oy + uC * uy + vC * vy, cz = oz + uC * uz + vC * vz;
        float dx = ox + uD * ux + vD * vx, dy = oy + uD * uy + vD * vy, dz = oz + uD * uz + vD * vz;

        emitGlowQuadDoubleSided(vc, entry, ax, ay, az, cA, bx, by, bz, cB, cx, cy, cz, cC, dx, dy, dz, cD);
    }

    private static void drawOutward3DBloomHalo(
            VertexConsumer vc,
            MatrixStack.Entry entry,
            float bx, float by, float bz,
            int frameNeon,
            int floorHaloNeon,
            int zeroNeon
    ) {
        float reach = 0.16f;
        drawOutwardSkirt(vc, entry, bx, by + 1.003f, bz, 1, 0, 0, 0, 0, 1, reach, frameNeon, zeroNeon);
        // Colored floor halo casts vibrant note hue onto surrounding ground without vanilla yellow blocklight
        drawOutwardSkirt(vc, entry, bx, by + 0.006f, bz, 1, 0, 0, 0, 0, 1, 0.42f, floorHaloNeon, zeroNeon);
        drawOutwardSkirt(vc, entry, bx, by, bz - 0.003f, 1, 0, 0, 0, 1, 0, reach, frameNeon, zeroNeon);
        drawOutwardSkirt(vc, entry, bx, by, bz + 1.003f, 1, 0, 0, 0, 1, 0, reach, frameNeon, zeroNeon);
        drawOutwardSkirt(vc, entry, bx - 0.003f, by, bz, 0, 0, 1, 0, 1, 0, reach, frameNeon, zeroNeon);
        drawOutwardSkirt(vc, entry, bx + 1.003f, by, bz, 0, 0, 1, 0, 1, 0, reach, frameNeon, zeroNeon);
    }

    private static void drawOutwardSkirt(
            VertexConsumer vc,
            MatrixStack.Entry entry,
            float ox, float oy, float oz,
            float ux, float uy, float uz,
            float vx, float vy, float vz,
            float reach,
            int cInner,
            int cOuter
    ) {
        drawFaceRingGradient(vc, entry, ox, oy, oz, ux, uy, uz, vx, vy, vz, -reach, 0.0f, cOuter, cInner);
    }

    private static void renderFourSidePitchEmblems(
            MatrixStack matrices,
            VertexConsumerProvider vertexConsumers,
            TextRenderer textRenderer,
            Vec3d camPos,
            BlockPos pos,
            String noteName,
            int coreTextColor,
            int brightNeon,
            int haloNeon
    ) {
        float cx = (float) (pos.getX() + 0.5 - camPos.x);
        float cy = (float) (pos.getY() + 0.5 - camPos.y);
        float cz = (float) (pos.getZ() + 0.5 - camPos.z);

        float[] faceOffsetsX = {0.0f, 0.0f, -0.506f, 0.506f};
        float[] faceOffsetsZ = {-0.506f, 0.506f, 0.0f, 0.0f};
        float[] faceYaws = {180.0f, 0.0f, -90.0f, 90.0f};

        for (int side = 0; side < 4; side++) {
            matrices.push();
            matrices.translate(cx + faceOffsetsX[side], cy, cz + faceOffsetsZ[side]);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(faceYaws[side]));

            float baseScale = 0.032f;
            matrices.scale(baseScale, -baseScale, baseScale);
            float textW = textRenderer.getWidth(noteName);
            float x0 = -textW / 2.0f;
            float y0 = -4.0f;

            Matrix4f mat = matrices.peek().getPositionMatrix();

            float haloShift = 0.55f;
            textRenderer.draw(noteName, x0 - haloShift, y0, haloNeon, false, mat, vertexConsumers, TextRenderer.TextLayerType.POLYGON_OFFSET, 0x00000000, FULL_BRIGHT_LIGHT);
            textRenderer.draw(noteName, x0 + haloShift, y0, haloNeon, false, mat, vertexConsumers, TextRenderer.TextLayerType.POLYGON_OFFSET, 0x00000000, FULL_BRIGHT_LIGHT);
            textRenderer.draw(noteName, x0, y0 - haloShift, brightNeon, false, mat, vertexConsumers, TextRenderer.TextLayerType.POLYGON_OFFSET, 0x00000000, FULL_BRIGHT_LIGHT);
            textRenderer.draw(noteName, x0, y0 + haloShift, brightNeon, false, mat, vertexConsumers, TextRenderer.TextLayerType.POLYGON_OFFSET, 0x00000000, FULL_BRIGHT_LIGHT);

            textRenderer.draw(noteName, x0, y0, coreTextColor, false, mat, vertexConsumers, TextRenderer.TextLayerType.NORMAL, 0x00000000, FULL_BRIGHT_LIGHT);

            matrices.pop();
        }
    }

    private static void renderTopFaceOverlay(
            MatrixStack matrices,
            VertexConsumerProvider vertexConsumers,
            TextRenderer textRenderer,
            Vec3d camPos,
            BlockPos pos,
            NoteBlockData data,
            BlockState state,
            boolean isGlowing
    ) {
        RainbowColor color = data.glowColor();
        boolean vanilla = NoteBlockStateManager.isVanillaSoundEnabled();

        float bx = (float) (pos.getX() - camPos.x);
        float by = (float) (pos.getY() - camPos.y);
        float bz = (float) (pos.getZ() - camPos.z);

        if (!isGlowing) {
            VertexConsumer quadVc = vertexConsumers.getBuffer(glowQuadLayer());
            MatrixStack.Entry entry = matrices.peek();
            int edgeColor = color.argb(0x4A);
            int innerColor = color.argb(0x00);
            drawFaceRingGradient(quadVc, entry, bx, by + 1.002f, bz, 1, 0, 0, 0, 0, 1, 0.02f, 0.22f, edgeColor, innerColor);
        }

        double dx = (pos.getX() + 0.5) - camPos.x;
        double dz = (pos.getZ() + 0.5) - camPos.z;
        float yawDeg;
        if (Math.abs(dx) > Math.abs(dz)) {
            yawDeg = dx > 0 ? 90.0f : -90.0f;
        } else {
            yawDeg = dz > 0 ? 0.0f : 180.0f;
        }

        matrices.push();
        matrices.translate(pos.getX() + 0.5 - camPos.x, pos.getY() + 1.006 - camPos.y, pos.getZ() + 0.5 - camPos.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-yawDeg));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0f));

        matrices.push();
        matrices.translate(0.0f, -0.26f, 0.0f);
        float iconScale = 0.021f;
        matrices.scale(iconScale, iconScale, iconScale);
        String noteSymbol = isGlowing ? "♫ ♪ ♫" : "♪ " + color.shortName() + " ♪";
        float symW = textRenderer.getWidth(noteSymbol);
        Matrix4f symMat = matrices.peek().getPositionMatrix();
        textRenderer.draw(
                noteSymbol, -symW / 2.0f, -4.0f,
                isGlowing ? mixWhiteArgb(color.rgb(), 0.26f, 255) : color.argb(0xFF),
                false, symMat, vertexConsumers, TextRenderer.TextLayerType.POLYGON_OFFSET, 0x00000000, FULL_BRIGHT_LIGHT
        );
        matrices.pop();

        matrices.push();
        matrices.translate(0.0f, -0.02f, 0.0f);
        float textScale = 0.012f;
        matrices.scale(textScale, textScale, textScale);
        String instLine = vanilla ? "原版·" + VanillaNote.instrumentName(state.get(NoteBlock.INSTRUMENT))
                : GmInstruments.getOrDefault(data.instrumentId()).shortLabel();
        float instW = textRenderer.getWidth(instLine);
        Matrix4f instMat = matrices.peek().getPositionMatrix();
        textRenderer.draw(
                instLine, -instW / 2.0f, -4.0f, 0xFFFFFFFF,
                false, instMat, vertexConsumers, TextRenderer.TextLayerType.POLYGON_OFFSET, 0x44000000, FULL_BRIGHT_LIGHT
        );
        matrices.pop();

        matrices.push();
        matrices.translate(0.0f, 0.19f, 0.0f);
        float pitchScale = 0.013f;
        matrices.scale(pitchScale, pitchScale, pitchScale);
        String pitchLine = "音高: " + (vanilla ? VanillaNote.pitchLabel(state)
                : GmInstruments.formatShortPitch(data.instrumentId(), data.midiNote()));
        float pitchW = textRenderer.getWidth(pitchLine);
        Matrix4f pitchMat = matrices.peek().getPositionMatrix();
        textRenderer.draw(
                pitchLine, -pitchW / 2.0f, -4.0f, 0xFFFFE066,
                false, pitchMat, vertexConsumers, TextRenderer.TextLayerType.POLYGON_OFFSET, 0x44000000, FULL_BRIGHT_LIGHT
        );
        matrices.pop();

        int pLinkCount = data.nextPositions().size();
        boolean hasStaff = data.staffNextPos() != null;
        if (pLinkCount > 0 || hasStaff) {
            matrices.push();
            matrices.translate(0.0f, 0.36f, 0.0f);
            float linkScale = 0.0095f;
            matrices.scale(linkScale, linkScale, linkScale);
            String linkLine = (pLinkCount > 0 ? "粒(" + pLinkCount + "/1) 速" + data.particleSpeed() + " " : "")
                    + (hasStaff ? "🎼谱" : "");
            float linkW = textRenderer.getWidth(linkLine);
            Matrix4f linkMat = matrices.peek().getPositionMatrix();
            textRenderer.draw(
                    linkLine, -linkW / 2.0f, -4.0f, color.argb(0xFF),
                    false, linkMat, vertexConsumers, TextRenderer.TextLayerType.POLYGON_OFFSET, 0x00000000, FULL_BRIGHT_LIGHT
            );
            matrices.pop();
        }

        matrices.pop();
    }

    private static void renderWoodenSwordLinkGuide(
            MatrixStack matrices,
            VertexConsumerProvider vertexConsumers,
            Vec3d camPos,
            BlockPos fromPos,
            BlockPos toPos,
            NoteBlockData data,
            int slotIndex
    ) {
        Vec3d start = new Vec3d(fromPos.getX() + 0.5, fromPos.getY() + 1.05, fromPos.getZ() + 0.5);
        Vec3d end = new Vec3d(toPos.getX() + 0.5, toPos.getY() + 1.05, toPos.getZ() + 0.5);
        int laneMode = NoteBlockStateManager.getLaneMode(fromPos, toPos);

        VertexConsumer lineVc = vertexConsumers.getBuffer(RenderLayers.lines());
        MatrixStack.Entry entry = matrices.peek();

        int steps = 32;
        int baseLineColor = (slotIndex == 0)
                ? data.glowColor().argb(215)
                : mixWhiteArgb(data.glowColor().rgb(), 0.25f, 215);
        int arrowColor = mixWhiteArgb(data.glowColor().rgb(), 0.45f, 245);

        for (int s = 0; s < data.curveType().strandCount(); s++) {
            for (int i = 0; i < steps; i++) {
                double t0 = (double) i / steps;
                double t1 = (double) (i + 1) / steps;
                Vec3d p0 = data.curveType().evaluate(start, end, data.curveDirection(), t0, s, laneMode);
                Vec3d p1 = data.curveType().evaluate(start, end, data.curveDirection(), t1, s, laneMode);
                drawLineSegment(lineVc, entry, camPos, p0, p1, baseLineColor, 2.4f);
            }

            double[] arrowTs = {0.35, 0.70};
            for (double at : arrowTs) {
                Vec3d tip = data.curveType().evaluate(start, end, data.curveDirection(), at, s, laneMode);
                Vec3d prev = data.curveType().evaluate(start, end, data.curveDirection(), Math.max(0.0, at - 0.045), s, laneMode);
                drawArrowWings(lineVc, entry, camPos, prev, tip, arrowColor, 2.8f);
            }
        }
    }

    private static void renderStoneSwordLinkGuide(
            MatrixStack matrices,
            VertexConsumerProvider vertexConsumers,
            Vec3d camPos,
            BlockPos fromPos,
            BlockPos toPos
    ) {
        Vec3d start = staffAnchor(fromPos);
        Vec3d end = staffAnchor(toPos);

        VertexConsumer lineVc = vertexConsumers.getBuffer(RenderLayers.lines());
        MatrixStack.Entry entry = matrices.peek();

        int steps = 20;
        for (int i = 0; i < steps; i++) {
            if (i % 2 == 1) continue;
            double t0 = (double) i / steps;
            double t1 = (double) (i + 1) / steps;
            drawLineSegment(lineVc, entry, camPos, start.lerp(end, t0), start.lerp(end, t1), 0xEE33EEFF, 3.0f);
        }
        drawArrowWings(lineVc, entry, camPos, start.lerp(end, 0.45), start.lerp(end, 0.55), 0xFFCCF8FF, 3.2f);
    }

    private static void drawArrowWings(
            VertexConsumer lineVc,
            MatrixStack.Entry entry,
            Vec3d camPos,
            Vec3d prev,
            Vec3d tip,
            int arrowColor,
            float width
    ) {
        Vec3d dir = tip.subtract(prev);
        if (dir.lengthSquared() <= 1e-5) return;
        Vec3d forward = dir.normalize();
        Vec3d side = new Vec3d(-forward.z, 0.0, forward.x);
        if (side.lengthSquared() < 1e-4) {
            side = new Vec3d(1.0, 0.0, 0.0);
        } else {
            side = side.normalize();
        }
        Vec3d wingLeft = tip.subtract(forward.multiply(0.18)).add(side.multiply(0.10));
        Vec3d wingRight = tip.subtract(forward.multiply(0.18)).subtract(side.multiply(0.10));
        drawLineSegment(lineVc, entry, camPos, tip, wingLeft, arrowColor, width);
        drawLineSegment(lineVc, entry, camPos, tip, wingRight, arrowColor, width);
    }

    private static void renderPendingStartHighlight(
            MatrixStack matrices,
            VertexConsumerProvider vertexConsumers,
            Vec3d camPos,
            BlockPos pos,
            int argbColor
    ) {
        float x = (float) (pos.getX() - camPos.x);
        float y = (float) (pos.getY() - camPos.y);
        float z = (float) (pos.getZ() - camPos.z);
        float e = 0.015f;
        VertexConsumer lineVc = vertexConsumers.getBuffer(RenderLayers.lines());
        drawBoxLines(lineVc, matrices.peek(), x - e, y - e, z - e, x + 1.0f + e, y + 1.0f + e, z + 1.0f + e, argbColor, 3.5f);
    }

    private static void drawHorizontalRingQuads(
            VertexConsumer quadVc,
            MatrixStack.Entry entry,
            float cx, float cy, float cz,
            float radius, float thickness,
            int quadColor
    ) {
        int segments = 24;
        float rIn = Math.max(0.01f, radius - thickness * 0.5f);
        float rOut = radius + thickness * 0.5f;

        for (int i = 0; i < segments; i++) {
            double a0 = (2.0 * Math.PI * i) / segments;
            double a1 = (2.0 * Math.PI * (i + 1)) / segments;
            float cos0 = (float) Math.cos(a0);
            float sin0 = (float) Math.sin(a0);
            float cos1 = (float) Math.cos(a1);
            float sin1 = (float) Math.sin(a1);

            float x0In = cx + cos0 * rIn, z0In = cz + sin0 * rIn;
            float x0Out = cx + cos0 * rOut, z0Out = cz + sin0 * rOut;
            float x1Out = cx + cos1 * rOut, z1Out = cz + sin1 * rOut;
            float x1In = cx + cos1 * rIn, z1In = cz + sin1 * rIn;

            emitGlowQuadDoubleSided(quadVc, entry,
                    x0In, cy, z0In, quadColor,
                    x0Out, cy, z0Out, quadColor,
                    x1Out, cy, z1Out, quadColor,
                    x1In, cy, z1In, quadColor);
        }
    }

    private static void drawHorizontalRingLines(
            VertexConsumer lineVc,
            MatrixStack.Entry entry,
            float cx, float cy, float cz,
            float radius,
            int lineColor
    ) {
        int segments = 24;
        for (int i = 0; i < segments; i++) {
            double a0 = (2.0 * Math.PI * i) / segments;
            double a1 = (2.0 * Math.PI * (i + 1)) / segments;
            float lx0 = cx + (float) Math.cos(a0) * radius;
            float lz0 = cz + (float) Math.sin(a0) * radius;
            float lx1 = cx + (float) Math.cos(a1) * radius;
            float lz1 = cz + (float) Math.sin(a1) * radius;
            drawRawLine(lineVc, entry, lx0, cy, lz0, lx1, cy, lz1, lineColor, 2.5f);
        }
    }

    private static void drawBoxLines(
            VertexConsumer vc,
            MatrixStack.Entry entry,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            int color,
            float width
    ) {
        drawRawLine(vc, entry, x1, y1, z1, x2, y1, z1, color, width);
        drawRawLine(vc, entry, x2, y1, z1, x2, y1, z2, color, width);
        drawRawLine(vc, entry, x2, y1, z2, x1, y1, z2, color, width);
        drawRawLine(vc, entry, x1, y1, z2, x1, y1, z1, color, width);

        drawRawLine(vc, entry, x1, y2, z1, x2, y2, z1, color, width);
        drawRawLine(vc, entry, x2, y2, z1, x2, y2, z2, color, width);
        drawRawLine(vc, entry, x2, y2, z2, x1, y2, z2, color, width);
        drawRawLine(vc, entry, x1, y2, z2, x1, y2, z1, color, width);

        drawRawLine(vc, entry, x1, y1, z1, x1, y2, z1, color, width);
        drawRawLine(vc, entry, x2, y1, z1, x2, y2, z1, color, width);
        drawRawLine(vc, entry, x2, y1, z2, x2, y2, z2, color, width);
        drawRawLine(vc, entry, x1, y1, z2, x1, y2, z2, color, width);
    }

    private static void drawLineSegment(
            VertexConsumer vc,
            MatrixStack.Entry entry,
            Vec3d camPos,
            Vec3d p0,
            Vec3d p1,
            int color,
            float width
    ) {
        drawRawLine(
                vc, entry,
                (float) (p0.x - camPos.x), (float) (p0.y - camPos.y), (float) (p0.z - camPos.z),
                (float) (p1.x - camPos.x), (float) (p1.y - camPos.y), (float) (p1.z - camPos.z),
                color, width
        );
    }

    private static void drawRawLine(
            VertexConsumer vc,
            MatrixStack.Entry entry,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            int color,
            float width
    ) {
        Vector3f normal = new Vector3f(x2 - x1, y2 - y1, z2 - z1);
        if (normal.lengthSquared() > 1e-6f) {
            normal.normalize();
        } else {
            normal.set(0.0f, 1.0f, 0.0f);
        }
        vc.vertex(entry, x1, y1, z1).color(color).normal(entry, normal).lineWidth(width);
        vc.vertex(entry, x2, y2, z2).color(color).normal(entry, normal).lineWidth(width);
    }
}
