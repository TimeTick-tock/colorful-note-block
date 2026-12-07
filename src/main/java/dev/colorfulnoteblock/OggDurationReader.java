package dev.colorfulnoteblock;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Provides the exact playback duration (ms) of every bundled or external .ogg sample.
 * Built-in durations are precomputed into sample_durations.json inside the mod JAR for instant O(1) lookup.
 */
public final class OggDurationReader {
    private static final Map<String, Integer> DURATION_MS_CACHE = new ConcurrentHashMap<>(12000);
    private static final int DEFAULT_DURATION_MS = 1200;
    private static volatile boolean builtInLoaded = false;

    private OggDurationReader() {
    }

    public static synchronized void loadBuiltInDurations() {
        if (builtInLoaded) {
            return;
        }
        String resourcePath = "/assets/" + SampledNotesMod.MOD_ID + "/sample_durations.json";
        try (InputStream is = OggDurationReader.class.getResourceAsStream(resourcePath)) {
            if (is != null) {
                try (InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                    JsonObject obj = JsonParser.parseReader(reader).getAsJsonObject();
                    for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                        try {
                            int ms = entry.getValue().getAsInt();
                            DURATION_MS_CACHE.putIfAbsent(entry.getKey(), Math.clamp(ms, 150, 15000));
                        } catch (Exception ignored) {
                        }
                    }
                }
            }
        } catch (Exception e) {
            SampledNotesMod.LOGGER.warn("加载内置音频时长索引失败", e);
        }
        builtInLoaded = true;
    }

    public static void overrideExternalDuration(String instrumentId, int midiNote, Path file) {
        int ms = computeDurationMsFromFile(file);
        if (ms > 0) {
            DURATION_MS_CACHE.put(SampleIndex.key(instrumentId, midiNote), ms);
        }
    }

    /**
     * Returns the exact duration of the sample in milliseconds.
     */
    public static int getDurationMs(String instrumentId, int midiNote) {
        if (!builtInLoaded) {
            loadBuiltInDurations();
        }
        String key = SampleIndex.key(instrumentId, midiNote);
        Integer cached = DURATION_MS_CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        return DURATION_MS_CACHE.computeIfAbsent(key, k -> computeDurationMs(instrumentId, midiNote));
    }

    /**
     * Returns the duration of the sample in Minecraft ticks (20 ticks = 1 second).
     */
    public static int getDurationTicks(String instrumentId, int midiNote) {
        int ms = getDurationMs(instrumentId, midiNote);
        return Math.max(4, (int) Math.ceil(ms / 50.0));
    }

    private static int computeDurationMs(String instrumentId, int midiNote) {
        Path file = SamplePackPaths.resolveExternalOggFile(instrumentId, midiNote);
        if (file != null && Files.isRegularFile(file)) {
            int ms = computeDurationMsFromFile(file);
            if (ms > 0) {
                return ms;
            }
        }
        return DEFAULT_DURATION_MS;
    }

    private static int computeDurationMsFromFile(Path file) {
        if (file == null || !Files.isRegularFile(file)) {
            return -1;
        }
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "r")) {
            long length = raf.length();
            if (length < 64) {
                return -1;
            }
            int headLen = (int) Math.min(256, length);
            byte[] head = new byte[headLen];
            raf.seek(0);
            raf.readFully(head);
            int sampleRate = 44100;
            for (int i = 0; i < headLen - 16; i++) {
                if (head[i] == 0x01
                        && head[i + 1] == 'v'
                        && head[i + 2] == 'o'
                        && head[i + 3] == 'r'
                        && head[i + 4] == 'b'
                        && head[i + 5] == 'i'
                        && head[i + 6] == 's') {
                    int srOffset = i + 7 + 4 + 1;
                    int sr = readInt32LE(head, srOffset);
                    if (sr >= 8000 && sr <= 192000) {
                        sampleRate = sr;
                    }
                    break;
                }
            }

            int tailLen = (int) Math.min(8192, length);
            byte[] tail = new byte[tailLen];
            raf.seek(length - tailLen);
            raf.readFully(tail);

            for (int i = tailLen - 14; i >= 0; i--) {
                if (tail[i] == 'O'
                        && tail[i + 1] == 'g'
                        && tail[i + 2] == 'g'
                        && tail[i + 3] == 'S'
                        && tail[i + 4] == 0x00) {
                    long granulePos = readInt64LE(tail, i + 6);
                    if (granulePos > 0) {
                        int ms = (int) Math.round((granulePos * 1000.0) / sampleRate);
                        return Math.clamp(ms, 150, 15000);
                    }
                }
            }
        } catch (IOException ignored) {
        }
        return -1;
    }

    private static int readInt32LE(byte[] buf, int offset) {
        return (buf[offset] & 0xFF)
                | ((buf[offset + 1] & 0xFF) << 8)
                | ((buf[offset + 2] & 0xFF) << 16)
                | ((buf[offset + 3] & 0xFF) << 24);
    }

    private static long readInt64LE(byte[] buf, int offset) {
        return (buf[offset] & 0xFFL)
                | ((buf[offset + 1] & 0xFFL) << 8)
                | ((buf[offset + 2] & 0xFFL) << 16)
                | ((buf[offset + 3] & 0xFFL) << 24)
                | ((buf[offset + 4] & 0xFFL) << 32)
                | ((buf[offset + 5] & 0xFFL) << 40)
                | ((buf[offset + 6] & 0xFFL) << 48)
                | ((buf[offset + 7] & 0xFFL) << 56);
    }
}
