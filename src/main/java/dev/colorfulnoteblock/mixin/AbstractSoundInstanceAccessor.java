package dev.colorfulnoteblock.mixin;

import net.minecraft.client.sound.AbstractSoundInstance;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractSoundInstance.class)
public interface AbstractSoundInstanceAccessor {
    @Accessor("id")
    @Mutable
    void colorfulnoteblock$setId(Identifier id);

    @Accessor("pitch")
    void colorfulnoteblock$setPitch(float pitch);
}
