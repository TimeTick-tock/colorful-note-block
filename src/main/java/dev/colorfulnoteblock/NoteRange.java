package dev.colorfulnoteblock;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

import java.util.Map;

/**
 * Absolute pitches 0–72 are F#1 through F#7, one file per semitone.
 * Without a marker, each instrument keeps its vanilla two-octave window.
 * A concrete block beside the note block moves that window anywhere in the six octaves.
 */
public final class NoteRange {
    public static final int MAX_INDEX = 72;

    private static final Map<Block, Integer> OCTAVE_MARKERS = Map.of(
            Blocks.WHITE_CONCRETE, 0,
            Blocks.ORANGE_CONCRETE, 1,
            Blocks.MAGENTA_CONCRETE, 2,
            Blocks.LIGHT_BLUE_CONCRETE, 3,
            Blocks.YELLOW_CONCRETE, 4,
            Blocks.LIME_CONCRETE, 5
    );

    private NoteRange() {
    }

    public static int vanillaBase(String instrument) {
        return switch (instrument) {
            case "bass", "didgeridoo" -> 0;
            case "guitar" -> 12;
            case "flute", "cow_bell" -> 36;
            case "bell", "chime", "xylophone" -> 48;
            default -> 24;
        };
    }

    public static int markedOctave(World world, BlockPos noteBlockPos) {
        for (Direction direction : Direction.Type.HORIZONTAL) {
            BlockState state = world.getBlockState(noteBlockPos.offset(direction));
            Integer octave = OCTAVE_MARKERS.get(state.getBlock());
            if (octave != null) {
                return octave;
            }
        }
        return -1;
    }

    public static int resolve(String instrument, int note) {
        return clamp(vanillaBase(instrument) + note);
    }

    public static int resolve(String instrument, int note, World world, BlockPos noteBlockPos) {
        int marked = markedOctave(world, noteBlockPos);
        int base = marked >= 0 ? marked * 12 : vanillaBase(instrument);
        return clamp(base + note);
    }

    private static int clamp(int index) {
        if (index < 0) {
            return 0;
        }
        return Math.min(index, MAX_INDEX);
    }
}
