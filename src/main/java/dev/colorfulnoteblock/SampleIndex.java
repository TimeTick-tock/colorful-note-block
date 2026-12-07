package dev.colorfulnoteblock;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Tracks all available instrument/midiNote sample keys (both JAR-bundled built-in samples
 * and optional external override .ogg files).
 */
public final class SampleIndex {
    private static volatile Set<String> builtIn = Set.of();
    private static volatile Set<String> present = Set.of();
    private static volatile boolean builtInLoaded = false;

    private SampleIndex() {
    }

    public static synchronized int loadBuiltIn() {
        if (builtInLoaded) {
            return builtIn.size();
        }
        String resourcePath = "/assets/" + SampledNotesMod.MOD_ID + "/sample_durations.json";
        try (InputStream is = SampleIndex.class.getResourceAsStream(resourcePath)) {
            if (is != null) {
                try (InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                    JsonObject obj = JsonParser.parseReader(reader).getAsJsonObject();
                    Set<String> keys = new HashSet<>(obj.size() + 64);
                    for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                        keys.add(entry.getKey());
                    }
                    builtIn = Collections.unmodifiableSet(keys);
                    Set<String> merged = new HashSet<>(present);
                    merged.addAll(builtIn);
                    present = Collections.unmodifiableSet(merged);
                    builtInLoaded = true;
                    return builtIn.size();
                }
            }
        } catch (Exception e) {
            SampledNotesMod.LOGGER.warn("加载内置采样索引失败", e);
        }
        builtInLoaded = true;
        return builtIn.size();
    }

    public static Set<String> builtInKeys() {
        if (!builtInLoaded) {
            loadBuiltIn();
        }
        return builtIn;
    }

    public static void replaceWithExtra(Set<String> extraKeys) {
        if (!builtInLoaded) {
            loadBuiltIn();
        }
        Set<String> merged = new HashSet<>(builtIn.size() + extraKeys.size() + 16);
        merged.addAll(builtIn);
        merged.addAll(extraKeys);
        present = Collections.unmodifiableSet(merged);
    }

    public static boolean has(String instrument, int note) {
        if (!builtInLoaded) {
            loadBuiltIn();
        }
        return present.contains(key(instrument, note));
    }

    public static int size() {
        if (!builtInLoaded) {
            loadBuiltIn();
        }
        return present.size();
    }

    public static String key(String instrument, int note) {
        return instrument + "/" + note;
    }
}
