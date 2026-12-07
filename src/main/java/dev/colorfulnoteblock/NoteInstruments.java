package dev.colorfulnoteblock;

import java.util.List;
import java.util.Set;

public final class NoteInstruments {
    /** Absolute pitches {@code 0.ogg}–{@code 72.ogg}: F#1 through F#7. */
    public static final int NOTE_COUNT = NoteRange.MAX_INDEX + 1;

    /**
     * Vanilla {@code block.note_block.<id>} instruments. Mob-head instruments are not included:
     * those sounds ignore the note value.
     */
    public static final List<String> IDS = List.of(
            "harp",
            "bass",
            "basedrum",
            "snare",
            "hat",
            "bell",
            "flute",
            "chime",
            "guitar",
            "xylophone",
            "iron_xylophone",
            "cow_bell",
            "didgeridoo",
            "bit",
            "banjo",
            "pling"
    );

    public static final Set<String> ID_SET = Set.copyOf(IDS);

    private NoteInstruments() {
    }
}
