package de.flugzeugmod.network;

import de.flugzeugmod.entity.DrivableVehicle;
import net.minecraft.entity.Entity;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.MathHelper;

public final class ModNetworking {
    private ModNetworking() {
    }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(ControlPayload.ID, ControlPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(CrashPayload.ID, CrashPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(HornPayload.ID, HornPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(ControlPayload.ID, (payload, context) -> {
            DrivableVehicle vehicle = drivenVehicle(context.player());
            if (vehicle != null) {
                vehicle.setTrackedThrottle(MathHelper.clamp(payload.throttle(), 0f, 1f));
            }
        });

        ServerPlayNetworking.registerGlobalReceiver(CrashPayload.ID, (payload, context) -> {
            DrivableVehicle vehicle = drivenVehicle(context.player());
            if (vehicle != null) {
                vehicle.crash(MathHelper.clamp(payload.impact(), 0f, 3f));
            }
        });

        ServerPlayNetworking.registerGlobalReceiver(HornPayload.ID, (payload, context) -> {
            DrivableVehicle vehicle = drivenVehicle(context.player());
            if (vehicle != null) {
                vehicle.honk();
            }
        });
    }

    /** Gibt das Fahrzeug (Flugzeug oder Auto) zurück, das der Spieler gerade steuert – sonst null. */
    private static DrivableVehicle drivenVehicle(ServerPlayerEntity player) {
        Entity vehicle = player.getVehicle();
        if (vehicle instanceof DrivableVehicle drivable && vehicle.getControllingPassenger() == player) {
            return drivable;
        }
        return null;
    }
}
