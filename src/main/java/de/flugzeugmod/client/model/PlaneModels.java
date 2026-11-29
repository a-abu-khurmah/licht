package de.flugzeugmod.client.model;

import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;

/**
 * Die 3D-Modelle der Flugzeuge, aus Quadern zusammengesetzt (wie in Blockbench).
 * <p>
 * Koordinaten in Pixeln (1/16 Block): y zeigt nach UNTEN, Boden ist y = 24, die Nase zeigt nach -z.
 * <p>
 * Die Textur (512x512) ist in 8 waagrechte Farbstreifen à 64 px aufgeteilt. Jeder Quader
 * bekommt den Streifen seiner Farbe – so kann man die Farben einfach im PNG ändern.
 */
public final class PlaneModels {
    public static final int MAIN = 0;   // Rumpffarbe
    public static final int ACCENT = 1; // Zierstreifen
    public static final int DARK = 2;   // Motor, Fahrwerk
    public static final int GLASS = 3;  // Scheiben (halbtransparent)
    public static final int TIRE = 4;   // Reifen, Propellerblätter
    public static final int METAL = 5;  // Spinner, Chrom
    public static final int WING = 6;   // Flügel
    public static final int FLAME = 7;  // Triebwerksflamme

    private static final int TEX_SIZE = 512;

    private PlaneModels() {
    }

    private static ModelPartBuilder part(int band) {
        return ModelPartBuilder.create().uv(0, band * 64);
    }

    private static ModelPartBuilder empty() {
        return ModelPartBuilder.create();
    }

    // ------------------------------------------------------------------
    //  Sportflugzeug (Tiefdecker, 2 Sitze hintereinander)
    // ------------------------------------------------------------------
    public static TexturedModelData createPropeller() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();

        root.addChild("body_main", part(MAIN)
                .cuboid(-6, 8, -20, 12, 12, 36)
                .cuboid(-4, 9, 16, 8, 9, 14)
                .cuboid(-2.5f, 10, 30, 5, 6, 8), ModelTransform.NONE);
        root.addChild("body_accent", part(ACCENT)
                .cuboid(-5, 9, -28, 10, 10, 8)
                .cuboid(-6.2f, 12, -19.9f, 12.4f, 2, 35.8f)
                .cuboid(-40, 17.5f, -14.5f, 6, 3, 15)
                .cuboid(34, 17.5f, -14.5f, 6, 3, 15), ModelTransform.NONE);
        root.addChild("body_dark", part(DARK)
                .cuboid(-5, 7.8f, -14, 10, 0.3f, 16)
                .cuboid(-6.5f, 16, -24, 1, 1, 4)
                .cuboid(5.5f, 16, -24, 1, 1, 4), ModelTransform.NONE);
        root.addChild("body_glass", part(GLASS)
                .cuboid(-5, 3, -16, 10, 5, 1), ModelTransform.NONE);
        root.addChild("body_metal", part(METAL)
                .cuboid(-1.5f, 12.5f, -31, 3, 3, 3), ModelTransform.NONE);
        root.addChild("body_wing", part(WING)
                .cuboid(-40, 18, -14, 80, 2, 14), ModelTransform.NONE);

        root.addChild("propeller", part(TIRE)
                .cuboid(-1, -12, -0.5f, 2, 24, 1), ModelTransform.origin(0, 14, -31.5f));
        root.addChild("propeller_left", empty(), ModelTransform.NONE);
        root.addChild("propeller_right", empty(), ModelTransform.NONE);
        root.addChild("flame", empty(), ModelTransform.NONE);

        root.addChild("elevator", part(WING)
                .cuboid(-14, -1, 0, 28, 2, 7), ModelTransform.origin(0, 12, 36));
        root.addChild("rudder", part(ACCENT)
                .cuboid(-1, -12, 0, 2, 12, 8), ModelTransform.origin(0, 10, 34));
        root.addChild("aileron_left", part(WING)
                .cuboid(-6, -1, 0, 12, 2, 3), ModelTransform.origin(-32, 19, 0));
        root.addChild("aileron_right", part(WING)
                .cuboid(-6, -1, 0, 12, 2, 3), ModelTransform.origin(32, 19, 0));

        ModelPartData gear = root.addChild("gear", empty(), ModelTransform.NONE);
        gear.addChild("struts", part(DARK)
                .cuboid(-0.5f, 19, -25, 1, 3, 1)
                .cuboid(-9, 20, -6, 1, 2, 1)
                .cuboid(8, 20, -6, 1, 2, 1), ModelTransform.NONE);
        gear.addChild("wheels", part(TIRE)
                .cuboid(-1, 21, -26.5f, 2, 3, 3)
                .cuboid(-10, 21, -7.5f, 2, 3, 3)
                .cuboid(8, 21, -7.5f, 2, 3, 3), ModelTransform.NONE);

        return TexturedModelData.of(data, TEX_SIZE, TEX_SIZE);
    }

    // ------------------------------------------------------------------
    //  Düsenjet (Deltaflügel, 1 Sitz, einziehbares Fahrwerk)
    // ------------------------------------------------------------------
    public static TexturedModelData createJet() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();

        root.addChild("body_main", part(MAIN)
                .cuboid(-5, 10, -24, 10, 10, 44)
                .cuboid(-3.5f, 11.5f, -36, 7, 7, 12), ModelTransform.NONE);
        root.addChild("body_accent", part(ACCENT)
                .cuboid(-5.2f, 13, -23.8f, 10.4f, 2, 43.6f)
                .cuboid(-30, 16.8f, 2, 3, 2.4f, 10)
                .cuboid(27, 16.8f, 2, 3, 2.4f, 10), ModelTransform.NONE);
        root.addChild("body_dark", part(DARK)
                .cuboid(-1.5f, 13.5f, -42, 3, 3, 6)
                .cuboid(-8, 12, -8, 3, 7, 20)
                .cuboid(5, 12, -8, 3, 7, 20)
                .cuboid(-4, 11, 20, 8, 8, 4), ModelTransform.NONE);
        root.addChild("body_glass", part(GLASS)
                .cuboid(-3.5f, 3, -22, 7, 7, 14), ModelTransform.NONE);
        root.addChild("body_metal", empty(), ModelTransform.NONE);
        root.addChild("body_wing", part(WING)
                .cuboid(-14, 17, -12, 28, 2, 6)
                .cuboid(-22, 17, -6, 44, 2, 8)
                .cuboid(-30, 17, 2, 60, 2, 10), ModelTransform.NONE);

        root.addChild("propeller", empty(), ModelTransform.NONE);
        root.addChild("propeller_left", empty(), ModelTransform.NONE);
        root.addChild("propeller_right", empty(), ModelTransform.NONE);
        root.addChild("flame", part(FLAME)
                .cuboid(-3, -3, 0, 6, 6, 8), ModelTransform.origin(0, 15, 24));

        root.addChild("elevator", part(WING)
                .cuboid(-13, -1, 0, 26, 2, 7), ModelTransform.origin(0, 15, 14));
        root.addChild("rudder", part(ACCENT)
                .cuboid(-1, -12, 0, 2, 12, 11), ModelTransform.origin(0, 10, 8));
        root.addChild("aileron_left", part(WING)
                .cuboid(-6, -1, 0, 12, 2, 3), ModelTransform.origin(-24, 18, 12));
        root.addChild("aileron_right", part(WING)
                .cuboid(-6, -1, 0, 12, 2, 3), ModelTransform.origin(24, 18, 12));

        ModelPartData gear = root.addChild("gear", empty(), ModelTransform.NONE);
        gear.addChild("struts", part(DARK)
                .cuboid(-0.5f, 20, -28, 1, 2, 1)
                .cuboid(-7.5f, 19, 4, 1, 3, 1)
                .cuboid(6.5f, 19, 4, 1, 3, 1), ModelTransform.NONE);
        gear.addChild("wheels", part(TIRE)
                .cuboid(-1, 21, -29.5f, 2, 3, 3)
                .cuboid(-8.5f, 21, 3, 2, 3, 3)
                .cuboid(6.5f, 21, 3, 2, 3, 3), ModelTransform.NONE);

        return TexturedModelData.of(data, TEX_SIZE, TEX_SIZE);
    }

    // ------------------------------------------------------------------
    //  Transportflugzeug (Schulterdecker, 2 Motoren, 4 Sitze in der Kabine)
    // ------------------------------------------------------------------
    public static TexturedModelData createTransport() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();

        root.addChild("body_main", part(MAIN)
                .cuboid(-7, 18, -24, 14, 2, 40)          // Boden
                .cuboid(-7, 12, -24, 1, 6, 40)           // Wand links
                .cuboid(6, 12, -24, 1, 6, 40)            // Wand rechts
                .cuboid(-7.2f, 4.5f, -24, 14.4f, 0.5f, 40) // Dach
                .cuboid(-6, 12, -32, 12, 7, 8)           // Nase
                .cuboid(-5, 9, 16, 10, 9, 14)            // Heck
                .cuboid(-3, 8, 30, 6, 6, 10), ModelTransform.NONE);
        root.addChild("body_accent", part(ACCENT)
                .cuboid(-7.2f, 14, -23.8f, 0.4f, 2, 39.6f)
                .cuboid(6.8f, 14, -23.8f, 0.4f, 2, 39.6f), ModelTransform.NONE);
        root.addChild("body_dark", part(DARK)
                .cuboid(-21, 5, -22, 6, 6, 12)
                .cuboid(15, 5, -22, 6, 6, 12), ModelTransform.NONE);
        root.addChild("body_glass", part(GLASS)
                .cuboid(-7, 5, -24, 14, 7, 40)
                .cuboid(-6, 7, -31, 12, 5, 7), ModelTransform.NONE);
        root.addChild("body_metal", part(METAL)
                .cuboid(-19.5f, 6.5f, -24, 3, 3, 2)
                .cuboid(16.5f, 6.5f, -24, 3, 3, 2), ModelTransform.NONE);
        root.addChild("body_wing", part(WING)
                .cuboid(-48, 3, -14, 96, 2, 16), ModelTransform.NONE);

        root.addChild("propeller", empty(), ModelTransform.NONE);
        root.addChild("propeller_left", part(TIRE)
                .cuboid(-1, -10, -0.5f, 2, 20, 1)
                .cuboid(-10, -1, -0.5f, 20, 2, 1), ModelTransform.origin(-18, 8, -24.5f));
        root.addChild("propeller_right", part(TIRE)
                .cuboid(-1, -10, -0.5f, 2, 20, 1)
                .cuboid(-10, -1, -0.5f, 20, 2, 1), ModelTransform.origin(18, 8, -24.5f));
        root.addChild("flame", empty(), ModelTransform.NONE);

        root.addChild("elevator", part(WING)
                .cuboid(-18, -1, 0, 36, 2, 7), ModelTransform.origin(0, 9, 37));
        root.addChild("rudder", part(ACCENT)
                .cuboid(-1, -16, 0, 2, 16, 9), ModelTransform.origin(0, 8, 34));
        root.addChild("aileron_left", part(WING)
                .cuboid(-8, -1, 0, 16, 2, 3), ModelTransform.origin(-40, 4, 2));
        root.addChild("aileron_right", part(WING)
                .cuboid(-8, -1, 0, 16, 2, 3), ModelTransform.origin(40, 4, 2));

        ModelPartData gear = root.addChild("gear", empty(), ModelTransform.NONE);
        gear.addChild("wheels", part(TIRE)
                .cuboid(-9, 20, -6, 3, 4, 4)
                .cuboid(6, 20, -6, 3, 4, 4)
                .cuboid(-9, 20, 4, 3, 4, 4)
                .cuboid(6, 20, 4, 3, 4, 4)
                .cuboid(-1.5f, 20, -29, 3, 4, 4), ModelTransform.NONE);

        return TexturedModelData.of(data, TEX_SIZE, TEX_SIZE);
    }
}
