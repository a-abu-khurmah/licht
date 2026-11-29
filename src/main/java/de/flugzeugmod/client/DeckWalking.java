package de.flugzeugmod.client;

import de.flugzeugmod.entity.CarEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Eigene kleine "Schiffs-Physik": Man kann auf der Yacht herumlaufen, auch während sie fährt.
 * <p>
 * Läuft auf dem Client des Spielers (Minecraft vertraut der Position des eigenen Spielers):
 * <ol>
 *   <li><b>Mitnehmen:</b> Steht man auf der Yacht, wird man jeden Tick um genau die Strecke und
 *       Drehung verschoben, die die Yacht in diesem Tick gefahren ist.</li>
 *   <li><b>Boden:</b> Decks, Treppenstufe und Badeplattform sind unsichtbare Böden
 *       (in Yacht-Koordinaten, drehen also mit).</li>
 *   <li><b>Wände:</b> Reling und Salonwände halten einen auf dem Schiff; in den Salon kommt man
 *       durch die offene Tür am Heck, ins Wasser über die Badeplattform.</li>
 * </ol>
 * Alle Maße sind Modell-Pixel aus CarModels.createYacht() (x = seitlich, z = vorne/hinten, y nach unten).
 */
public final class DeckWalking {
    /** Begehbare Flächen: halbe Breite, z von, z bis, Bodenhöhe (Modell-y). */
    private record Floor(float halfWidth, float zFrom, float zTo, float y) {
    }

    private static final Floor[] FLOORS = {
            new Floor(9.3f, -22f, 25.5f, 15.5f),   // Hauptdeck inkl. Salon und Achterdeck
            new Floor(7.8f, -27f, -22f, 15.5f),    // Bug
            new Floor(4.8f, -31f, -27f, 15.5f),    // Bugspitze
            new Floor(8.5f, 25.5f, 28f, 18.5f),    // Stufe zur Badeplattform
            new Floor(8.8f, 28f, 32f, 21f),        // Badeplattform
    };
    private static final float CABIN_HALF = 8.5f;  // Salon-Seitenwände bei x = ±8,5
    private static final float CABIN_FRONT = -12.5f;
    private static final float CABIN_BACK = 12f;   // offene Glastür
    private static final float STERN_END = 32f;    // hier darf man ins Wasser

    private static int standingOn = -1;           // Entity-ID der Yacht, auf der man steht
    private static double lastLocalX;
    private static double lastLocalZ;
    private static boolean hasLast;

    private DeckWalking() {
    }

    public static void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || player.hasVehicle() || player.isSpectator()
                || player.getAbilities().flying) {
            reset();
            return;
        }
        CarEntity yacht = nearestYacht(client, player);
        if (yacht == null) {
            reset();
            return;
        }
        float k = yacht.getCarType().scale / 16f; // Modell-Pixel -> Blöcke

        // 1) Mitnehmen: Bewegung und Drehung der Yacht in diesem Tick übertragen
        if (standingOn == yacht.getId()) {
            float yawDelta = MathHelper.wrapDegrees(yacht.getYaw() - yacht.lastYaw);
            Vec3d before = new Vec3d(yacht.lastX, yacht.lastY, yacht.lastZ);
            Vec3d now = new Vec3d(yacht.getX(), yacht.getY(), yacht.getZ());
            Vec3d rel = new Vec3d(player.getX(), player.getY(), player.getZ()).subtract(before)
                    .rotateY(-yawDelta * MathHelper.RADIANS_PER_DEGREE);
            Vec3d carried = now.add(rel);
            player.setPosition(carried.x, carried.y, carried.z);
            if (yawDelta != 0f) {
                player.setYaw(player.getYaw() + yawDelta);
                player.setHeadYaw(player.getHeadYaw() + yawDelta);
                player.setBodyYaw(player.getBodyYaw() + yawDelta);
            }
        }

        // Position in Yacht-Koordinaten (Modell-Pixel)
        float yawRad = yacht.getYaw() * MathHelper.RADIANS_PER_DEGREE;
        Vec3d off = new Vec3d(player.getX() - yacht.getX(), 0, player.getZ() - yacht.getZ()).rotateY(yawRad);
        double mx = off.x / k;
        double mz = -off.z / k;
        double feet = player.getY() - yacht.getY();
        double r = 0.3 / k; // Spielerradius in Modell-Pixeln

        Floor floor = floorAt(mx, mz);
        boolean onBoard = floor != null && feet < (24 - floor.y()) * k + 1.2;

        // 3) Wände (nur an Bord und nicht beim hohen Sprung)
        if (onBoard && hasLast) {
            // Reling: seitlich nicht herunterfallen (Badeplattform hinten bleibt offen)
            double half = floor.halfWidth() - r;
            mx = MathHelper.clamp(mx, -half, half);
            if (mz < -31 + r) mz = -31 + r;
            // Salon-Seitenwände: von innen nach außen und umgekehrt blockieren
            boolean inCabinZ = mz > CABIN_FRONT && mz < CABIN_BACK;
            if (inCabinZ) {
                for (int side : new int[]{-1, 1}) {
                    double wall = side * CABIN_HALF;
                    boolean wasInside = Math.abs(lastLocalX) < CABIN_HALF;
                    boolean isInside = Math.abs(mx) < CABIN_HALF;
                    if (wasInside && !isInside && Math.signum(mx) == side) mx = wall - side * r;
                    if (!wasInside && isInside && Math.signum(lastLocalX) == side) mx = wall + side * r;
                }
            }
            // Frontscheibe
            if (Math.abs(mx) < CABIN_HALF) {
                if (lastLocalZ >= CABIN_FRONT && mz < CABIN_FRONT + r) mz = CABIN_FRONT + r;
                if (lastLocalZ < CABIN_FRONT && mz > CABIN_FRONT - r) mz = CABIN_FRONT - r;
            }
            floor = floorAt(mx, mz);
            if (floor == null) floor = floorAt(lastLocalX, lastLocalZ);
        }

        // 2) Boden
        boolean standing = false;
        if (floor != null) {
            double floorY = (24 - floor.y()) * k;
            Vec3d vel = player.getVelocity();
            if (feet >= floorY - 0.6 && feet <= floorY + 0.35 && vel.y <= 0.08) {
                feet = floorY;
                player.setVelocity(vel.x, 0, vel.z);
                player.setOnGround(true);
                player.fallDistance = 0;
                standing = true;
            }
        }

        // zurück in Weltkoordinaten
        Vec3d world = new Vec3d(mx * k, 0, -mz * k).rotateY(-yawRad);
        if (floor != null || standing) {
            player.setPosition(yacht.getX() + world.x, yacht.getY() + feet, yacht.getZ() + world.z);
        }

        standingOn = standing ? yacht.getId() : -1;
        lastLocalX = mx;
        lastLocalZ = mz;
        hasLast = floor != null;
    }

    private static Floor floorAt(double mx, double mz) {
        Floor best = null;
        for (Floor f : FLOORS) {
            if (Math.abs(mx) <= f.halfWidth() && mz >= f.zFrom() && mz <= f.zTo()) {
                if (best == null || f.y() < best.y()) best = f; // höchster Boden gewinnt (kleineres y = höher)
            }
        }
        if (best == null && mz > STERN_END) return null;
        return best;
    }

    private static CarEntity nearestYacht(MinecraftClient client, ClientPlayerEntity player) {
        CarEntity best = null;
        double bestDist = 16 * 16;
        for (Entity e : client.world.getEntities()) {
            if (e instanceof CarEntity car && car.getCarType().boat) {
                double d = car.squaredDistanceTo(player);
                if (d < bestDist) {
                    bestDist = d;
                    best = car;
                }
            }
        }
        return best;
    }

    private static void reset() {
        standingOn = -1;
        hasLast = false;
    }
}
