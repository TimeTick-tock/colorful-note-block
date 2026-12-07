package dev.colorfulnoteblock;

import net.minecraft.resource.DirectoryResourcePack;
import net.minecraft.resource.ResourcePack;
import net.minecraft.resource.ResourcePackInfo;
import net.minecraft.resource.ResourcePackPosition;
import net.minecraft.resource.ResourcePackProfile;
import net.minecraft.resource.ResourcePackProvider;
import net.minecraft.resource.ResourcePackSource;
import net.minecraft.resource.ResourceType;
import net.minecraft.text.Text;

import java.util.Optional;
import java.util.function.Consumer;

public final class SamplePackProvider implements ResourcePackProvider {
    @Override
    public void register(Consumer<ResourcePackProfile> consumer) {
        SamplePackWriter.write();
        if (!SamplePackWriter.hasExternalOverrides()) {
            // Built-in samples from the mod JAR are already exposed automatically by Fabric!
            return;
        }
        ResourcePackInfo info = new ResourcePackInfo(
                SamplePackPaths.PACK_ID,
                Text.literal("Colorful Note Block 自定义音频覆盖"),
                ResourcePackSource.NONE,
                Optional.empty()
        );
        ResourcePackProfile.PackFactory factory = new ResourcePackProfile.PackFactory() {
            @Override
            public ResourcePack open(ResourcePackInfo packInfo) {
                return new DirectoryResourcePack(packInfo, SamplePackPaths.root());
            }

            @Override
            public ResourcePack openWithOverlays(ResourcePackInfo packInfo, ResourcePackProfile.Metadata metadata) {
                return open(packInfo);
            }
        };
        ResourcePackProfile profile = ResourcePackProfile.create(
                info,
                factory,
                ResourceType.CLIENT_RESOURCES,
                new ResourcePackPosition(true, ResourcePackProfile.InsertionPosition.TOP, false)
        );
        if (profile != null) {
            consumer.accept(profile);
        } else {
            SampledNotesClient.LOGGER.error("自定义音频覆盖包无法加载：{}", SamplePackPaths.root());
        }
    }
}
