package dev.colorfulnoteblock;

import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Per-NoteBlock persistent configuration and runtime state.
 * - Particle link (Wooden Sword): 1 outgoing + 1 incoming
 * - Musical Staff link (Stone Sword): independent 1 outgoing + 1 incoming (staffNextPos)
 * - Configurable particle density (1..20), particle speed (1..20), and Musical Staff visibility.
 */
public final class NoteBlockData {
    public static final int MAX_OUTGOING_LINKS = 1;
    public static final int MAX_INCOMING_LINKS = 1;

    private String instrumentId;
    private int midiNote;
    private boolean customInstrument;
    private RainbowColor glowColor;
    private CurveType curveType;
    private CurveDirection curveDirection;
    private NoteParticleType particleType;
    private int particleDensity;
    private int particleSpeed;
    private boolean staffMode;
    private final List<BlockPos> nextPositions = new ArrayList<>(MAX_OUTGOING_LINKS);
    private BlockPos staffNextPos;

    public NoteBlockData(
            String instrumentId,
            int midiNote,
            boolean customInstrument,
            RainbowColor glowColor,
            CurveType curveType,
            CurveDirection curveDirection,
            NoteParticleType particleType,
            int particleDensity,
            int particleSpeed,
            boolean staffMode,
            List<BlockPos> nextPositions,
            BlockPos staffNextPos
    ) {
        this.instrumentId = GmInstruments.getOrDefault(instrumentId).id();
        this.midiNote = GmInstruments.clampPitch(this.instrumentId, midiNote);
        this.customInstrument = customInstrument;
        this.glowColor = glowColor != null ? glowColor : RainbowColor.randomOneSeventh();
        this.curveType = curveType != null ? curveType : CurveType.PARABOLA;
        this.curveDirection = curveDirection != null ? curveDirection : CurveDirection.UP;
        this.particleType = particleType != null ? particleType : NoteParticleType.STARLIGHT_COMET;
        this.particleDensity = NoteParticleType.clampDensity(particleDensity);
        this.particleSpeed = NoteParticleType.clampSpeed(particleSpeed);
        this.staffMode = staffMode;
        setNextPositions(nextPositions);
        this.staffNextPos = staffNextPos != null ? staffNextPos.toImmutable() : null;
    }

    public static NoteBlockData createDefault(String initialInstrumentId) {
        String inst = GmInstruments.getOrDefault(initialInstrumentId).id();
        return new NoteBlockData(
                inst,
                GmInstruments.DEFAULT_PITCH,
                false,
                RainbowColor.randomOneSeventh(),
                CurveType.PARABOLA,
                CurveDirection.UP,
                NoteParticleType.STARLIGHT_COMET,
                NoteParticleType.DEFAULT_DENSITY,
                NoteParticleType.DEFAULT_SPEED,
                true,
                Collections.emptyList(),
                null
        );
    }

    public NoteBlockData copy() {
        return new NoteBlockData(
                instrumentId,
                midiNote,
                customInstrument,
                glowColor,
                curveType,
                curveDirection,
                particleType,
                particleDensity,
                particleSpeed,
                staffMode,
                nextPositions,
                staffNextPos
        );
    }

    public String instrumentId() {
        return instrumentId;
    }

    public void setInstrumentId(String instrumentId, boolean custom) {
        this.instrumentId = GmInstruments.getOrDefault(instrumentId).id();
        this.midiNote = GmInstruments.clampPitch(this.instrumentId, this.midiNote);
        this.customInstrument = custom;
    }

    public int midiNote() {
        return midiNote;
    }

    public void setMidiNote(int midiNote) {
        this.midiNote = GmInstruments.clampPitch(this.instrumentId, midiNote);
    }

    public boolean customInstrument() {
        return customInstrument;
    }

    public void setCustomInstrument(boolean customInstrument) {
        this.customInstrument = customInstrument;
    }

    public RainbowColor glowColor() {
        return glowColor;
    }

    public void setGlowColor(RainbowColor glowColor) {
        if (glowColor != null) {
            this.glowColor = glowColor;
        }
    }

    public CurveType curveType() {
        return curveType;
    }

    public void setCurveType(CurveType curveType) {
        if (curveType != null) {
            this.curveType = curveType;
        }
    }

    public CurveDirection curveDirection() {
        return curveDirection;
    }

    public void setCurveDirection(CurveDirection curveDirection) {
        if (curveDirection != null) {
            this.curveDirection = curveDirection;
        }
    }

    public NoteParticleType particleType() {
        return particleType;
    }

    public void setParticleType(NoteParticleType particleType) {
        if (particleType != null) {
            this.particleType = particleType;
        }
    }

    public int particleDensity() {
        return particleDensity;
    }

    public void setParticleDensity(int particleDensity) {
        this.particleDensity = NoteParticleType.clampDensity(particleDensity);
    }

    public int particleSpeed() {
        return particleSpeed;
    }

    public void setParticleSpeed(int particleSpeed) {
        this.particleSpeed = NoteParticleType.clampSpeed(particleSpeed);
    }

    public boolean staffMode() {
        return staffMode;
    }

    public void setStaffMode(boolean staffMode) {
        this.staffMode = staffMode;
    }

    // ---- Particle trajectory link (Wooden Sword, 1-to-1) ----

    public List<BlockPos> nextPositions() {
        return Collections.unmodifiableList(nextPositions);
    }

    public BlockPos nextPos() {
        return nextPositions.isEmpty() ? null : nextPositions.getFirst();
    }

    public BlockPos nextPosAt(int slot) {
        if (slot < 0 || slot >= nextPositions.size()) {
            return null;
        }
        return nextPositions.get(slot);
    }

    public boolean hasLinkTo(BlockPos target) {
        return target != null && nextPositions.contains(target);
    }

    public boolean addLink(BlockPos target) {
        if (target == null) {
            return false;
        }
        BlockPos imm = target.toImmutable();
        if (nextPositions.contains(imm)) {
            return false;
        }
        if (nextPositions.size() >= MAX_OUTGOING_LINKS) {
            return false;
        }
        nextPositions.add(imm);
        return true;
    }

    public boolean removeLink(BlockPos target) {
        if (target == null) {
            return false;
        }
        return nextPositions.remove(target);
    }

    public void clearLinks() {
        nextPositions.clear();
    }

    public void setNextPositions(List<BlockPos> positions) {
        nextPositions.clear();
        if (positions == null) {
            return;
        }
        for (BlockPos p : positions) {
            if (p != null) {
                BlockPos imm = p.toImmutable();
                if (!nextPositions.contains(imm) && nextPositions.size() < MAX_OUTGOING_LINKS) {
                    nextPositions.add(imm);
                }
            }
        }
    }

    // ---- Musical Staff track link (Stone Sword, 1-to-1) ----

    public BlockPos staffNextPos() {
        return staffNextPos;
    }

    public boolean hasStaffLinkTo(BlockPos target) {
        return target != null && target.equals(this.staffNextPos);
    }

    public void setStaffNextPos(BlockPos target) {
        this.staffNextPos = target != null ? target.toImmutable() : null;
    }

    public void clearStaffLink() {
        this.staffNextPos = null;
    }
}
