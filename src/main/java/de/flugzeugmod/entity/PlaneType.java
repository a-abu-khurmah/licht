package de.flugzeugmod.entity;

import net.minecraft.util.math.Vec3d;

/**
 * Alle Werte eines Flugzeugtyps an einer Stelle.
 * Geschwindigkeiten sind in Blöcken pro Tick (1 Block/Tick = 72 km/h).
 * Sitzpositionen werden in Modell-Pixeln angegeben (wie im Modell, Boden = y 24, Nase = -z)
 * und automatisch in Welt-Koordinaten umgerechnet.
 */
public enum PlaneType {
    //          id                 scale  breite höhe  maxSpeed abheben beschl.  drehen neigen maxFuel verbrauch leben  jet
    PROPELLER("propeller_plane",  1.25f, 2.6f, 1.6f, 1.20f,   0.55f,  0.012f,  3.0f,  2.2f,  12000,  1.0f,     40f,  false,
            new float[][]{{0, 12, -8}, {0, 12, 4}}),
    JET("jet",                    1.5f,  2.8f, 1.8f, 2.20f,   1.00f,  0.010f,  3.5f,  2.8f,  16000,  2.0f,     60f,  true,
            new float[][]{{0, 16, -14}}),
    TRANSPORT("transport_plane",  2.0f,  4.0f, 2.6f, 0.95f,   0.50f,  0.008f,  1.8f,  1.4f,  24000,  1.5f,     90f,  false,
            new float[][]{{-3.5f, 17, -14}, {3.5f, 17, -14}, {-3.5f, 17, -2}, {3.5f, 17, -2}});

    public final String id;
    /** Render-Skalierung des Modells. */
    public final float scale;
    public final float width;
    public final float height;
    public final float maxSpeed;
    public final float takeoffSpeed;
    public final float acceleration;
    /** Grad pro Tick. */
    public final float turnRate;
    /** Grad pro Tick. */
    public final float pitchRate;
    public final int maxFuel;
    /** Verbrauch pro Tick bei Vollgas. */
    public final float fuelUse;
    public final float maxHealth;
    public final boolean jet;
    private final Vec3d[] seats;

    PlaneType(String id, float scale, float width, float height, float maxSpeed, float takeoffSpeed,
              float acceleration, float turnRate, float pitchRate, int maxFuel, float fuelUse,
              float maxHealth, boolean jet, float[][] seatsModel) {
        this.id = id;
        this.scale = scale;
        this.width = width;
        this.height = height;
        this.maxSpeed = maxSpeed;
        this.takeoffSpeed = takeoffSpeed;
        this.acceleration = acceleration;
        this.turnRate = turnRate;
        this.pitchRate = pitchRate;
        this.maxFuel = maxFuel;
        this.fuelUse = fuelUse;
        this.maxHealth = maxHealth;
        this.jet = jet;
        this.seats = new Vec3d[seatsModel.length];
        for (int i = 0; i < seatsModel.length; i++) {
            float[] s = seatsModel[i];
            // Modell: Pixel, y nach unten, Boden bei 24, Nase bei -z  ->  Welt: Blöcke, y nach oben, vorne = +z
            this.seats[i] = new Vec3d(
                    s[0] * scale / 16.0,
                    (24.0 - s[1]) * scale / 16.0,
                    -s[2] * scale / 16.0);
        }
    }

    public int seatCount() {
        return seats.length;
    }

    /** Sitzposition relativ zum Flugzeug (ohne Drehung), x = seitlich, y = oben, z = vorne. */
    public Vec3d seat(int index) {
        return seats[Math.min(index, seats.length - 1)];
    }

    public String translationKey() {
        return "entity.flugzeugmod." + id;
    }
}
