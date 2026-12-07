package dev.colorfulnoteblock.mixin;

import dev.colorfulnoteblock.NoteBlockStateManager;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tracks placement and removal of Note Blocks without overriding vanilla blocklight luminance to 15.
 * Note: Returning blocklight=15 causes shaderpacks (MakeUp/BSL/Complementary) to flood the block
 * and surrounding terrain with warm yellow CANDLE_BASELIGHT, washing out Red/Green/Blue/Purple glow.
 * Colored lighting is instead rendered cleanly via our fullbright beaconBeam shader-compatible glow + floor halo.
 */
@Mixin(AbstractBlock.AbstractBlockState.class)
public abstract class AbstractBlockStateMixin {
    @Shadow
    public abstract Block getBlock();

    @Shadow
    public abstract boolean isOf(Block block);

    @Inject(method = "onBlockAdded", at = @At("RETURN"))
    private void colorfulnoteblock$onNoteBlockAdded(World world, BlockPos pos, BlockState oldState, boolean notify, CallbackInfo ci) {
        if (this.isOf(Blocks.NOTE_BLOCK) && !oldState.isOf(Blocks.NOTE_BLOCK)) {
            NoteBlockStateManager.getOrCreate(world, pos);
            if (!world.isClient()) {
                NoteBlockStateManager.saveWorldData();
            }
        }
    }

    @Inject(method = "onStateReplaced", at = @At("RETURN"))
    private void colorfulnoteblock$onNoteBlockRemoved(ServerWorld world, BlockPos pos, boolean moved, CallbackInfo ci) {
        if (this.isOf(Blocks.NOTE_BLOCK) && !world.getBlockState(pos).isOf(Blocks.NOTE_BLOCK)) {
            NoteBlockStateManager.remove(pos);
        }
    }
}
