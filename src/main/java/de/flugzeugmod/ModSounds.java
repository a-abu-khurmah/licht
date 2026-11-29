package de.flugzeugmod;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

public final class ModSounds {
    public static final SoundEvent ENGINE_PROPELLER = register("engine_propeller");
    public static final SoundEvent ENGINE_JET = register("engine_jet");
    public static final SoundEvent CRASH = register("crash");
    public static final SoundEvent STALL_WARNING = register("stall_warning");
    public static final SoundEvent REFUEL = register("refuel");
    public static final SoundEvent ENGINE_CAR = register("engine_car");
    public static final SoundEvent ENGINE_BIKE = register("engine_bike");
    public static final SoundEvent HORN = register("horn");

    private ModSounds() {
    }

    private static SoundEvent register(String name) {
        Identifier id = FlugzeugMod.id(name);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }

    public static void init() {
        // Lädt die Klasse und registriert damit alle Sounds.
    }
}
