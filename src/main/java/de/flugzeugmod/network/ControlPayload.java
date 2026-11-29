package de.flugzeugmod.network;

import de.flugzeugmod.FlugzeugMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Client -> Server: aktueller Schub (0..1) des Piloten, damit der Server Treibstoff abziehen kann. */
public record ControlPayload(float throttle) implements CustomPayload {
    public static final CustomPayload.Id<ControlPayload> ID = new CustomPayload.Id<>(FlugzeugMod.id("control"));
    public static final PacketCodec<RegistryByteBuf, ControlPayload> CODEC =
            PacketCodec.tuple(PacketCodecs.FLOAT, ControlPayload::throttle, ControlPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
