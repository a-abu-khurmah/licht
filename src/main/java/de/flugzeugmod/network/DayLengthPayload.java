package de.flugzeugmod.network;

import de.flugzeugmod.FlugzeugMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Server -> Client: aktuelle Länge von Tag und Nacht (in Minuten), damit die Sonne flüssig läuft. */
public record DayLengthPayload(float dayMinutes, float nightMinutes) implements CustomPayload {
    public static final CustomPayload.Id<DayLengthPayload> ID = new CustomPayload.Id<>(FlugzeugMod.id("day_length"));
    public static final PacketCodec<RegistryByteBuf, DayLengthPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.FLOAT, DayLengthPayload::dayMinutes,
            PacketCodecs.FLOAT, DayLengthPayload::nightMinutes,
            DayLengthPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
