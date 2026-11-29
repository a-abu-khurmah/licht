package de.flugzeugmod.client.sound;

import de.flugzeugmod.ModSounds;
import de.flugzeugmod.entity.CarEntity;
import de.flugzeugmod.entity.CarType;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;

/** Motorgeräusch des Autos: Tonhöhe steigt mit der Geschwindigkeit (wie Drehzahl). */
public class CarEngineSound extends MovingSoundInstance {
    private final CarEntity car;
    private final float basePitch;

    public CarEngineSound(CarEntity car) {
        super(car.getCarType().bike ? ModSounds.ENGINE_BIKE : ModSounds.ENGINE_CAR,
                SoundCategory.NEUTRAL, SoundInstance.createRandom());
        this.car = car;
        this.basePitch = car.getCarType().bike ? 0.8f : car.getCarType().boat ? 0.42f
                : car.getCarType() == CarType.SPORTS ? 0.75f : 0.6f;
        this.repeat = true;
        this.repeatDelay = 0;
        this.volume = 0.0f;
        this.pitch = basePitch;
        this.x = car.getX();
        this.y = car.getY();
        this.z = car.getZ();
    }

    @Override
    public boolean canPlay() {
        return !car.isSilent();
    }

    @Override
    public boolean shouldAlwaysPlay() {
        return true;
    }

    @Override
    public void tick() {
        if (car.isRemoved()) {
            setDone();
            return;
        }
        x = car.getX();
        y = car.getY();
        z = car.getZ();

        float rel = Math.abs(car.getSpeed()) / car.getCarType().maxSpeed;
        float target = car.isEngineRunning() ? 0.35f + rel * 0.5f : 0f;
        volume += (target - volume) * 0.15f;
        // kleine "Schaltpunkte": Drehzahl fällt bei 40 % und 70 % kurz ab
        float rpm = rel < 0.4f ? rel / 0.4f : rel < 0.7f ? (rel - 0.4f) / 0.3f : (rel - 0.7f) / 0.3f;
        float targetPitch = basePitch + rpm * 0.6f + rel * 0.3f;
        pitch += (targetPitch - pitch) * 0.2f;
    }
}
