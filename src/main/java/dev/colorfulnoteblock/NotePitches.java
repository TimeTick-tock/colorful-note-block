package dev.colorfulnoteblock;

import net.minecraft.block.NoteBlock;

public final class NotePitches {
    private static final float[] PITCHES = new float[NoteInstruments.NOTE_COUNT];

    static {
        for (int note = 0; note < PITCHES.length; note++) {
            PITCHES[note] = NoteBlock.getNotePitch(note);
        }
    }

    private NotePitches() {
    }

    public static int match(float pitch) {
        for (int note = 0; note < PITCHES.length; note++) {
            if (Math.abs(pitch - PITCHES[note]) < 0.0005f) {
                return note;
            }
        }
        return -1;
    }
}
