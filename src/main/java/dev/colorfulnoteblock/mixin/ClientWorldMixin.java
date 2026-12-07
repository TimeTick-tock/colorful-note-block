package dev.colorfulnoteblock.mixin;

import dev.colorfulnoteblock.NoteParticleManager;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

@Mixin(ClientWorld.class)
public class ClientWorldMixin {
    @Inject(method = "tick", at = @At("RETURN"))
    private void colorfulnoteblock$onClientWorldTick(BooleanSupplier shouldKeepTicking, CallbackInfo ci) {
        NoteParticleManager.tickClient((ClientWorld) (Object) this);
    }
}
