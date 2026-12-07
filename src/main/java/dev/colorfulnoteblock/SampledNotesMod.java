package dev.colorfulnoteblock;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SampledNotesMod implements ModInitializer {
    public static final String MOD_ID = "colorfulnoteblock";
    public static final String DISPLAY_NAME = "Colorful Note Block";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        int builtInCount = SampleIndex.loadBuiltIn();
        OggDurationReader.loadBuiltInDurations();
        NoteBlockStateManager.loadSettings();
        LOGGER.info("{} (modid={}) 通用/服务端已初始化，内置 {} 条独立采样。", DISPLAY_NAME, MOD_ID, builtInCount);
    }
}
