package de.flugzeugmod.entity;

import net.minecraft.util.math.Vec3d;

/**
 * Alle Werte eines Autotyps. Geschwindigkeiten in Blöcken pro Tick (1 Block/Tick = 72 km/h).
 * Sitzpositionen in Modell-Pixeln (Boden = y 24, vorne = -z). Der erste Sitz ist der Fahrersitz.
 */
public enum CarType {
    //               id             scale breite höhe  maxSpeed beschl. bremse lenken  stufe maxFuel verbrauch leben radPx
    SPORTS("sports_car",            1.0f,  2.0f, 1.1f, 1.10f,   0.030f, 0.06f, 4.5f,  1.0f, 8000,   0.6f,     30f,  4f, false, false, 0f,
            new float[][]{{6, 13, 0}, {-6, 13, 0}}),
    OFFROAD("offroad_car",          1.15f, 2.2f, 1.5f, 0.80f,   0.022f, 0.05f, 3.8f,  1.3f, 10000,  0.8f,     55f,  5f, false, false, 0f,
            new float[][]{{7, 12, -6}, {-7, 12, -6}, {7, 12, 14}, {-7, 12, 14}}),
    // Motocross-Maschine: schnell, spritzig, wendig, klettert 1,5 Blöcke – legt sich in Kurven
    DIRT_BIKE("dirt_bike",          1.0f,  1.0f, 1.4f, 1.55f,   0.045f, 0.07f, 5.5f,  1.5f, 6000,   0.4f,     25f,  6f, true, false, 13f,
            new float[][]{{0, 5, 1}, {0, 5, 8}}),
    // Moderne Motoryacht: fährt nur auf dem Wasser. Sitz 0 = Steuerstand, dann Salon, Achterdeck, Sonnendeck
    YACHT("yacht",                  2.5f,  3.2f, 1.2f, 0.85f,   0.012f, 0.02f, 2.2f,  0.5f, 30000,  1.2f,    150f,  6f, false, true, 28f,
            new float[][]{{5.5f, 12.5f, -4}, {-6, 13, 0}, {-6, 13, 6}, {-4, 13, 22}, {4, 13, 22}, {-3, 14, -20}, {3, 14, -20}});

    public final String id;
    public final float scale;
    public final float width;
    public final float height;
    public final float maxSpeed;
    public final float acceleration;
    public final float brake;
    /** Grad pro Tick bei voller Lenkung. */
    public final float turnRate;
    /** Wie hohe Stufen das Auto hochfahren kann (in Blöcken). */
    public final float stepHeight;
    public final int maxFuel;
    public final float fuelUse;
    public final float maxHealth;
    /** Radradius in Blöcken (für die Raddrehung). */
    public final float wheelRadius;
    /** Motorrad: legt sich in die Kurve und macht Wheelies. */
    public final boolean bike;
    /** Boot: schwimmt, fährt nur im Wasser. */
    public final boolean boat;
    /** Drehpunkt (Modell-z) fürs Anheben der Front (Wheelie / Bug hebt sich). */
    public final float pivotZ;
    private final Vec3d[] seats;

    CarType(String id, float scale, float width, float height, float maxSpeed, float acceleration, float brake,
            float turnRate, float stepHeight, int maxFuel, float fuelUse, float maxHealth, float wheelRadiusPx,
            boolean bike, boolean boat, float pivotZ, float[][] seatsModel) {
        this.bike = bike;
        this.boat = boat;
        this.pivotZ = pivotZ;
        this.id = id;
        this.scale = scale;
        this.width = width;
        this.height = height;
        this.maxSpeed = maxSpeed;
        this.acceleration = acceleration;
        this.brake = brake;
        this.turnRate = turnRate;
        this.stepHeight = stepHeight;
        this.maxFuel = maxFuel;
        this.fuelUse = fuelUse;
        this.maxHealth = maxHealth;
        this.wheelRadius = wheelRadiusPx * scale / 16f;
        this.seats = new Vec3d[seatsModel.length];
        for (int i = 0; i < seatsModel.length; i++) {
            float[] s = seatsModel[i];
            this.seats[i] = new Vec3d(s[0] * scale / 16.0, (24.0 - s[1]) * scale / 16.0, -s[2] * scale / 16.0);
        }
    }

    public int seatCount() {
        return seats.length;
    }

    public Vec3d seat(int index) {
        return seats[Math.min(index, seats.length - 1)];
    }

    public String translationKey() {
        return "entity.flugzeugmod." + id;
    }
}
