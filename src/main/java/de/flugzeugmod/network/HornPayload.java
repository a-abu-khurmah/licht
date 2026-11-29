package de.flugzeugmod.network;

import de.flugzeugmod.FlugzeugMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Client -> Server: Der Fahrer drückt die Hupe. */
public record HornPayload() implements CustomPayload {
    public static final HornPayload INSTANCE = new HornPayload();
    public static final CustomPayload.Id<HornPayload> ID = new CustomPayload.Id<>(FlugzeugMod.id("horn"));
    public static final PacketCodec<RegistryByteBuf, HornPayload> CODEC = PacketCodec.unit(INSTANCE);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
