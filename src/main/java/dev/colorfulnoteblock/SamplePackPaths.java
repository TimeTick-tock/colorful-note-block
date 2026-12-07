package dev.colorfulnoteblock;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

public final class SamplePackPaths {
    public static final String PACK_ID = "colorfulnoteblock_custom_samples";

    private SamplePackPaths() {
    }

    public static Path root() {
        return FabricLoader.getInstance().getConfigDir().resolve(SampledNotesMod.MOD_ID).resolve("pack");
    }

    public static Path notesDir() {
        return root().resolve("assets").resolve(SampledNotesMod.MOD_ID).resolve("sounds").resolve("notes");
    }

    public static Path resolveExternalOggFile(String instrumentId, int midiNote) {
        try {
            Path inPack = notesDir().resolve(instrumentId).resolve(midiNote + ".ogg");
            if (Files.isRegularFile(inPack)) {
                return inPack;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}
