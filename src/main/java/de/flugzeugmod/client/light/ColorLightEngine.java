package de.flugzeugmod.client.light;

import de.flugzeugmod.block.LedScreenBlock;
import de.flugzeugmod.block.ModBlocks;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.flugzeugmod.FlugzeugMod;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.RaycastContext;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Farblicht-Engine.
 * <p>
 * Minecraft kennt nur weißes Licht. Diese Engine legt zusätzlich farbiges Licht über die Welt:
 * <ol>
 *   <li><b>Lichtquellen finden:</b> Die Umgebung wird im Hintergrund nach leuchtenden Blöcken
 *       abgesucht; jeder bekommt eine Farbe (LED-Streifen in ihrer Farbe, Fackeln warm, Seelenfeuer blau …).</li>
 *   <li><b>Flächen beleuchten:</b> Für jede Lichtquelle werden die Blockseiten in der Nähe gesucht, die
 *       sie "sieht" (Strahltest gegen Wände = Schatten). Auf jede Seite kommt eine hauchdünne,
 *       additiv leuchtende Farbschicht mit weichem Verlauf (Helligkeit pro Ecke).</li>
 *   <li><b>Glühen:</b> Um jede Lichtquelle ein weicher Lichthof zur Kamera hin.</li>
 * </ol>
 * Tagsüber und unter freiem Himmel wird der Effekt automatisch schwächer.
 * Alles wird im Hintergrund vorberechnet und pro Bild nur noch gezeichnet.
 */
public final class ColorLightEngine {
    public static boolean enabled = true;

    private static final int SCAN_RADIUS = 20;       // Suche nach Lichtquellen (Blöcke)
    private static final int SCAN_HEIGHT = 10;
    private static final int MAX_LIGHTS = 96;
    private static final int MAX_FACES = 14000;
    private static final int BUILDS_PER_TICK = 6;     // Lichtquellen, deren Flächen pro Tick berechnet werden
    private static final int REBUILD_AFTER = 100;     // Ticks, nach denen eine Lichtquelle neu berechnet wird
    private static final float SURFACE = 0.004f;      // Abstand der Farbschicht zur Blockseite

    /** Eine Lichtquelle. screenChannel >= 0: Farbe folgt dem laufenden Werbespot dieses Kanals. */
    private record Light(BlockPos pos, float r, float g, float b, int luminance, boolean rainbow, int screenChannel) {
        Light(BlockPos pos, float r, float g, float b, int luminance, boolean rainbow) {
            this(pos, r, g, b, luminance, rainbow, -1);
        }
    }

    /** Eine LED-Tafel (wird gemerkt und leuchtet bis 160 Blöcke weit). */
    private record Screen(BlockPos origin, Direction facing, int channel) {
    }

    private static final Map<BlockPos, Screen> screens = new HashMap<>();
    private static final Map<Integer, int[][]> timelines = new HashMap<>();
    private static int animTicks;
    private static ClientWorld lastWorld;

    /** Eine beleuchtete Blockseite: 4 Ecken (x,y,z) + Helligkeit je Ecke. */
    private record Face(float[] corners, float[] intensity) {
    }

    private static final class Lit {
        Light light;
        List<Face> faces = new ArrayList<>();
        int builtAt = -9999;
        double distance;
    }

    private static final Map<BlockPos, Lit> lights = new HashMap<>();
    private static List<Lit> visible = new ArrayList<>();
    private static int scanLayer;
    private static List<Light> scanResult = new ArrayList<>();
    private static int clock;

    private ColorLightEngine() {
    }

    // ==================================================================
    //  Tick: Lichtquellen suchen und Flächen vorberechnen
    // ==================================================================

    public static void tick(MinecraftClient client) {
        animTicks++; // läuft wie die Textur-Animationen mit
        if (client.world != lastWorld) { // andere Welt/Dimension: alles vergessen
            lastWorld = client.world;
            screens.clear();
            lights.clear();
        }
        if (!enabled || client.world == null || client.player == null) {
            lights.clear();
            visible = new ArrayList<>();
            return;
        }
        clock++;
        ClientWorld world = client.world;
        BlockPos center = client.player.getBlockPos();

        // Umgebung schichtweise absuchen (4 Höhenschichten pro Tick)
        BlockPos.Mutable p = new BlockPos.Mutable();
        for (int step = 0; step < 4; step++) {
            int dy = scanLayer - SCAN_HEIGHT;
            for (int dx = -SCAN_RADIUS; dx <= SCAN_RADIUS; dx++) {
                for (int dz = -SCAN_RADIUS; dz <= SCAN_RADIUS; dz++) {
                    p.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    BlockState state = world.getBlockState(p);
                    int lum = state.getLuminance();
                    if (lum < 6) continue;
                    if (state.isOf(ModBlocks.LED_SCREEN)) {
                        rememberScreen(state, p.toImmutable());
                        continue; // Tafeln werden als Ganzes behandelt (siehe applyScan)
                    }
                    Light light = colorOf(state, p.toImmutable(), lum);
                    if (light != null) scanResult.add(light);
                }
            }
            scanLayer++;
            if (scanLayer > SCAN_HEIGHT * 2) {
                applyScan(client);
                scanLayer = 0;
                scanResult = new ArrayList<>();
            }
        }

        // ein paar Lichtquellen pro Tick (neu) berechnen – die nächsten zuerst
        int built = 0;
        for (Lit lit : visible) {
            if (built >= BUILDS_PER_TICK) break;
            if (clock - lit.builtAt >= REBUILD_AFTER) {
                build(world, lit);
                built++;
            }
        }
    }

    private static void rememberScreen(BlockState state, BlockPos pos) {
        BlockPos origin = LedScreenBlock.origin(state, pos);
        screens.put(origin, new Screen(origin, state.get(Properties.HORIZONTAL_FACING), state.get(LedScreenBlock.CHANNEL)));
    }

    /** Mitte der Bildfläche (Weltkoordinaten), ein Stück vor dem Bildschirm. */
    private static Vec3d screenCenter(Screen s, double forward) {
        Direction right = LedScreenBlock.rightOf(s.facing());
        Vec3d origin = Vec3d.of(s.origin());
        return origin.add(0.5, 0, 0.5)
                .add(right.getOffsetX() * 1.5, 1.0, right.getOffsetZ() * 1.5)
                .add(s.facing().getOffsetX() * (0.5 + forward), 0, s.facing().getOffsetZ() * (0.5 + forward));
    }

    private static void applyScan(MinecraftClient client) {
        Vec3d eye = client.player.getEyePos();
        // gemerkte Tafeln prüfen: abgebaut oder zu weit weg -> vergessen
        screens.values().removeIf(s -> {
            double d = eye.squaredDistanceTo(Vec3d.ofCenter(s.origin()));
            if (d > 160 * 160) return true;
            if (d < 48 * 48) {
                BlockState st = client.world.getBlockState(s.origin());
                return !st.isOf(ModBlocks.LED_SCREEN);
            }
            return false;
        });
        // nahe Tafeln beleuchten den Platz davor in der Farbe der laufenden Werbung
        for (Screen s : screens.values()) {
            if (s.channel() >= LedScreenBlock.OFF) continue;
            Vec3d c = screenCenter(s, 1.0);
            if (eye.squaredDistanceTo(c) > SCAN_RADIUS * SCAN_RADIUS) continue;
            scanResult.add(new Light(BlockPos.ofFloored(c), 1f, 1f, 1f, 15, false, s.channel()));
        }
        Map<BlockPos, Lit> next = new HashMap<>();
        for (Light light : scanResult) {
            Lit lit = lights.get(light.pos());
            if (lit == null) {
                lit = new Lit();
            }
            if (lit.light == null || !lit.light.equals(light)) {
                lit.light = light;
                lit.builtAt = -9999; // geändert -> neu berechnen
            }
            lit.distance = eye.squaredDistanceTo(Vec3d.ofCenter(light.pos()));
            next.put(light.pos(), lit);
        }
        lights.clear();
        lights.putAll(next);
        List<Lit> sorted = new ArrayList<>(lights.values());
        sorted.sort((a, b) -> Double.compare(a.distance, b.distance));
        if (sorted.size() > MAX_LIGHTS) sorted = sorted.subList(0, MAX_LIGHTS);
        visible = new ArrayList<>(sorted);
    }

    /** Sucht alle Blockseiten, die diese Lichtquelle erreicht, und berechnet die Helligkeit. */
    private static void build(ClientWorld world, Lit lit) {
        Light light = lit.light;
        lit.builtAt = clock;
        lit.faces = new ArrayList<>();
        int radius = Math.min(6, 2 + light.luminance() / 3);
        Vec3d src = Vec3d.ofCenter(light.pos());
        float strength = 0.55f * light.luminance() / 15f;
        BlockPos.Mutable bp = new BlockPos.Mutable();
        BlockPos.Mutable np = new BlockPos.Mutable();

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    bp.set(light.pos().getX() + dx, light.pos().getY() + dy, light.pos().getZ() + dz);
                    BlockState block = world.getBlockState(bp);
                    if (!block.isOpaqueFullCube()) continue;
                    for (Direction dir : Direction.values()) {
                        np.set(bp, dir);
                        if (world.getBlockState(np).isOpaqueFullCube()) continue;
                        // Seite muss zur Lichtquelle zeigen
                        Vec3d faceCenter = Vec3d.ofCenter(bp).add(dir.getOffsetX() * 0.5, dir.getOffsetY() * 0.5, dir.getOffsetZ() * 0.5);
                        Vec3d toLight = src.subtract(faceCenter);
                        double facing = toLight.x * dir.getOffsetX() + toLight.y * dir.getOffsetY() + toLight.z * dir.getOffsetZ();
                        if (facing <= 0.05) continue;
                        if (toLight.length() > radius + 0.5) continue;
                        // Schatten: sieht die Lichtquelle diese Seite?
                        Vec3d target = faceCenter.add(dir.getOffsetX() * 0.05, dir.getOffsetY() * 0.05, dir.getOffsetZ() * 0.05);
                        if (!target.equals(src)) {
                            BlockHitResult hit = world.raycast(new RaycastContext(src, target,
                                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, net.minecraft.block.ShapeContext.absent()));
                            if (hit.getType() == HitResult.Type.BLOCK && !hit.getBlockPos().equals(bp)
                                    && !hit.getBlockPos().equals(light.pos())) continue;
                        }
                        // Je dunkler die Umgebung, desto stärker das Farblicht
                        int sky = Math.max(0, world.getLightLevel(LightType.SKY, np) - world.getAmbientDarkness());
                        float night = 1f - 0.85f * sky / 15f;
                        float[] corners = corners(bp, dir);
                        float[] intensity = new float[4];
                        boolean any = false;
                        for (int c = 0; c < 4; c++) {
                            double d = Math.sqrt(sq(corners[c * 3] - src.x) + sq(corners[c * 3 + 1] - src.y) + sq(corners[c * 3 + 2] - src.z));
                            float falloff = (float) Math.max(0, 1 - d / (radius + 0.5));
                            intensity[c] = falloff * falloff * strength * night;
                            if (intensity[c] > 0.01f) any = true;
                        }
                        if (any) lit.faces.add(new Face(corners, intensity));
                    }
                }
            }
        }
    }

    private static double sq(double v) {
        return v * v;
    }

    /** Die 4 Ecken einer Blockseite (minimal vor die Seite gesetzt), gegen den Uhrzeigersinn. */
    private static float[] corners(BlockPos pos, Direction dir) {
        float x = pos.getX(), y = pos.getY(), z = pos.getZ();
        float o = SURFACE;
        return switch (dir) {
            case UP -> new float[]{x, y + 1 + o, z, x, y + 1 + o, z + 1, x + 1, y + 1 + o, z + 1, x + 1, y + 1 + o, z};
            case DOWN -> new float[]{x, y - o, z, x + 1, y - o, z, x + 1, y - o, z + 1, x, y - o, z + 1};
            case NORTH -> new float[]{x, y, z - o, x, y + 1, z - o, x + 1, y + 1, z - o, x + 1, y, z - o};
            case SOUTH -> new float[]{x, y, z + 1 + o, x + 1, y, z + 1 + o, x + 1, y + 1, z + 1 + o, x, y + 1, z + 1 + o};
            case WEST -> new float[]{x - o, y, z, x - o, y, z + 1, x - o, y + 1, z + 1, x - o, y + 1, z};
            case EAST -> new float[]{x + 1 + o, y, z, x + 1 + o, y + 1, z, x + 1 + o, y + 1, z + 1, x + 1 + o, y, z + 1};
        };
    }

    // ==================================================================
    //  Farben der Lichtquellen
    // ==================================================================

    private static final Map<String, float[]> STRIP_COLORS = Map.ofEntries(
            Map.entry("white", rgb(245, 245, 255)), Map.entry("light_gray", rgb(200, 205, 215)),
            Map.entry("gray", rgb(140, 145, 155)), Map.entry("black", rgb(110, 50, 220)),
            Map.entry("brown", rgb(255, 150, 60)), Map.entry("red", rgb(255, 30, 40)),
            Map.entry("orange", rgb(255, 120, 0)), Map.entry("yellow", rgb(255, 230, 0)),
            Map.entry("lime", rgb(120, 255, 30)), Map.entry("green", rgb(0, 220, 70)),
            Map.entry("cyan", rgb(0, 230, 230)), Map.entry("light_blue", rgb(80, 190, 255)),
            Map.entry("blue", rgb(40, 80, 255)), Map.entry("purple", rgb(150, 40, 255)),
            Map.entry("magenta", rgb(255, 40, 220)), Map.entry("pink", rgb(255, 120, 190)));

    private static float[] rgb(int r, int g, int b) {
        return new float[]{r / 255f, g / 255f, b / 255f};
    }

    private static Light colorOf(BlockState state, BlockPos pos, int lum) {
        String id = Registries.BLOCK.getId(state.getBlock()).getPath();
        float[] c;
        boolean rainbow = false;
        if (id.startsWith("led_strip_")) {
            String color = id.substring("led_strip_".length());
            if (color.equals("rgb")) {
                rainbow = true;
                c = rgb(255, 255, 255);
            } else {
                c = STRIP_COLORS.getOrDefault(color, rgb(255, 255, 255));
            }
            lum = 15; // LED-Streifen leuchten farbig kräftig
        } else if (state.isOf(ModBlocks.LED_SCREEN)) {
            int channel = state.get(LedScreenBlock.CHANNEL);
            c = channel == 0 ? rgb(170, 190, 255) : channel == 1 ? rgb(255, 200, 150) : rgb(255, 255, 255);
            rainbow = channel == 2;
        } else if (id.contains("soul")) c = rgb(80, 200, 255);
        else if (id.contains("redstone")) c = rgb(255, 40, 25);
        else if (id.contains("sea_lantern")) c = rgb(150, 240, 255);
        else if (id.contains("glowstone")) c = rgb(255, 205, 110);
        else if (id.contains("shroomlight")) c = rgb(255, 140, 60);
        else if (id.contains("end_rod") || id.contains("beacon")) c = rgb(235, 225, 255);
        else if (id.contains("lava") || id.contains("magma") || id.contains("fire")) c = rgb(255, 100, 25);
        else if (id.contains("amethyst")) c = rgb(190, 100, 255);
        else if (id.contains("crying_obsidian")) c = rgb(150, 50, 255);
        else if (id.contains("ochre_froglight")) c = rgb(255, 215, 100);
        else if (id.contains("verdant_froglight")) c = rgb(130, 255, 130);
        else if (id.contains("pearlescent_froglight")) c = rgb(255, 150, 230);
        else if (id.contains("glow_lichen") || id.contains("glow_berries") || id.contains("cave_vines")) c = rgb(140, 255, 200);
        else if (id.contains("torch") || id.contains("lantern") || id.contains("campfire") || id.contains("candle")
                || id.contains("jack_o_lantern") || id.contains("lamp")) c = rgb(255, 165, 75);
        else c = rgb(255, 215, 160);
        if (state.contains(Properties.LIT) && !state.get(Properties.LIT)) return null;
        return new Light(pos, c[0], c[1], c[2], lum, rainbow);
    }

    // ==================================================================
    //  Zeichnen (additiv, d. h. die Farbe wird zum Bild dazugerechnet = Licht)
    // ==================================================================

    public static void render(WorldRenderContext context) {
        if (!enabled || (visible.isEmpty() && screens.isEmpty())) return;
        MinecraftClient client = MinecraftClient.getInstance();
        Camera camera = client.gameRenderer.getCamera();
        Vec3d cam = camera.getCameraPos();
        MatrixStack matrices = context.matrices();
        MatrixStack.Entry entry = matrices.peek();
        VertexConsumer buffer = context.consumers().getBuffer(RenderLayers.lightning());

        float time = (clock + client.getRenderTickCounter().getTickProgress(false)) * 0.02f;
        int faces = 0;
        for (Lit lit : visible) {
            Light l = lit.light;
            float r = l.r(), g = l.g(), b = l.b();
            if (l.screenChannel() >= 0) {
                float[] sc = screenColor(client, l.screenChannel());
                r = sc[0];
                g = sc[1];
                b = sc[2];
            } else if (l.rainbow()) {
                int c = MathHelper.hsvToRgb(time % 1f, 1f, 1f);
                r = ((c >> 16) & 0xFF) / 255f;
                g = ((c >> 8) & 0xFF) / 255f;
                b = (c & 0xFF) / 255f;
            }
            for (Face f : lit.faces) {
                if (++faces > MAX_FACES) break;
                float[] p = f.corners();
                for (int i = 0; i < 4; i++) {
                    float a = MathHelper.clamp(f.intensity()[i], 0f, 1f);
                    buffer.vertex(entry, (float) (p[i * 3] - cam.x), (float) (p[i * 3 + 1] - cam.y), (float) (p[i * 3 + 2] - cam.z))
                            .color(r, g, b, a);
                }
            }
            if (l.screenChannel() < 0) glow(buffer, entry, camera, cam, l, r, g, b);
        }

        // Großer farbiger Lichtschein vor jeder LED-Tafel – bis 160 Blöcke weit sichtbar,
        // die Farbe wechselt mit dem laufenden Werbespot
        for (Screen s : screens.values()) {
            if (s.channel() >= LedScreenBlock.OFF) continue;
            float[] sc = screenColor(client, s.channel());
            Vec3d c = screenCenter(s, 0.15);
            double dist = Math.sqrt(cam.squaredDistanceTo(c));
            float alpha = (float) MathHelper.clamp(0.18 + dist / 400.0, 0.18, 0.42); // aus der Ferne kräftiger
            glowAt(buffer, entry, camera, cam, c, 3.2f + (float) dist * 0.01f, sc[0], sc[1], sc[2], alpha);
        }
    }

    /** Aktuelle Farbe des laufenden Werbespots (aus assets/flugzeugmod/led/channel_N.json). */
    private static float[] screenColor(MinecraftClient client, int channel) {
        int[][] timeline = timelines.computeIfAbsent(channel, ch -> loadTimeline(client, ch));
        if (timeline.length == 0) return new float[]{1f, 1f, 1f};
        int total = 0;
        for (int[] e : timeline) total += e[0];
        int t = animTicks % Math.max(1, total);
        for (int[] e : timeline) {
            if (t < e[0]) return new float[]{e[1] / 255f, e[2] / 255f, e[3] / 255f};
            t -= e[0];
        }
        int[] last = timeline[timeline.length - 1];
        return new float[]{last[1] / 255f, last[2] / 255f, last[3] / 255f};
    }

    private static int[][] loadTimeline(MinecraftClient client, int channel) {
        Identifier id = FlugzeugMod.id("led/channel_" + channel + ".json");
        try {
            Optional<Resource> res = client.getResourceManager().getResource(id);
            if (res.isEmpty()) return new int[0][];
            try (InputStreamReader reader = new InputStreamReader(res.get().getInputStream(), StandardCharsets.UTF_8)) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                JsonArray arr = json.getAsJsonArray("timeline");
                int[][] out = new int[arr.size()][];
                for (int i = 0; i < arr.size(); i++) {
                    JsonArray e = arr.get(i).getAsJsonArray();
                    out[i] = new int[]{e.get(0).getAsInt(), e.get(1).getAsInt(), e.get(2).getAsInt(), e.get(3).getAsInt()};
                }
                return out;
            }
        } catch (Exception e) {
            FlugzeugMod.LOGGER.warn("Farbverlauf {} nicht lesbar", id, e);
            return new int[0][];
        }
    }

    /** Lichthof an beliebiger Stelle. */
    private static void glowAt(VertexConsumer buffer, MatrixStack.Entry entry, Camera camera, Vec3d cam, Vec3d at,
                               float radius, float r, float g, float b, float centerAlpha) {
        Quaternionf rot = camera.getRotation();
        Vector3f right = rot.transform(new Vector3f(1, 0, 0));
        Vector3f up = rot.transform(new Vector3f(0, 1, 0));
        float cx = (float) (at.x - cam.x), cy = (float) (at.y - cam.y), cz = (float) (at.z - cam.z);
        int segments = 14;
        for (int i = 0; i < segments; i++) {
            double a0 = Math.PI * 2 * i / segments, a1 = Math.PI * 2 * (i + 1) / segments;
            float x0 = (float) Math.cos(a0) * radius, y0 = (float) Math.sin(a0) * radius;
            float x1 = (float) Math.cos(a1) * radius, y1 = (float) Math.sin(a1) * radius;
            buffer.vertex(entry, cx, cy, cz).color(r, g, b, centerAlpha);
            buffer.vertex(entry, cx, cy, cz).color(r, g, b, centerAlpha);
            buffer.vertex(entry, cx + right.x * x0 + up.x * y0, cy + right.y * x0 + up.y * y0, cz + right.z * x0 + up.z * y0).color(r, g, b, 0f);
            buffer.vertex(entry, cx + right.x * x1 + up.x * y1, cy + right.y * x1 + up.y * y1, cz + right.z * x1 + up.z * y1).color(r, g, b, 0f);
        }
    }

    /** Weicher Lichthof (Bloom) um die Lichtquelle, immer zur Kamera gedreht. */
    private static void glow(VertexConsumer buffer, MatrixStack.Entry entry, Camera camera, Vec3d cam, Light l,
                             float r, float g, float b) {
        Quaternionf rot = camera.getRotation();
        Vector3f right = rot.transform(new Vector3f(1, 0, 0));
        Vector3f up = rot.transform(new Vector3f(0, 1, 0));
        float cx = (float) (l.pos().getX() + 0.5 - cam.x);
        float cy = (float) (l.pos().getY() + 0.5 - cam.y);
        float cz = (float) (l.pos().getZ() + 0.5 - cam.z);
        float radius = 0.35f + 0.05f * l.luminance();
        float centerAlpha = 0.28f;
        int segments = 10;
        for (int i = 0; i < segments; i++) {
            double a0 = Math.PI * 2 * i / segments;
            double a1 = Math.PI * 2 * (i + 1) / segments;
            float x0 = (float) Math.cos(a0) * radius, y0 = (float) Math.sin(a0) * radius;
            float x1 = (float) Math.cos(a1) * radius, y1 = (float) Math.sin(a1) * radius;
            // Viereck mit zwei gleichen Punkten in der Mitte = Dreieck (Mitte hell, Rand durchsichtig)
            buffer.vertex(entry, cx, cy, cz).color(r, g, b, centerAlpha);
            buffer.vertex(entry, cx, cy, cz).color(r, g, b, centerAlpha);
            buffer.vertex(entry, cx + right.x * x0 + up.x * y0, cy + right.y * x0 + up.y * y0, cz + right.z * x0 + up.z * y0)
                    .color(r, g, b, 0f);
            buffer.vertex(entry, cx + right.x * x1 + up.x * y1, cy + right.y * x1 + up.y * y1, cz + right.z * x1 + up.z * y1)
                    .color(r, g, b, 0f);
        }
    }
}
