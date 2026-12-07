package dev.colorfulnoteblock.mixin;

import dev.colorfulnoteblock.NoteBlockInteractionHandler;
import dev.colorfulnoteblock.NoteBlockStateManager;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerInteractionManager.class)
public class ClientPlayerInteractionManagerMixin {
    @Shadow
    @Final
    private MinecraftClient client;

    @Inject(method = "interactBlock", at = @At("HEAD"), cancellable = true)
    private void colorfulnoteblock$onClientInteractBlock(
            ClientPlayerEntity player,
            Hand hand,
            BlockHitResult hitResult,
            CallbackInfoReturnable<ActionResult> cir
    ) {
        if (this.client.world == null || !player.isSneaking()) {
            return;
        }
        BlockPos pos = hitResult.getBlockPos();
        BlockState state = this.client.world.getBlockState(pos);
        if (!NoteBlockStateManager.isNoteBlock(state)) {
            return;
        }
        if (hand != Hand.MAIN_HAND) {
            cir.setReturnValue(ActionResult.PASS);
            return;
        }
        // Wooden Sword (particle link) & Stone Sword (musical staff link) forward interaction to server
        if (player.getMainHandStack().isOf(Items.WOODEN_SWORD) || player.getMainHandStack().isOf(Items.STONE_SWORD)) {
            return;
        }
        // Otherwise: Sneak + Right-Click opens the Note Block configuration screen
        NoteBlockInteractionHandler.ClientHooks hooks = NoteBlockInteractionHandler.getClientHooks();
        if (hooks != null) {
            hooks.openConfigScreen(pos.toImmutable());
        }
        cir.setReturnValue(ActionResult.SUCCESS);
    }

    @Inject(method = "interactBlockInternal", at = @At("HEAD"), cancellable = true)
    private void colorfulnoteblock$onClientInteractBlockInternal(
            ClientPlayerEntity player,
            Hand hand,
            BlockHitResult hitResult,
            CallbackInfoReturnable<ActionResult> cir
    ) {
        if (this.client.world == null || !player.isSneaking()) {
            return;
        }
        BlockPos pos = hitResult.getBlockPos();
        BlockState state = this.client.world.getBlockState(pos);
        if (NoteBlockStateManager.isNoteBlock(state)
                && hand == Hand.MAIN_HAND
                && (player.getMainHandStack().isOf(Items.WOODEN_SWORD) || player.getMainHandStack().isOf(Items.STONE_SWORD))) {
            cir.setReturnValue(ActionResult.SUCCESS);
        }
    }
}
