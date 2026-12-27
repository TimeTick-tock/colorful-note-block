package dev.colorfulnoteblock.mixin;

import dev.colorfulnoteblock.NoteBlockStateManager;
import dev.colorfulnoteblock.VanillaSoundSync;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientCommonNetworkHandler;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.DisconnectionInfo;
import net.minecraft.network.NetworkThreadUtils;
import net.minecraft.network.packet.s2c.common.CustomPayloadS2CPacket;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonNetworkHandler.class)
public abstract class ClientCommonNetworkHandlerMixin {
    @Shadow @Final protected ClientConnection connection;
    @Shadow @Final protected MinecraftClient client;

    @Inject(method = "onCustomPayload(Lnet/minecraft/network/packet/s2c/common/CustomPayloadS2CPacket;)V",
            at = @At("HEAD"), cancellable = true)
    private void colorfulnoteblock$receiveMode(CustomPayloadS2CPacket packet, CallbackInfo ci) {
        Identifier id = packet.payload().getId().id();
        boolean vanilla = VanillaSoundSync.VANILLA.equals(id);
        if (!vanilla && !VanillaSoundSync.SAMPLED.equals(id)) {
            return;
        }
        if (!connection.isLocal()) {
            NetworkThreadUtils.forceMainThread(packet, (ClientCommonNetworkHandler) (Object) this, client.getPacketApplyBatcher());
            NoteBlockStateManager.setRemoteVanillaSound(vanilla);
        }
        ci.cancel();
    }

    @Inject(method = "onDisconnected", at = @At("HEAD"))
    private void colorfulnoteblock$clearMode(DisconnectionInfo info, CallbackInfo ci) {
        NoteBlockStateManager.setRemoteVanillaSound(null);
    }
}
