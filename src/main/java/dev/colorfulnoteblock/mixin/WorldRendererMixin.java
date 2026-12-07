package dev.colorfulnoteblock.mixin;

import dev.colorfulnoteblock.NoteBlockWorldRenderer;
import net.minecraft.client.render.BufferBuilderStorage;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public class WorldRendererMixin {
    @Shadow
    @Final
    private BufferBuilderStorage bufferBuilders;

    @Inject(method = "renderBlockEntities", at = @At("RETURN"))
    private void colorfulnoteblock$renderNoteBlockOverlaysAndTrajectories(
            MatrixStack matrices,
            WorldRenderState renderState,
            OrderedRenderCommandQueueImpl commandQueue,
            CallbackInfo ci
    ) {
        NoteBlockWorldRenderer.render(matrices, this.bufferBuilders.getEntityVertexConsumers(), renderState);
    }
}
