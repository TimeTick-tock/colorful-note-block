package dev.colorfulnoteblock.mixin;

import dev.colorfulnoteblock.NoteBlockStateManager;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftServer.class)
public class MinecraftServerMixin {
    @Inject(method = "loadWorld", at = @At("RETURN"))
    private void colorfulnoteblock$onLoadWorld(CallbackInfo ci) {
        NoteBlockStateManager.onServerWorldLoaded((MinecraftServer) (Object) this);
    }

    @Inject(method = "save", at = @At("HEAD"))
    private void colorfulnoteblock$onSave(boolean suppressLogs, boolean flush, boolean force, CallbackInfoReturnable<Boolean> cir) {
        NoteBlockStateManager.saveWorldData();
    }
}
