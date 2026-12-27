package dev.colorfulnoteblock;

import net.minecraft.network.packet.UnknownCustomPayload;
import net.minecraft.network.packet.s2c.common.CustomPayloadS2CPacket;
import net.minecraft.util.Identifier;

/** Two empty channels let clients without Fabric API receive the server's mode. */
public final class VanillaSoundSync {
    public static final Identifier VANILLA = Identifier.of(SampledNotesMod.MOD_ID, "vanilla_on");
    public static final Identifier SAMPLED = Identifier.of(SampledNotesMod.MOD_ID, "vanilla_off");

    private VanillaSoundSync() {
    }

    public static CustomPayloadS2CPacket packet() {
        Identifier channel = NoteBlockStateManager.isVanillaSoundEnabled() ? VANILLA : SAMPLED;
        return new CustomPayloadS2CPacket(new UnknownCustomPayload(channel));
    }
}
