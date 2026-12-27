package dev.colorfulnoteblock;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.NoteBlock;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages NoteBlockData for all note blocks, active glow timers,
 * independent Wooden-Sword particle links (1-to-1) and Stone-Sword musical-staff links (1-to-1),
 * plus global glow/particle/top-text/staff switches.
 */
public final class NoteBlockStateManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final Map<BlockPos, NoteBlockData> DATA_BY_POS = new ConcurrentHashMap<>();
    private static final Map<BlockPos, ActiveGlow> ACTIVE_GLOWS = new ConcurrentHashMap<>();
    private static final Map<UUID, BlockPos> PENDING_SWORD_LINKS = new ConcurrentHashMap<>();
    private static final Map<UUID, BlockPos> PENDING_STAFF_LINKS = new ConcurrentHashMap<>();
    private static final Set<UUID> GIVEN_BOOK_PLAYERS = ConcurrentHashMap.newKeySet();

    private static volatile boolean vanillaSoundEnabled = false;
    // A remote server's choice must never overwrite the local single-player setting.
    private static volatile Boolean remoteVanillaSound;
    private static volatile boolean glowEnabled = true;
    private static volatile boolean particleEnabled = true;
    private static volatile boolean topTextEnabled = true;
    private static volatile boolean staffEnabled = true;
    private static volatile Path currentSaveFile = null;

    public enum LinkActionStatus {
        CONNECTED,
        DISCONNECTED,
        CLEARED_ALL,
        OUTGOING_LIMIT_REACHED,
        INCOMING_LIMIT_REACHED,
        SELF_LINK_NOT_ALLOWED
    }

    public record ActiveGlow(
            BlockPos pos,
            RainbowColor color,
            long startTimeMs,
            long endTimeMs,
            int durationMs
    ) {
        public float progress(long nowMs) {
            if (durationMs <= 0) return 1.0f;
            return Math.clamp((float) (nowMs - startTimeMs) / (float) durationMs, 0.0f, 1.0f);
        }

        public boolean isExpired(long nowMs) {
            return nowMs >= endTimeMs;
        }
    }

    private NoteBlockStateManager() {
    }

    public static boolean isNoteBlock(BlockState state) {
        if (state == null) {
            return false;
        }
        return state.isOf(Blocks.NOTE_BLOCK) || state.getBlock() instanceof NoteBlock;
    }

    public static boolean isVanillaSoundEnabled() {
        Boolean remote = remoteVanillaSound;
        return remote != null ? remote : vanillaSoundEnabled;
    }

    public static void setRemoteVanillaSound(Boolean enabled) {
        remoteVanillaSound = enabled;
    }

    public static void setVanillaSoundEnabled(boolean enabled) {
        vanillaSoundEnabled = enabled;
        saveSettings();
    }

    public static boolean isGlowEnabled() {
        return glowEnabled;
    }

    public static void setGlowEnabled(boolean enabled) {
        glowEnabled = enabled;
        if (!enabled) {
            ACTIVE_GLOWS.clear();
        }
        saveSettings();
    }

    public static boolean isParticleEnabled() {
        return particleEnabled;
    }

    public static void setParticleEnabled(boolean enabled) {
        particleEnabled = enabled;
        saveSettings();
    }

    public static boolean isTopTextEnabled() {
        return topTextEnabled;
    }

    public static void setTopTextEnabled(boolean enabled) {
        topTextEnabled = enabled;
        saveSettings();
    }

    public static boolean isStaffEnabled() {
        return staffEnabled;
    }

    public static void setStaffEnabled(boolean enabled) {
        staffEnabled = enabled;
        saveSettings();
    }

    public static NoteBlockData getOrCreate(World world, BlockPos pos) {
        BlockPos immutable = pos.toImmutable();
        return DATA_BY_POS.computeIfAbsent(immutable, p -> {
            String initialInst = GmInstruments.DEFAULT_INSTRUMENT;
            if (world != null) {
                BlockState state = world.getBlockState(p);
                if (state.contains(NoteBlock.INSTRUMENT)) {
                    initialInst = GmInstruments.fromVanillaInstrument(state.get(NoteBlock.INSTRUMENT));
                }
            }
            return NoteBlockData.createDefault(initialInst);
        });
    }

    public static NoteBlockData getIfPresent(BlockPos pos) {
        return DATA_BY_POS.get(pos);
    }

    public static void put(BlockPos pos, NoteBlockData data) {
        DATA_BY_POS.put(pos.toImmutable(), data.copy());
        saveWorldData();
    }

    public static void putQuiet(BlockPos pos, NoteBlockData data) {
        DATA_BY_POS.put(pos.toImmutable(), data.copy());
    }

    public static void remove(BlockPos pos) {
        DATA_BY_POS.remove(pos);
        ACTIVE_GLOWS.remove(pos);
        for (NoteBlockData other : DATA_BY_POS.values()) {
            other.removeLink(pos);
            if (other.hasStaffLinkTo(pos)) {
                other.clearStaffLink();
            }
        }
        saveWorldData();
    }

    public static Map<BlockPos, NoteBlockData> allData() {
        return DATA_BY_POS;
    }

    // =========================================================================
    //  Wooden Sword: Particle Flight Links (1-to-1)
    // =========================================================================

    public static List<BlockPos> getIncomingLinks(BlockPos targetPos) {
        List<BlockPos> incoming = new ArrayList<>(NoteBlockData.MAX_INCOMING_LINKS);
        if (targetPos == null) {
            return incoming;
        }
        for (Map.Entry<BlockPos, NoteBlockData> entry : DATA_BY_POS.entrySet()) {
            if (entry.getValue().hasLinkTo(targetPos)) {
                incoming.add(entry.getKey());
            }
        }
        return incoming;
    }

    public static BlockPos getSingleIncomingLink(BlockPos targetPos) {
        if (targetPos == null) {
            return null;
        }
        for (Map.Entry<BlockPos, NoteBlockData> entry : DATA_BY_POS.entrySet()) {
            if (entry.getValue().hasLinkTo(targetPos)) {
                return entry.getKey();
            }
        }
        return null;
    }

    public static int countIncomingLinks(BlockPos targetPos) {
        if (targetPos == null) {
            return 0;
        }
        int count = 0;
        for (NoteBlockData data : DATA_BY_POS.values()) {
            if (data.hasLinkTo(targetPos)) {
                count++;
            }
        }
        return count;
    }

    public static int getLaneMode(BlockPos fromPos, BlockPos toPos) {
        if (fromPos == null || toPos == null || fromPos.equals(toPos)) {
            return 0;
        }
        NoteBlockData reverseData = DATA_BY_POS.get(toPos);
        if (reverseData != null && reverseData.hasLinkTo(fromPos)) {
            return fromPos.asLong() < toPos.asLong() ? 1 : 2;
        }
        return 0;
    }

    public static LinkActionStatus toggleOrAddLink(World world, BlockPos fromPos, BlockPos toPos) {
        NoteBlockData fromData = getOrCreate(world, fromPos);
        if (fromPos.equals(toPos)) {
            fromData.clearLinks();
            put(fromPos, fromData);
            return LinkActionStatus.CLEARED_ALL;
        }

        getOrCreate(world, toPos);

        if (fromData.hasLinkTo(toPos)) {
            fromData.removeLink(toPos);
            put(fromPos, fromData);
            return LinkActionStatus.DISCONNECTED;
        }

        if (fromData.nextPositions().size() >= NoteBlockData.MAX_OUTGOING_LINKS) {
            return LinkActionStatus.OUTGOING_LIMIT_REACHED;
        }

        int incomingCount = countIncomingLinks(toPos);
        if (incomingCount >= NoteBlockData.MAX_INCOMING_LINKS) {
            return LinkActionStatus.INCOMING_LIMIT_REACHED;
        }

        fromData.addLink(toPos);
        put(fromPos, fromData);
        return LinkActionStatus.CONNECTED;
    }

    public static boolean disconnectLink(BlockPos fromPos, BlockPos toPos) {
        if (fromPos == null || toPos == null) {
            return false;
        }
        NoteBlockData fromData = DATA_BY_POS.get(fromPos);
        if (fromData != null && fromData.removeLink(toPos)) {
            saveWorldData();
            return true;
        }
        return false;
    }

    public static void setPendingSwordLink(UUID playerUuid, BlockPos pos) {
        if (pos == null) {
            PENDING_SWORD_LINKS.remove(playerUuid);
        } else {
            PENDING_SWORD_LINKS.put(playerUuid, pos.toImmutable());
        }
    }

    public static BlockPos getPendingSwordLink(UUID playerUuid) {
        return PENDING_SWORD_LINKS.get(playerUuid);
    }

    // =========================================================================
    //  Stone Sword: 3D Musical Staff Links (strict 1-to-1)
    // =========================================================================

    public static BlockPos getSingleIncomingStaffLink(BlockPos targetPos) {
        if (targetPos == null) {
            return null;
        }
        for (Map.Entry<BlockPos, NoteBlockData> entry : DATA_BY_POS.entrySet()) {
            if (entry.getValue().hasStaffLinkTo(targetPos)) {
                return entry.getKey();
            }
        }
        return null;
    }

    public static int countIncomingStaffLinks(BlockPos targetPos) {
        return getSingleIncomingStaffLink(targetPos) != null ? 1 : 0;
    }

    public static LinkActionStatus toggleOrSetStaffLink(World world, BlockPos fromPos, BlockPos toPos) {
        NoteBlockData fromData = getOrCreate(world, fromPos);
        if (fromPos.equals(toPos)) {
            fromData.clearStaffLink();
            put(fromPos, fromData);
            return LinkActionStatus.CLEARED_ALL;
        }

        getOrCreate(world, toPos);

        if (fromData.hasStaffLinkTo(toPos)) {
            fromData.clearStaffLink();
            put(fromPos, fromData);
            return LinkActionStatus.DISCONNECTED;
        }

        if (fromData.staffNextPos() != null) {
            return LinkActionStatus.OUTGOING_LIMIT_REACHED;
        }

        if (countIncomingStaffLinks(toPos) >= 1) {
            return LinkActionStatus.INCOMING_LIMIT_REACHED;
        }

        fromData.setStaffNextPos(toPos);
        put(fromPos, fromData);
        return LinkActionStatus.CONNECTED;
    }

    public static boolean disconnectStaffLink(BlockPos fromPos, BlockPos toPos) {
        if (fromPos == null || toPos == null) {
            return false;
        }
        NoteBlockData fromData = DATA_BY_POS.get(fromPos);
        if (fromData != null && fromData.hasStaffLinkTo(toPos)) {
            fromData.clearStaffLink();
            saveWorldData();
            return true;
        }
        return false;
    }

    public static void setPendingStaffLink(UUID playerUuid, BlockPos pos) {
        if (pos == null) {
            PENDING_STAFF_LINKS.remove(playerUuid);
        } else {
            PENDING_STAFF_LINKS.put(playerUuid, pos.toImmutable());
        }
    }

    public static BlockPos getPendingStaffLink(UUID playerUuid) {
        return PENDING_STAFF_LINKS.get(playerUuid);
    }

    // =========================================================================
    //  Guide Book, Active Glow, Persistence
    // =========================================================================

    public static boolean markFirstTimeWorldJoin(UUID playerUuid) {
        if (playerUuid == null) {
            return false;
        }
        if (GIVEN_BOOK_PLAYERS.add(playerUuid)) {
            saveWorldData();
            return true;
        }
        return false;
    }

    public static ActiveGlow triggerGlow(BlockPos pos, RainbowColor color, int durationMs) {
        if (!glowEnabled) {
            return null;
        }
        long now = System.currentTimeMillis();
        int safeDuration = Math.max(150, durationMs);
        BlockPos immutable = pos.toImmutable();
        ActiveGlow glow = new ActiveGlow(immutable, color, now, now + safeDuration, safeDuration);
        ACTIVE_GLOWS.put(immutable, glow);
        return glow;
    }

    public static ActiveGlow getActiveGlow(BlockPos pos) {
        ActiveGlow glow = ACTIVE_GLOWS.get(pos);
        if (glow == null) {
            return null;
        }
        long now = System.currentTimeMillis();
        if (glow.isExpired(now)) {
            ACTIVE_GLOWS.remove(pos, glow);
            return null;
        }
        return glow;
    }

    public static boolean isCurrentlyGlowing(BlockPos pos) {
        return glowEnabled && getActiveGlow(pos) != null;
    }

    public static Map<BlockPos, ActiveGlow> activeGlows() {
        return ACTIVE_GLOWS;
    }

    public static void onServerWorldLoaded(MinecraftServer server) {
        if (server == null) {
            return;
        }
        currentSaveFile = server.getSavePath(WorldSavePath.ROOT).resolve("colorfulnoteblock_blocks.json");
        loadSettings();
        loadWorldData();
    }

    private static Path settingsFile() {
        return FabricLoader.getInstance().getConfigDir().resolve(SampledNotesMod.MOD_ID).resolve("settings.json");
    }

    public static void loadSettings() {
        Path file = settingsFile();
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            JsonObject root = JsonParser.parseString(content).getAsJsonObject();
            vanillaSoundEnabled = root.has("vanillaSoundEnabled") && root.get("vanillaSoundEnabled").getAsBoolean();
            if (root.has("glowEnabled")) {
                glowEnabled = root.get("glowEnabled").getAsBoolean();
            }
            if (root.has("particleEnabled")) {
                particleEnabled = root.get("particleEnabled").getAsBoolean();
            }
            if (root.has("topTextEnabled")) {
                topTextEnabled = root.get("topTextEnabled").getAsBoolean();
            }
            if (root.has("staffEnabled")) {
                staffEnabled = root.get("staffEnabled").getAsBoolean();
            }
        } catch (Exception ignored) {
        }
    }

    public static void saveSettings() {
        Path file = settingsFile();
        try {
            Files.createDirectories(file.getParent());
            JsonObject root = new JsonObject();
            root.addProperty("vanillaSoundEnabled", vanillaSoundEnabled);
            root.addProperty("glowEnabled", glowEnabled);
            root.addProperty("particleEnabled", particleEnabled);
            root.addProperty("topTextEnabled", topTextEnabled);
            root.addProperty("staffEnabled", staffEnabled);
            Files.writeString(file, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }

    public static synchronized void loadWorldData() {
        DATA_BY_POS.clear();
        ACTIVE_GLOWS.clear();
        GIVEN_BOOK_PLAYERS.clear();
        Path file = currentSaveFile;
        if (file == null || !Files.isRegularFile(file)) {
            return;
        }
        try {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            JsonObject root = JsonParser.parseString(content).getAsJsonObject();
            if (root.has("givenBookPlayers") && root.get("givenBookPlayers").isJsonArray()) {
                for (JsonElement el : root.getAsJsonArray("givenBookPlayers")) {
                    try {
                        GIVEN_BOOK_PLAYERS.add(UUID.fromString(el.getAsString()));
                    } catch (Exception ignored) {
                    }
                }
            }
            if (root.has("blocks") && root.get("blocks").isJsonArray()) {
                JsonArray arr = root.getAsJsonArray("blocks");
                for (JsonElement el : arr) {
                    if (!el.isJsonObject()) continue;
                    JsonObject obj = el.getAsJsonObject();
                    int x = obj.get("x").getAsInt();
                    int y = obj.get("y").getAsInt();
                    int z = obj.get("z").getAsInt();
                    String inst = obj.has("instrument") ? obj.get("instrument").getAsString() : GmInstruments.DEFAULT_INSTRUMENT;
                    int midi = obj.has("midiNote") ? obj.get("midiNote").getAsInt() : GmInstruments.DEFAULT_PITCH;
                    boolean customInst = obj.has("customInstrument") && obj.get("customInstrument").getAsBoolean();
                    int colorIdx = obj.has("glowColor") ? obj.get("glowColor").getAsInt() : 0;
                    int curveIdx = obj.has("curveType") ? obj.get("curveType").getAsInt() : 0;
                    int dirIdx = obj.has("curveDirection") ? obj.get("curveDirection").getAsInt() : 0;
                    int particleIdx = obj.has("particleType") ? obj.get("particleType").getAsInt() : 0;
                    int density = obj.has("particleDensity") ? obj.get("particleDensity").getAsInt() : NoteParticleType.DEFAULT_DENSITY;
                    int speed = obj.has("particleSpeed") ? obj.get("particleSpeed").getAsInt() : NoteParticleType.DEFAULT_SPEED;
                    boolean staffMode = !obj.has("staffMode") || obj.get("staffMode").getAsBoolean();

                    List<BlockPos> links = new ArrayList<>(NoteBlockData.MAX_OUTGOING_LINKS);
                    if (obj.has("nextLinks") && obj.get("nextLinks").isJsonArray()) {
                        for (JsonElement linkEl : obj.getAsJsonArray("nextLinks")) {
                            if (linkEl.isJsonObject()) {
                                JsonObject lObj = linkEl.getAsJsonObject();
                                if (lObj.has("x") && lObj.has("y") && lObj.has("z")) {
                                    links.add(new BlockPos(
                                            lObj.get("x").getAsInt(),
                                            lObj.get("y").getAsInt(),
                                            lObj.get("z").getAsInt()
                                    ));
                                    break;
                                }
                            }
                        }
                    } else if (obj.has("nextX") && obj.has("nextY") && obj.has("nextZ")) {
                        links.add(new BlockPos(
                                obj.get("nextX").getAsInt(),
                                obj.get("nextY").getAsInt(),
                                obj.get("nextZ").getAsInt()
                        ));
                    }

                    BlockPos staffNext = null;
                    if (obj.has("staffNext") && obj.get("staffNext").isJsonObject()) {
                        JsonObject sObj = obj.getAsJsonObject("staffNext");
                        if (sObj.has("x") && sObj.has("y") && sObj.has("z")) {
                            staffNext = new BlockPos(
                                    sObj.get("x").getAsInt(),
                                    sObj.get("y").getAsInt(),
                                    sObj.get("z").getAsInt()
                            );
                        }
                    }

                    BlockPos pos = new BlockPos(x, y, z);
                    DATA_BY_POS.put(pos, new NoteBlockData(
                            inst,
                            midi,
                            customInst,
                            RainbowColor.byIndex(colorIdx),
                            CurveType.byIndex(curveIdx),
                            CurveDirection.byIndex(dirIdx),
                            NoteParticleType.byIndex(particleIdx),
                            density,
                            speed,
                            staffMode,
                            links,
                            staffNext
                    ));
                }
            }
        } catch (Exception e) {
            SampledNotesMod.LOGGER.warn("读取音符盒存档数据失败: {}", file, e);
        }
    }

    public static synchronized void saveWorldData() {
        Path file = currentSaveFile;
        if (file == null) {
            return;
        }
        try {
            Files.createDirectories(file.getParent());
            JsonObject root = new JsonObject();
            JsonArray arr = new JsonArray();
            for (Map.Entry<BlockPos, NoteBlockData> entry : DATA_BY_POS.entrySet()) {
                BlockPos pos = entry.getKey();
                NoteBlockData d = entry.getValue();
                JsonObject obj = new JsonObject();
                obj.addProperty("x", pos.getX());
                obj.addProperty("y", pos.getY());
                obj.addProperty("z", pos.getZ());
                obj.addProperty("instrument", d.instrumentId());
                obj.addProperty("midiNote", d.midiNote());
                obj.addProperty("customInstrument", d.customInstrument());
                obj.addProperty("glowColor", d.glowColor().index());
                obj.addProperty("curveType", d.curveType().index());
                obj.addProperty("curveDirection", d.curveDirection().index());
                obj.addProperty("particleType", d.particleType().index());
                obj.addProperty("particleDensity", d.particleDensity());
                obj.addProperty("particleSpeed", d.particleSpeed());
                obj.addProperty("staffMode", d.staffMode());

                JsonArray linksArr = new JsonArray();
                for (BlockPos target : d.nextPositions()) {
                    JsonObject lObj = new JsonObject();
                    lObj.addProperty("x", target.getX());
                    lObj.addProperty("y", target.getY());
                    lObj.addProperty("z", target.getZ());
                    linksArr.add(lObj);
                }
                obj.add("nextLinks", linksArr);

                if (d.staffNextPos() != null) {
                    JsonObject sObj = new JsonObject();
                    sObj.addProperty("x", d.staffNextPos().getX());
                    sObj.addProperty("y", d.staffNextPos().getY());
                    sObj.addProperty("z", d.staffNextPos().getZ());
                    obj.add("staffNext", sObj);
                }

                arr.add(obj);
            }
            root.add("blocks", arr);
            JsonArray playersArr = new JsonArray();
            for (UUID uuid : GIVEN_BOOK_PLAYERS) {
                playersArr.add(uuid.toString());
            }
            root.add("givenBookPlayers", playersArr);
            Files.writeString(file, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException e) {
            SampledNotesMod.LOGGER.warn("保存音符盒存档数据失败", e);
        }
    }
}
