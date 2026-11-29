package de.flugzeugmod.client.model;

import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;

import static de.flugzeugmod.client.model.PlaneModels.ACCENT;
import static de.flugzeugmod.client.model.PlaneModels.DARK;
import static de.flugzeugmod.client.model.PlaneModels.FLAME;
import static de.flugzeugmod.client.model.PlaneModels.GLASS;
import static de.flugzeugmod.client.model.PlaneModels.MAIN;
import static de.flugzeugmod.client.model.PlaneModels.METAL;
import static de.flugzeugmod.client.model.PlaneModels.TIRE;
import static de.flugzeugmod.client.model.PlaneModels.WING;

/**
 * Die 3D-Modelle der Autos. Gleiches System wie bei den Flugzeugen:
 * Pixel-Koordinaten, y nach unten, Boden bei y = 24, vorne = -z, Textur mit 8 Farbstreifen.
 * Bei Autos ist der Streifen WING die Innenausstattung und FLAME das Scheinwerferlicht.
 */
public final class CarModels {
    private CarModels() {
    }

    private static ModelPartBuilder part(int band) {
        return ModelPartBuilder.create().uv(0, band * 64);
    }

    /** Rad mit Reifen und Radkappe. Drehpunkt = Radmitte. */
    private static void wheel(ModelPartData root, String name, float x, float y, float z, float radius, float width) {
        float hub = radius * 0.5f;
        root.addChild(name, ModelPartBuilder.create()
                        .uv(0, TIRE * 64).cuboid(-width / 2, -radius, -radius, width, radius * 2, radius * 2)
                        .uv(0, METAL * 64).cuboid(-width / 2 - 0.1f, -hub, -hub, width + 0.2f, hub * 2, hub * 2),
                ModelTransform.origin(x, y, z));
    }

    // ------------------------------------------------------------------
    //  Sportwagen (Cabrio, 2 Sitze)
    // ------------------------------------------------------------------
    public static TexturedModelData createSports() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();

        root.addChild("body_main", part(MAIN)
                .cuboid(-13, 13, -32, 26, 7, 24)   // Vorderwagen
                .cuboid(-13, 15, -8, 26, 5, 24)    // Boden Fahrgastraum
                .cuboid(-13, 13, 16, 26, 7, 16)    // Heck
                .cuboid(-12, 11, -31, 24, 2, 22)   // Motorhaube
                .cuboid(-13, 9, -8, 2, 6, 24)      // Tür rechts
                .cuboid(11, 9, -8, 2, 6, 24)       // Tür links
                .cuboid(-12, 11, 16, 24, 2, 15), ModelTransform.NONE);
        root.addChild("body_accent", part(ACCENT)
                .cuboid(-3, 10.9f, -31, 6, 0.2f, 22)  // Rennstreifen
                .cuboid(-3, 10.9f, 16, 6, 0.2f, 15)
                .cuboid(-12, 7, 28, 24, 1, 4), ModelTransform.NONE); // Spoiler
        root.addChild("body_dark", part(DARK)
                .cuboid(-11, 9, -9, 22, 4, 3)      // Armaturenbrett
                .cuboid(4, 8, -6, 4, 4, 1)         // Lenkrad
                .cuboid(-13, 17, -33, 26, 2, 1)    // Stoßstange vorne
                .cuboid(-13, 17, 32, 26, 2, 1)     // Stoßstange hinten
                .cuboid(-9, 8, 29, 1, 3, 1)        // Spoiler-Halter
                .cuboid(8, 8, 29, 1, 3, 1), ModelTransform.NONE);
        root.addChild("body_interior", part(WING)
                .cuboid(2, 13, -2, 8, 2, 8)        // Sitze
                .cuboid(-10, 13, -2, 8, 2, 8)
                .cuboid(2, 6, 6, 8, 7, 2)          // Lehnen
                .cuboid(-10, 6, 6, 8, 7, 2), ModelTransform.NONE);
        root.addChild("body_glass", part(GLASS)
                .cuboid(-11, 3, -11, 22, 6, 1), ModelTransform.NONE); // Windschutzscheibe
        root.addChild("body_lights", part(FLAME)
                .cuboid(-11, 13.5f, -32.2f, 5, 2, 0.4f)
                .cuboid(6, 13.5f, -32.2f, 5, 2, 0.4f)
                .cuboid(-12, 13.5f, 31.8f, 4, 2, 0.4f)
                .cuboid(8, 13.5f, 31.8f, 4, 2, 0.4f), ModelTransform.NONE);

        root.addChild("steering", ModelPartBuilder.create(), ModelTransform.NONE);
        wheel(root, "wheel_front_left", 12, 20, -20, 4, 3);
        wheel(root, "wheel_front_right", -12, 20, -20, 4, 3);
        wheel(root, "wheel_rear_left", 12, 20, 20, 4, 3);
        wheel(root, "wheel_rear_right", -12, 20, 20, 4, 3);

        return TexturedModelData.of(data, 512, 512);
    }

    // ------------------------------------------------------------------
    //  Geländewagen (offen mit Überrollbügel, 4 Sitze)
    // ------------------------------------------------------------------
    public static TexturedModelData createOffroad() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();

        root.addChild("body_main", part(MAIN)
                .cuboid(-14, 14, -34, 28, 4, 30)   // Fahrgestell vorne
                .cuboid(-14, 14, -4, 28, 4, 30)    // Fahrgestell hinten
                .cuboid(-13, 8, -34, 26, 6, 18)    // Motorhaube
                .cuboid(-14, 8, -16, 2, 6, 42)     // Seite rechts
                .cuboid(12, 8, -16, 2, 6, 42)      // Seite links
                .cuboid(-14, 6, 24, 28, 8, 2), ModelTransform.NONE); // Heckklappe
        root.addChild("body_accent", part(ACCENT)
                .cuboid(-14.2f, 10, -15.8f, 0.4f, 2, 41.6f)
                .cuboid(13.8f, 10, -15.8f, 0.4f, 2, 41.6f)
                .cuboid(-13.2f, 7.8f, -33.8f, 26.4f, 0.4f, 17.6f), ModelTransform.NONE);
        root.addChild("body_dark", part(DARK)
                .cuboid(-13, -6, 8, 2, 14, 2)      // Überrollbügel
                .cuboid(11, -6, 8, 2, 14, 2)
                .cuboid(-13, -8, 8, 26, 2, 2)
                .cuboid(-13, -1, -16.5f, 26, 1, 2) // Scheibenrahmen
                .cuboid(-12, 8, -15, 24, 4, 3)     // Armaturenbrett
                .cuboid(5, 6, -13, 4, 4, 1)        // Lenkrad
                .cuboid(-10, 9, -34.3f, 20, 4, 0.5f) // Kühlergrill
                .cuboid(-15, 15, -35.5f, 30, 2, 2) // Stoßstangen
                .cuboid(-15, 15, 26, 30, 2, 2), ModelTransform.NONE);
        root.addChild("body_interior", part(WING)
                .cuboid(3, 12, -10, 8, 2, 8)
                .cuboid(-11, 12, -10, 8, 2, 8)
                .cuboid(3, 5, -2, 8, 7, 2)
                .cuboid(-11, 5, -2, 8, 7, 2)
                .cuboid(3, 12, 10, 8, 2, 8)
                .cuboid(-11, 12, 10, 8, 2, 8)
                .cuboid(3, 5, 18, 8, 7, 2)
                .cuboid(-11, 5, 18, 8, 7, 2), ModelTransform.NONE);
        root.addChild("body_glass", part(GLASS)
                .cuboid(-12, 0, -16, 24, 8, 1), ModelTransform.NONE);
        root.addChild("body_lights", part(FLAME)
                .cuboid(-13, 9.5f, -34.4f, 3, 3, 0.5f)
                .cuboid(10, 9.5f, -34.4f, 3, 3, 0.5f), ModelTransform.NONE);
        root.addChild("spare_tire", part(TIRE)
                .cuboid(-5, 4, 26, 10, 10, 3), ModelTransform.NONE);

        root.addChild("steering", ModelPartBuilder.create(), ModelTransform.NONE);
        wheel(root, "wheel_front_left", 13, 19, -22, 5, 4);
        wheel(root, "wheel_front_right", -13, 19, -22, 5, 4);
        wheel(root, "wheel_rear_left", 13, 19, 16, 5, 4);
        wheel(root, "wheel_rear_right", -13, 19, 16, 5, 4);

        return TexturedModelData.of(data, 512, 512);
    }

    // ------------------------------------------------------------------
    //  Motocross-Maschine "MX 450" (eigenes Design, 2 Sitze)
    // ------------------------------------------------------------------
    public static TexturedModelData createDirtBike() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();

        root.addChild("body_main", part(MAIN)
                .cuboid(-3.5f, 6, -8, 7, 4, 9)          // Tank
                .cuboid(-3, 7, 1, 6, 3, 10)             // Seitenteile
                .cuboid(-2.5f, 5.5f, 10, 5, 1, 10), ModelTransform.NONE); // Heckkotflügel
        root.addChild("body_accent", part(ACCENT)
                .cuboid(-4.5f, 6.5f, -10, 1.5f, 6, 5)   // Kühlerverkleidung links/rechts
                .cuboid(3, 6.5f, -10, 1.5f, 6, 5)
                .cuboid(-3.1f, 7.5f, 2, 0.2f, 2, 8)     // Startnummernfelder seitlich
                .cuboid(2.9f, 7.5f, 2, 0.2f, 2, 8), ModelTransform.NONE);
        root.addChild("body_dark", part(DARK)
                .cuboid(-3, 12, -6, 6, 7, 8)            // Motor
                .cuboid(-1.5f, 8.5f, -10, 3, 2, 12)     // Rahmen oben
                .cuboid(-5, 17, -2, 2, 1, 2)            // Fußrasten
                .cuboid(3, 17, -2, 2, 1, 2), ModelTransform.NONE);
        root.addChild("body_interior", part(WING)
                .cuboid(-3, 4.5f, -1, 6, 2, 13), ModelTransform.NONE);    // Sitzbank
        root.addChild("body_metal", part(METAL)
                .cuboid(-2.5f, 16, 0, 5, 2, 13)         // Schwinge
                .cuboid(2.5f, 8, 4, 2, 2, 12)           // Auspuff
                .cuboid(2.6f, 10, 0, 1, 6, 1.5f), ModelTransform.NONE);   // Krümmer

        // Lenkkopf: Gabel, Lenker, Kotflügel und Startnummer lenken mit
        root.addChild("steering", ModelPartBuilder.create()
                        .uv(0, METAL * 64)
                        .cuboid(-2.5f, -4, -2.5f, 1, 14, 1)     // Gabelrohre
                        .cuboid(1.5f, -4, -2.5f, 1, 14, 1)
                        .uv(0, DARK * 64)
                        .cuboid(-7, -6, -1, 14, 1, 1)           // Lenker
                        .cuboid(-1, -5, -1.5f, 2, 2, 2)         // Lenkerklemme
                        .uv(0, TIRE * 64)
                        .cuboid(-8, -6.5f, -1.2f, 2, 2, 1.4f)   // Griffe
                        .cuboid(6, -6.5f, -1.2f, 2, 2, 1.4f)
                        .uv(0, MAIN * 64)
                        .cuboid(-2.5f, 1, -10, 5, 1, 9)         // vorderer Kotflügel
                        .uv(0, ACCENT * 64)
                        .cuboid(-3, -5, -3.5f, 6, 6, 1),        // Startnummerntafel
                ModelTransform.origin(0, 8, -11));

        wheel(root, "wheel_front_left", 0, 18, -14, 6, 2);
        wheel(root, "wheel_rear_left", 0, 18, 13, 6, 2.5f);
        root.addChild("wheel_front_right", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("wheel_rear_right", ModelPartBuilder.create(), ModelTransform.NONE);

        return TexturedModelData.of(data, 512, 512);
    }

    // ------------------------------------------------------------------
    //  Moderne Motoryacht mit Salon (Innenausstattung), Steuerstand,
    //  Achterdeck, Sonnendeck und Badeplattform. Bänder: WING = Teakholz, FLAME = Polster.
    // ------------------------------------------------------------------
    public static TexturedModelData createYacht() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();

        // ---- Rumpf ----
        root.addChild("hull", part(MAIN)
                .cuboid(-10, 16, -22, 20, 8, 50)            // Rumpf
                .cuboid(-8, 16, -27, 16, 8, 5)              // Bug (verjüngt)
                .cuboid(-5, 16.5f, -31, 10, 7, 4)
                .cuboid(-2, 17, -34, 4, 5, 3), ModelTransform.NONE);
        root.addChild("hull_stripe", part(ACCENT)
                .cuboid(-10.1f, 18.5f, -21.9f, 20.2f, 2, 49.8f)
                .cuboid(-8.1f, 18.5f, -26.9f, 16.2f, 2, 4.8f)
                .cuboid(-5.1f, 18.5f, -30.9f, 10.2f, 2, 3.8f), ModelTransform.NONE);
        root.addChild("hull_bottom", part(DARK)
                .cuboid(-10.05f, 22.5f, -21.95f, 20.1f, 1.5f, 49.9f), ModelTransform.NONE);

        // ---- Decks (Teak) ----
        root.addChild("decks", part(WING)
                .cuboid(-9.5f, 15.5f, -26, 19, 0.5f, 53)    // Hauptdeck
                .cuboid(-9, 21, 28, 18, 1, 4), ModelTransform.NONE); // Badeplattform

        // ---- Aufbau / Salon ----
        root.addChild("cabin", part(MAIN)
                .cuboid(-8.5f, 13, -12, 0.5f, 2.5f, 24)     // Brüstung links
                .cuboid(8, 13, -12, 0.5f, 2.5f, 24)         // Brüstung rechts
                .cuboid(-9, 4, -13, 18, 1.5f, 26)          // Dach (hoch genug für freie Sicht)
                .cuboid(-9, 4, 13, 18, 1, 8)               // Hardtop über dem Achterdeck
                .cuboid(-9.5f, 13, 19, 0.5f, 2.5f, 9)       // Achterdeck-Brüstung
                .cuboid(9, 13, 19, 0.5f, 2.5f, 9), ModelTransform.NONE);
        root.addChild("windows", part(GLASS)
                .cuboid(-8.5f, 5.5f, -12, 0.5f, 7.5f, 24)   // Seitenfenster
                .cuboid(8, 5.5f, -12, 0.5f, 7.5f, 24)
                .cuboid(-8.5f, 5.5f, -12.5f, 17, 10, 0.5f)  // Frontscheibe
                .cuboid(-8.5f, 5.5f, 12, 17, 10, 0.3f), ModelTransform.NONE); // Glas-Schiebetür
        root.addChild("frame", part(DARK)
                .cuboid(-8.5f, 5, 19.5f, 0.5f, 10.5f, 0.5f) // Stützen Hardtop
                .cuboid(8, 5, 19.5f, 0.5f, 10.5f, 0.5f)
                .cuboid(-1, 0.5f, -2, 2, 3.5f, 2)           // Mast
                .cuboid(-0.2f, 12.9f, -12, 0.4f, 2.6f, 0.5f), ModelTransform.NONE);
        root.addChild("chrome", part(METAL)
                .cuboid(-4, -0.5f, -2.5f, 8, 1, 3)          // Radar
                .cuboid(-9.8f, 12, -25, 0.3f, 0.3f, 13)     // Reling vorne links/rechts
                .cuboid(9.5f, 12, -25, 0.3f, 0.3f, 13)
                .cuboid(-9.8f, 12, 20, 0.3f, 0.3f, 8)       // Reling achtern
                .cuboid(9.5f, 12, 20, 0.3f, 0.3f, 8)
                .cuboid(4, 9.5f, -8.8f, 3, 3, 0.4f), ModelTransform.NONE); // Steuerrad

        // ---- Innenausstattung (durch die Fenster sichtbar) ----
        root.addChild("interior_wood", part(WING)
                .cuboid(-3, 13, 1, 5, 0.5f, 7)              // Salontisch
                .cuboid(4.5f, 11.8f, 3, 3.4f, 0.3f, 8)      // Küchen-Arbeitsplatte
                .cuboid(-3, 12, 15, 6, 0.5f, 4), ModelTransform.NONE); // Tisch Achterdeck
        root.addChild("interior_dark", part(DARK)
                .cuboid(-1, 13.5f, 4, 1, 2, 1)              // Tischbein
                .cuboid(2, 11, -11.5f, 6, 4.5f, 3)          // Steuerkonsole
                .cuboid(2.5f, 10.8f, -11, 2, 1, 1.5f)       // Bildschirm Navigation
                .cuboid(7.4f, 8.5f, -6, 0.4f, 3, 5)         // Fernseher
                .cuboid(-0.5f, 13.2f, 16.5f, 1, 2.5f, 1), ModelTransform.NONE);
        root.addChild("interior_white", part(MAIN)
                .cuboid(4.5f, 12, 3, 3.4f, 4, 8), ModelTransform.NONE); // Küchenzeile
        root.addChild("upholstery", part(FLAME)
                .cuboid(-7.8f, 13, -2, 4, 2.5f, 12)         // Salonsofa
                .cuboid(-8, 9.5f, -2, 1, 3.5f, 12)          // Rückenlehne
                .cuboid(-7.8f, 13, 9, 9, 2.5f, 2.5f)        // Sofa-Ecke (L-Form)
                .cuboid(3.5f, 12.5f, -6, 4, 1, 3)           // Steuersitz
                .cuboid(3.5f, 9, -3.3f, 4, 3.5f, 0.6f)      // Lehne Steuersitz
                .cuboid(-8.5f, 13, 21, 17, 2.5f, 4)         // Sofa Achterdeck
                .cuboid(-9, 10, 25, 18, 3, 1)               // Lehne Achterdeck
                .cuboid(-6, 14, -24, 12, 1.5f, 9), ModelTransform.NONE); // Sonnenliege am Bug

        // ---- Ruder (dreht beim Lenken) und leere Radteile ----
        root.addChild("steering", part(METAL)
                .cuboid(-0.5f, 0, -1, 1, 3, 3), ModelTransform.origin(0, 22, 27));
        root.addChild("wheel_front_left", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("wheel_front_right", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("wheel_rear_left", ModelPartBuilder.create(), ModelTransform.NONE);
        root.addChild("wheel_rear_right", ModelPartBuilder.create(), ModelTransform.NONE);

        return TexturedModelData.of(data, 512, 512);
    }
}
