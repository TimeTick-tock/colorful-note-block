package dev.colorfulnoteblock.mixin;

import dev.colorfulnoteblock.NoteBlockStateManager;
import dev.colorfulnoteblock.SampledNotesGuideBook;
import dev.colorfulnoteblock.VanillaSoundSync;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.network.ClientConnection;
import net.minecraft.server.PlayerManager;
import net.minecraft.server.network.ConnectedClientData;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerManager.class)
public class PlayerManagerMixin {
    @Inject(method = "onPlayerConnect", at = @At("TAIL"))
    private void colorfulnoteblock$giveOrUpgradeGuideBookOnJoin(
            ClientConnection connection,
            ServerPlayerEntity player,
            ConnectedClientData clientData,
            CallbackInfo ci
    ) {
        if (player == null) {
            return;
        }
        player.networkHandler.sendPacket(VanillaSoundSync.packet());
        ItemStack freshBook = SampledNotesGuideBook.createGuideBook();

        PlayerInventory inv = player.getInventory();
        boolean upgradedExisting = false;
        for (int i = 0; i < inv.size(); i++) {
            ItemStack stack = inv.getStack(i);
            if (SampledNotesGuideBook.isGuideBook(stack)) {
                inv.setStack(i, freshBook.copy());
                upgradedExisting = true;
            }
        }

        if (NoteBlockStateManager.markFirstTimeWorldJoin(player.getUuid()) && !upgradedExisting) {
            player.giveOrDropStack(freshBook);
            player.sendMessage(Text.literal(
                    "§6[Colorful Note Block] §f欢迎进入世界！已自动向您的背包发放 §e《Colorful Note Block 使用指南》§f（可随时输入 §b/notebook §f重新领取）。"
            ), false);
        }
    }
}
