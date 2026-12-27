package dev.colorfulnoteblock;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SampledNotesClient implements ClientModInitializer {
    public static final String MOD_ID = SampledNotesMod.MOD_ID;
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        NoteBlockInteractionHandler.setClientHooks(new NoteBlockInteractionHandler.ClientHooks() {
            @Override
            public void openConfigScreen(BlockPos pos) {
                MinecraftClient mc = MinecraftClient.getInstance();
                mc.execute(() -> {
                    NoteBlockData data = NoteBlockStateManager.getOrCreate(mc.world, pos);
                    mc.setScreen(new NoteBlockConfigScreen(pos, data));
                });
            }

            @Override
            public void onClientNotePlayed(World world, BlockPos pos, NoteBlockData data, int midiNote) {
                NoteParticleManager.launchNoteParticle(pos, data, midiNote);
            }

            @Override
            public void spawnLinkPreviewCurve(World world, BlockPos from, BlockPos to, NoteBlockData data) {
                NoteParticleManager.launchLinkPreview(from, to, data);
            }
        });

        int count = SamplePackWriter.write();
        LOGGER.info(
                "{} 客户端已加载，{} 条独立采样就绪（支持外部覆盖目录：{}）。",
                SampledNotesMod.DISPLAY_NAME,
                count,
                SamplePackPaths.notesDir()
        );
    }
}
