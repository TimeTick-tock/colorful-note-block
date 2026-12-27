package dev.colorfulnoteblock;

import dev.colorfulnoteblock.mixin.AbstractSoundInstanceAccessor;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.NoteBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.AbstractSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

public final class NoteRedirector {
    private static final String PREFIX = "block.note_block.";

    private NoteRedirector() {
    }

    public static void redirect(SoundInstance sound) {
        if (NoteBlockStateManager.isVanillaSoundEnabled() || !(sound instanceof AbstractSoundInstance)) {
            return;
        }
        Identifier id = sound.getId();
        if (!"minecraft".equals(id.getNamespace()) || !id.getPath().startsWith(PREFIX)) {
            return;
        }
        String vanillaInstrument = id.getPath().substring(PREFIX.length());

        ClientWorld world = MinecraftClient.getInstance().world;
        if (world != null) {
            BlockPos pos = BlockPos.ofFloored(sound.getX(), sound.getY(), sound.getZ());
            BlockState state = world.getBlockState(pos);
            if (NoteBlockStateManager.isNoteBlock(state)) {
                NoteBlockData data = NoteBlockStateManager.getOrCreate(world, pos);
                String inst = data.instrumentId();
                int midi = data.midiNote();
                if (SampleIndex.has(inst, midi)) {
                    AbstractSoundInstanceAccessor access = (AbstractSoundInstanceAccessor) sound;
                    access.colorfulnoteblock$setId(Identifier.of(SampledNotesMod.MOD_ID, "notes." + inst + "." + midi));
                    access.colorfulnoteblock$setPitch(1.0F);
                    return;
                }
            }
        }

        String gmInst = GmInstruments.fromVanillaName(vanillaInstrument);
        int clicked = NotePitches.match(sound.getPitch());
        int midi = clicked >= 0 ? (54 + clicked) : 60;
        if (SampleIndex.has(gmInst, midi)) {
            AbstractSoundInstanceAccessor access = (AbstractSoundInstanceAccessor) sound;
            access.colorfulnoteblock$setId(Identifier.of(SampledNotesMod.MOD_ID, "notes." + gmInst + "." + midi));
            access.colorfulnoteblock$setPitch(1.0F);
        }
    }
}
