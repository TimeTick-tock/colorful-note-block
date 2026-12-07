package dev.colorfulnoteblock.mixin;

import dev.colorfulnoteblock.NoteRedirector;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.client.sound.SoundSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SoundManager.class, priority = 2000)
public class SoundManagerMixin {
    @Inject(
            method = "play(Lnet/minecraft/client/sound/SoundInstance;)Lnet/minecraft/client/sound/SoundSystem$PlayResult;",
            at = @At("HEAD")
    )
    private void colorfulnoteblock$usePerNoteSample(SoundInstance sound, CallbackInfoReturnable<SoundSystem.PlayResult> cir) {
        NoteRedirector.redirect(sound);
    }
}
