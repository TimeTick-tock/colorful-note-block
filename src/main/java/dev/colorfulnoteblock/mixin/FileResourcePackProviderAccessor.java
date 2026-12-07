package dev.colorfulnoteblock.mixin;

import net.minecraft.resource.FileResourcePackProvider;
import net.minecraft.resource.ResourceType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(FileResourcePackProvider.class)
public interface FileResourcePackProviderAccessor {
    @Accessor("type")
    ResourceType colorfulnoteblock$getType();
}
