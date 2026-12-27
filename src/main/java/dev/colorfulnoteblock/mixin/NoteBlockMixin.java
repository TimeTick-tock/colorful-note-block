package dev.colorfulnoteblock.mixin;

import dev.colorfulnoteblock.NoteBlockInteractionHandler;
import dev.colorfulnoteblock.NoteBlockStateManager;
import net.minecraft.block.BlockState;
import net.minecraft.block.NoteBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NoteBlock.class)
public class NoteBlockMixin {
    @Inject(method = "onUse", at = @At("HEAD"), cancellable = true)
    private void colorfulnoteblock$onNormalUse(
            BlockState state,
            World world,
            BlockPos pos,
            PlayerEntity player,
            BlockHitResult hit,
            CallbackInfoReturnable<ActionResult> cir
    ) {
        if (player.isSneaking()) {
            cir.setReturnValue(ActionResult.SUCCESS);
            return;
        }
        if (NoteBlockStateManager.isVanillaSoundEnabled()) {
            return; // Vanilla cycles the block's own NOTE property from 0 through 24.
        }
        if (!world.isClient()) {
            NoteBlockInteractionHandler.onNormalRightClick(state, world, pos, player);
        }
        cir.setReturnValue(ActionResult.SUCCESS);
    }

    @Inject(method = "onSyncedBlockEvent", at = @At("HEAD"), cancellable = true)
    private void colorfulnoteblock$onSyncedBlockEvent(
            BlockState state,
            World world,
            BlockPos pos,
            int type,
            int data,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!NoteBlockStateManager.isVanillaSoundEnabled()) {
            cir.setReturnValue(NoteBlockInteractionHandler.onSyncedNoteBlockEvent(state, world, pos));
        }
        // Otherwise let Minecraft play the event, including mob heads and custom skull sounds.
    }

    @Inject(method = "onSyncedBlockEvent", at = @At("RETURN"))
    private void colorfulnoteblock$vanillaEffects(
            BlockState state, World world, BlockPos pos, int type, int data, CallbackInfoReturnable<Boolean> cir
    ) {
        if (world.isClient() && NoteBlockStateManager.isVanillaSoundEnabled() && cir.getReturnValueZ()) {
            NoteBlockInteractionHandler.showVanillaEffects(state, world, pos);
        }
    }
}
