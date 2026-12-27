package dev.colorfulnoteblock;

import net.minecraft.block.BlockState;
import net.minecraft.block.NoteBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.stat.Stats;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;

/**
 * Handles all player interactions and playback events on Note Blocks:
 * 1. Normal Right-Click -> +1 semitone and immediately play sound.
 * 2. Wooden Sword + Sneak + Right-Click -> connect/disconnect particle flight trajectory (1-to-1).
 * 3. Stone Sword + Sneak + Right-Click -> connect/disconnect 3D Musical Staff track (1-to-1).
 * 4. Other Item / Empty Hand + Sneak + Right-Click -> open configuration GUI screen.
 */
public final class NoteBlockInteractionHandler {
    private static volatile ClientHooks clientHooks = null;

    public interface ClientHooks {
        void openConfigScreen(BlockPos pos);

        void onClientNotePlayed(World world, BlockPos pos, NoteBlockData data, int midiNote);

        void spawnLinkPreviewCurve(World world, BlockPos from, BlockPos to, NoteBlockData data);
    }

    private NoteBlockInteractionHandler() {
    }

    public static void setClientHooks(ClientHooks hooks) {
        clientHooks = hooks;
    }

    public static ClientHooks getClientHooks() {
        return clientHooks;
    }

    public static void onNormalRightClick(BlockState state, World world, BlockPos pos, PlayerEntity player) {
        NoteBlockData data = NoteBlockStateManager.getOrCreate(world, pos);
        if (!data.customInstrument() && state.contains(NoteBlock.INSTRUMENT)) {
            data.setInstrumentId(GmInstruments.fromVanillaInstrument(state.get(NoteBlock.INSTRUMENT)), false);
        }
        int nextMidi = GmInstruments.nextPitchSemitone(data.instrumentId(), data.midiNote());
        data.setMidiNote(nextMidi);
        NoteBlockStateManager.put(pos, data);

        int vanillaNote = Math.floorMod(nextMidi - 54, 25);
        BlockState updatedState = state.with(NoteBlock.NOTE, vanillaNote);
        world.setBlockState(pos, updatedState, 3);

        triggerNoteBlock(player, updatedState, world, pos);
        player.incrementStat(Stats.TUNE_NOTEBLOCK);

        GmInstruments.InstrumentEntry inst = GmInstruments.getOrDefault(data.instrumentId());
        RainbowColor color = data.glowColor();
        player.sendMessage(Text.literal(
                color.chatFormat() + "♪ " + inst.shortLabel()
                        + " §7| §f音高: §e" + GmInstruments.formatPitchLabel(data.instrumentId(), data.midiNote())
                        + " §7| §f光色: " + color.chatFormat() + color.shortName()
        ), true);
    }

    /**
     * Wooden Sword + Sneak + Right-Click -> Particle Flight Link (1 outgoing, 1 incoming).
     */
    public static void onWoodenSwordSneakRightClick(PlayerEntity player, World world, BlockPos pos) {
        BlockPos immutablePos = pos.toImmutable();
        NoteBlockData clickedData = NoteBlockStateManager.getOrCreate(world, immutablePos);
        BlockPos pendingStart = NoteBlockStateManager.getPendingSwordLink(player.getUuid());

        if (pendingStart == null) {
            NoteBlockStateManager.setPendingSwordLink(player.getUuid(), immutablePos);
            world.playSound(
                    null,
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(),
                    SoundCategory.BLOCKS,
                    0.8f,
                    1.5f
            );
            int outCount = clickedData.nextPositions().size();
            int inCount = NoteBlockStateManager.countIncomingLinks(immutablePos);
            player.sendMessage(Text.literal(
                    "§e[木剑·粒子连线] §f已选定§b起点 §7(" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")"
                            + " §7[粒子连出: §a" + outCount + "/1 §7| 被连: §b" + inCount + "/1§7]§f！"
                            + "请潜行右键§6目标音符盒§f连接粒子轨道（再点已连目标可§c断开§f，点自身清空）。"
            ), false);
            return;
        }

        NoteBlockStateManager.setPendingSwordLink(player.getUuid(), null);
        NoteBlockStateManager.LinkActionStatus status = NoteBlockStateManager.toggleOrAddLink(world, pendingStart, immutablePos);
        NoteBlockData startData = NoteBlockStateManager.getOrCreate(world, pendingStart);

        switch (status) {
            case CLEARED_ALL -> {
                world.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), SoundCategory.BLOCKS, 0.8f, 0.8f);
                player.sendMessage(Text.literal(
                        "§c[木剑·粒子连线] §f已清空音符盒 §7(" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ") §f的粒子连出。"
                ), false);
            }
            case DISCONNECTED -> {
                world.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), SoundCategory.BLOCKS, 0.85f, 0.9f);
                player.sendMessage(Text.literal(
                        "§e[木剑·粒子连线] §f已断开粒子连线：§b(" + pendingStart.getX() + ", " + pendingStart.getY() + ", " + pendingStart.getZ() + ")"
                                + " §c↛ §6(" + immutablePos.getX() + ", " + immutablePos.getY() + ", " + immutablePos.getZ() + ")"
                ), false);
            }
            case OUTGOING_LIMIT_REACHED -> {
                world.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        SoundEvents.BLOCK_NOTE_BLOCK_DIDGERIDOO.value(), SoundCategory.BLOCKS, 0.9f, 0.7f);
                player.sendMessage(Text.literal(
                        "§c[木剑·粒子连线] 失败：§f起点 §b(" + pendingStart.getX() + ", " + pendingStart.getY() + ", " + pendingStart.getZ() + ")"
                                + " §f粒子连出已满 §e(1/1)§f！"
                ), false);
            }
            case INCOMING_LIMIT_REACHED -> {
                world.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        SoundEvents.BLOCK_NOTE_BLOCK_DIDGERIDOO.value(), SoundCategory.BLOCKS, 0.9f, 0.7f);
                player.sendMessage(Text.literal(
                        "§c[木剑·粒子连线] 失败：§f目标 §6(" + immutablePos.getX() + ", " + immutablePos.getY() + ", " + immutablePos.getZ() + ")"
                                + " §f已被 §e1 个§f音符盒连接粒子 (上限 1/1)！"
                ), false);
            }
            case CONNECTED -> {
                world.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.BLOCKS, 0.9f, 1.3f);
                player.sendMessage(Text.literal(
                        "§a[木剑·粒子连线] §f粒子连接成功！§b(" + pendingStart.getX() + ", " + pendingStart.getY() + ", " + pendingStart.getZ() + ")"
                                + " §f→ §6(" + immutablePos.getX() + ", " + immutablePos.getY() + ", " + immutablePos.getZ() + ")"
                ), false);

                ClientHooks hooks = clientHooks;
                if (hooks != null) {
                    hooks.spawnLinkPreviewCurve(world, pendingStart, immutablePos, startData);
                }
            }
            default -> {
            }
        }
    }

    /**
     * Stone Sword + Sneak + Right-Click -> 3D Musical Staff Link (strict 1 outgoing, 1 incoming).
     */
    public static void onStoneSwordSneakRightClick(PlayerEntity player, World world, BlockPos pos) {
        BlockPos immutablePos = pos.toImmutable();
        NoteBlockData clickedData = NoteBlockStateManager.getOrCreate(world, immutablePos);
        BlockPos pendingStart = NoteBlockStateManager.getPendingStaffLink(player.getUuid());

        if (pendingStart == null) {
            NoteBlockStateManager.setPendingStaffLink(player.getUuid(), immutablePos);
            world.playSound(
                    null,
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(),
                    SoundCategory.BLOCKS,
                    0.9f,
                    1.4f
            );
            int outCount = (clickedData.staffNextPos() != null) ? 1 : 0;
            int inCount = NoteBlockStateManager.countIncomingStaffLinks(immutablePos);
            player.sendMessage(Text.literal(
                    "§b[石剑·五线谱连线] §f已选定§b谱线起点 §7(" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")"
                            + " §7[谱线连出: §a" + outCount + "/1 §7| 被连: §b" + inCount + "/1§7]§f！"
                            + "请潜行右键§e目标音符盒§f生成五线谱（中间经过的音符盒发声时会自动显示在五线谱上！）。"
            ), false);
            return;
        }

        NoteBlockStateManager.setPendingStaffLink(player.getUuid(), null);
        NoteBlockStateManager.LinkActionStatus status = NoteBlockStateManager.toggleOrSetStaffLink(world, pendingStart, immutablePos);

        switch (status) {
            case CLEARED_ALL -> {
                world.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), SoundCategory.BLOCKS, 0.8f, 0.85f);
                player.sendMessage(Text.literal(
                        "§c[石剑·五线谱连线] §f已清空音符盒 §7(" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ") §f的五线谱连出。"
                ), false);
            }
            case DISCONNECTED -> {
                world.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), SoundCategory.BLOCKS, 0.85f, 0.95f);
                player.sendMessage(Text.literal(
                        "§e[石剑·五线谱连线] §f已断开五线谱连线：§b(" + pendingStart.getX() + ", " + pendingStart.getY() + ", " + pendingStart.getZ() + ")"
                                + " §c↛ §e(" + immutablePos.getX() + ", " + immutablePos.getY() + ", " + immutablePos.getZ() + ")"
                ), false);
            }
            case OUTGOING_LIMIT_REACHED -> {
                world.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        SoundEvents.BLOCK_NOTE_BLOCK_DIDGERIDOO.value(), SoundCategory.BLOCKS, 0.9f, 0.7f);
                player.sendMessage(Text.literal(
                        "§c[石剑·五线谱连线] 失败：§f起点 §b(" + pendingStart.getX() + ", " + pendingStart.getY() + ", " + pendingStart.getZ() + ")"
                                + " §f已达到五线谱连出上限 §e(1/1)§f！"
                ), false);
            }
            case INCOMING_LIMIT_REACHED -> {
                world.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        SoundEvents.BLOCK_NOTE_BLOCK_DIDGERIDOO.value(), SoundCategory.BLOCKS, 0.9f, 0.7f);
                player.sendMessage(Text.literal(
                        "§c[石剑·五线谱连线] 失败：§f目标 §e(" + immutablePos.getX() + ", " + immutablePos.getY() + ", " + immutablePos.getZ() + ")"
                                + " §f已被 §e1 个§f音符盒连接五线谱 (上限 1/1)！"
                ), false);
            }
            case CONNECTED -> {
                world.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.BLOCKS, 0.65f, 1.45f);
                player.sendMessage(Text.literal(
                        "§a[石剑·五线谱连线] §f五线谱轨道已生成！§b(" + pendingStart.getX() + ", " + pendingStart.getY() + ", " + pendingStart.getZ() + ")"
                                + " §f══🎼══▶ §e(" + immutablePos.getX() + ", " + immutablePos.getY() + ", " + immutablePos.getZ() + ")"
                                + " §7（路径经过的中间音符盒发声时将自动上谱）"
                ), false);
            }
            default -> {
            }
        }
    }

    public static void triggerNoteBlock(PlayerEntity player, BlockState state, World world, BlockPos pos) {
        if (world.getBlockState(pos.up()).isAir() || state.get(NoteBlock.INSTRUMENT).isNotBaseBlock()) {
            world.addSyncedBlockEvent(pos, state.getBlock(), 0, 0);
            world.emitGameEvent(player, GameEvent.NOTE_BLOCK_PLAY, pos);
        }
    }

    public static void showVanillaEffects(BlockState state, World world, BlockPos pos) {
        NoteBlockData data = NoteBlockStateManager.getOrCreate(world, pos);
        // Keep the configured light envelope. Only the staff needs the block's current pitch.
        int durationMs = OggDurationReader.getDurationMs(data.instrumentId(), data.midiNote());
        NoteBlockStateManager.triggerGlow(pos, data.glowColor(), durationMs);
        ClientHooks hooks = clientHooks;
        if (hooks != null) {
            hooks.onClientNotePlayed(world, pos, data, VanillaNote.midi(state));
        }
    }

    public static boolean onSyncedNoteBlockEvent(BlockState state, World world, BlockPos pos) {
        NoteBlockData data = NoteBlockStateManager.getOrCreate(world, pos);
        if (!data.customInstrument() && state.contains(NoteBlock.INSTRUMENT)) {
            data.setInstrumentId(GmInstruments.fromVanillaInstrument(state.get(NoteBlock.INSTRUMENT)), false);
        }

        String instrumentId = data.instrumentId();
        int midiNote = data.midiNote();
        int durationMs = OggDurationReader.getDurationMs(instrumentId, midiNote);

        NoteBlockStateManager.triggerGlow(pos, data.glowColor(), durationMs);

        if (world.isClient()) {
            Identifier soundId;
            float pitch = 1.0f;
            if (SampleIndex.has(instrumentId, midiNote)) {
                soundId = Identifier.of(SampledNotesMod.MOD_ID, "notes." + instrumentId + "." + midiNote);
            } else {
                soundId = state.get(NoteBlock.INSTRUMENT).getSound().value().id();
                pitch = (float) Math.pow(2.0, (midiNote - 66) / 12.0);
            }
            world.playSoundClient(
                    pos.getX() + 0.5,
                    pos.getY() + 0.5,
                    pos.getZ() + 0.5,
                    SoundEvent.of(soundId),
                    SoundCategory.RECORDS,
                    3.0f,
                    pitch,
                    false
            );

            ClientHooks hooks = clientHooks;
            if (hooks != null) {
                hooks.onClientNotePlayed(world, pos, data, midiNote);
            }
        }
        return true;
    }
}
