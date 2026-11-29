package de.flugzeugmod.client.sound;

import de.flugzeugmod.ModSounds;
import de.flugzeugmod.entity.PlaneEntity;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;

/** Endlos laufendes Motorgeräusch, das dem Flugzeug folgt. Lautstärke und Tonhöhe hängen vom Schub ab. */
public class PlaneEngineSound extends MovingSoundInstance {
    private final PlaneEntity plane;
    private final boolean jet;

    public PlaneEngineSound(PlaneEntity plane) {
        super(plane.getPlaneType().jet ? ModSounds.ENGINE_JET : ModSounds.ENGINE_PROPELLER,
                SoundCategory.NEUTRAL, SoundInstance.createRandom());
        this.plane = plane;
        this.jet = plane.getPlaneType().jet;
        this.repeat = true;
        this.repeatDelay = 0;
        this.volume = 0.0f;
        this.pitch = 0.6f;
        this.x = plane.getX();
        this.y = plane.getY();
        this.z = plane.getZ();
    }

    @Override
    public boolean canPlay() {
        return !plane.isSilent();
    }

    @Override
    public boolean shouldAlwaysPlay() {
        return true; // auch bei Lautstärke 0 weiterlaufen (Motor aus -> an)
    }

    @Override
    public void tick() {
        if (plane.isRemoved()) {
            setDone();
            return;
        }
        x = plane.getX();
        y = plane.getY();
        z = plane.getZ();

        float throttle = plane.getDisplayThrottle();
        float target = plane.isEngineRunning() ? 0.35f + throttle * 0.75f : 0f;
        volume += (target - volume) * 0.1f;
        float targetPitch = jet ? 0.5f + throttle * 1.0f : 0.6f + throttle * 0.8f;
        pitch += (targetPitch - pitch) * 0.1f;
    }
}
