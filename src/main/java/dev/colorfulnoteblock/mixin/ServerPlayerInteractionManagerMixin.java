package dev.colorfulnoteblock.mixin;

import dev.colorfulnoteblock.NoteBlockInteractionHandler;
import dev.colorfulnoteblock.NoteBlockStateManager;
import net.minecraft.block.BlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.network.ServerPlayerInteractionManager;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerInteractionManager.class)
public class ServerPlayerInteractionManagerMixin {
    @Inject(method = "interactBlock", at = @At("HEAD"), cancellable = true)
    private void colorfulnoteblock$onSneakInteractNoteBlock(
            ServerPlayerEntity player,
            World world,
            ItemStack stack,
            Hand hand,
            BlockHitResult hitResult,
            CallbackInfoReturnable<ActionResult> cir
    ) {
        BlockPos pos = hitResult.getBlockPos();
        BlockState state = world.getBlockState(pos);
        if (!NoteBlockStateManager.isNoteBlock(state) || !player.isSneaking()) {
            return;
        }
        if (hand != Hand.MAIN_HAND) {
            cir.setReturnValue(ActionResult.PASS);
            return;
        }
        if (player.getMainHandStack().isOf(Items.WOODEN_SWORD)) {
            NoteBlockInteractionHandler.onWoodenSwordSneakRightClick(player, world, pos);
        } else if (player.getMainHandStack().isOf(Items.STONE_SWORD)) {
            NoteBlockInteractionHandler.onStoneSwordSneakRightClick(player, world, pos);
        }
        cir.setReturnValue(ActionResult.SUCCESS);
    }
}
