package dev.colorfulnoteblock;

import net.minecraft.block.BlockState;
import net.minecraft.block.NoteBlock;
import net.minecraft.block.entity.SkullBlockEntity;
import net.minecraft.block.enums.NoteBlockInstrument;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Read-only view of the block for overlays and local previews. Actual playback stays in NoteBlock. */
public final class VanillaNote {
    private VanillaNote() {
    }

    public static int midi(BlockState state) {
        var instrument = state.get(NoteBlock.INSTRUMENT);
        return 30 + NoteRange.vanillaBase(instrument.asString()) + state.get(NoteBlock.NOTE);
    }

    public static String instrumentName(NoteBlockInstrument instrument) {
        return switch (instrument) {
            case HARP -> "竖琴";
            case BASEDRUM -> "底鼓";
            case SNARE -> "小军鼓";
            case HAT -> "击鼓沿";
            case BASS -> "贝斯";
            case FLUTE -> "长笛";
            case BELL -> "铃铛";
            case GUITAR -> "吉他";
            case CHIME -> "管钟";
            case XYLOPHONE -> "木琴";
            case IRON_XYLOPHONE -> "铁木琴";
            case COW_BELL -> "牛铃";
            case DIDGERIDOO -> "迪吉里杜管";
            case BIT -> "芯片";
            case BANJO -> "班卓琴";
            case PLING -> "扣弦";
            case ZOMBIE -> "僵尸";
            case SKELETON -> "骷髅";
            case CREEPER -> "苦力怕";
            case DRAGON -> "末影龙";
            case WITHER_SKELETON -> "凋灵骷髅";
            case PIGLIN -> "猪灵";
            case CUSTOM_HEAD -> "玩家头颅";
        };
    }

    public static String pitchLabel(BlockState state) {
        if (!state.get(NoteBlock.INSTRUMENT).canBePitched()) return "固定音高";
        return GmInstruments.midiToNoteName(midi(state)) + " (" + state.get(NoteBlock.NOTE) + ")";
    }

    public static void preview(BlockState state, World world, BlockPos pos) {
        var instrument = state.get(NoteBlock.INSTRUMENT);
        // Match NoteBlock.playNote: only top instruments may sound through a non-air block.
        if (!instrument.isNotBaseBlock() && !world.getBlockState(pos.up()).isAir()) {
            return;
        }
        SoundEvent sound;
        if (instrument.hasCustomSound()) {
            if (!(world.getBlockEntity(pos.up()) instanceof SkullBlockEntity skull) || skull.getNoteBlockSound() == null) {
                return;
            }
            sound = SoundEvent.of(skull.getNoteBlockSound());
        } else {
            sound = instrument.getSound().value();
        }
        float pitch = instrument.canBePitched() ? NoteBlock.getNotePitch(state.get(NoteBlock.NOTE)) : 1.0f;
        world.playSoundClient(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                sound, SoundCategory.RECORDS, 3.0f, pitch, false);
        NoteBlockInteractionHandler.showVanillaEffects(state, world, pos);
    }
}
