package de.flugzeugmod.network;

import de.flugzeugmod.FlugzeugMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Client -> Server: Der Pilot hat einen Aufprall erkannt (Stärke = Aufprallgeschwindigkeit). */
public record CrashPayload(float impact) implements CustomPayload {
    public static final CustomPayload.Id<CrashPayload> ID = new CustomPayload.Id<>(FlugzeugMod.id("crash"));
    public static final PacketCodec<RegistryByteBuf, CrashPayload> CODEC =
            PacketCodec.tuple(PacketCodecs.FLOAT, CrashPayload::impact, CrashPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
