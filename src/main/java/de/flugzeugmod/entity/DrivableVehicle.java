package de.flugzeugmod.entity;

/** Gemeinsame Schnittstelle für Flugzeuge und Autos, damit der Server die Pakete beider verarbeiten kann. */
public interface DrivableVehicle {
    /** Gaspedal / Schub vom Client (0..1), bestimmt den Treibstoffverbrauch. */
    void setTrackedThrottle(float value);

    /** Aufprall mit der angegebenen Stärke – nur auf dem Server. */
    void crash(float impact);

    /** Hupe – nur auf dem Server. Standard: nichts. */
    default void honk() {
    }
}
