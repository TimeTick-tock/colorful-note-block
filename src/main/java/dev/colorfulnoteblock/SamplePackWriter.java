package dev.colorfulnoteblock;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Loads the JAR-bundled built-in samples into SampleIndex & OggDurationReader, and optionally scans
 * config/colorfulnoteblock/pack for any user-supplied .ogg override files.
 * If no external override .ogg files exist, no external resource pack or sounds.json is written,
 * so the mod's bundled assets/colorfulnoteblock/sounds.json serves all 10,694 samples cleanly!
 */
public final class SamplePackWriter {
    private static final String PACK_MCMETA = """
            {
              "pack": {
                "description": "Colorful Note Block 自定义外部音频覆盖包",
                "pack_format": 64,
                "supported_formats": [15, 99],
                "min_format": 15,
                "max_format": 99
              }
            }
            """;

    private static volatile boolean hasExternalOverrides = false;

    private SamplePackWriter() {
    }

    public static boolean hasExternalOverrides() {
        return hasExternalOverrides;
    }

    public static synchronized int write() {
        SampleIndex.loadBuiltIn();
        OggDurationReader.loadBuiltInDurations();

        Path notes = SamplePackPaths.notesDir();
        if (!Files.isDirectory(notes)) {
            hasExternalOverrides = false;
            SampleIndex.replaceWithExtra(Set.of());
            return SampleIndex.size();
        }

        try {
            Set<String> allowedInstruments = new HashSet<>(NoteInstruments.ID_SET);
            for (GmInstruments.InstrumentEntry entry : GmInstruments.ALL) {
                allowedInstruments.add(entry.id());
            }

            Set<String> extraKeys = new HashSet<>();
            List<Path> instrumentDirs = new ArrayList<>();
            try (DirectoryStream<Path> ds = Files.newDirectoryStream(notes)) {
                for (Path entry : ds) {
                    if (Files.isDirectory(entry) && allowedInstruments.contains(entry.getFileName().toString())) {
                        instrumentDirs.add(entry);
                    }
                }
            }
            instrumentDirs.sort(Comparator.comparing(p -> p.getFileName().toString()));

            for (Path instDir : instrumentDirs) {
                String instrument = instDir.getFileName().toString();
                try (DirectoryStream<Path> oggStream = Files.newDirectoryStream(instDir, "*.ogg")) {
                    for (Path file : oggStream) {
                        String fileName = file.getFileName().toString();
                        try {
                            int note = Integer.parseInt(fileName.substring(0, fileName.length() - 4));
                            if (note >= 0 && note <= 127) {
                                extraKeys.add(SampleIndex.key(instrument, note));
                                OggDurationReader.overrideExternalDuration(instrument, note, file);
                            }
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
            }

            if (extraKeys.isEmpty()) {
                hasExternalOverrides = false;
                SampleIndex.replaceWithExtra(Set.of());
                return SampleIndex.size();
            }

            // Merge built-in + custom keys into override sounds.json so built-in sounds are never shadowed
            Set<String> allKeys = new HashSet<>(SampleIndex.builtInKeys());
            allKeys.addAll(extraKeys);
            List<String> sortedKeys = new ArrayList<>(allKeys);
            sortedKeys.sort(String::compareTo);

            StringBuilder json = new StringBuilder(1024 * 1024);
            json.append("{\n");
            boolean first = true;
            for (String k : sortedKeys) {
                int slash = k.indexOf('/');
                if (slash <= 0) continue;
                String instrument = k.substring(0, slash);
                String note = k.substring(slash + 1);
                if (!first) {
                    json.append(",\n");
                }
                first = false;
                json.append("  \"notes.").append(instrument).append('.').append(note).append("\": {\n");
                json.append("    \"category\": \"record\",\n");
                json.append("    \"subtitle\": \"subtitles.block.note_block.note\",\n");
                json.append("    \"sounds\": [{\"name\": \"").append(SampledNotesMod.MOD_ID).append(":notes/")
                        .append(instrument).append('/').append(note)
                        .append("\", \"stream\": false}]\n");
                json.append("  }");
            }
            json.append("\n}\n");

            Path root = SamplePackPaths.root();
            Files.writeString(root.resolve("pack.mcmeta"), PACK_MCMETA);
            Path soundsJson = root.resolve("assets").resolve(SampledNotesMod.MOD_ID).resolve("sounds.json");
            Files.createDirectories(soundsJson.getParent());
            Files.writeString(soundsJson, json.toString());

            hasExternalOverrides = true;
            SampleIndex.replaceWithExtra(extraKeys);
            return SampleIndex.size();
        } catch (IOException exception) {
            SampledNotesMod.LOGGER.error("扫描外部音频覆盖目录失败", exception);
            hasExternalOverrides = false;
            return SampleIndex.size();
        }
    }
}
