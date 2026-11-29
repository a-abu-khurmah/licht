package de.flugzeugmod.client.hud;

import de.flugzeugmod.FlugzeugMod;
import de.flugzeugmod.entity.CarEntity;
import de.flugzeugmod.entity.PlaneEntity;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Heightmap;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Kompaktes Stadt-HUD.
 * <p>
 * Die Minikarte ist EINE Textur (1 Pixel = 1 Block), die im Hintergrund nach und nach
 * aktualisiert und beim Zeichnen nur noch gedreht wird – das kostet kaum Leistung.
 * Taste U schaltet zwischen Stadt-HUD und normaler Anzeige um. Farben: 0xAARRGGBB.
 */
public final class CityHud {
    public static boolean enabled = true;

    // ---- Größen (GUI-Pixel) ----
    public static final int MAP_SIZE = 80;       // Karte auf dem Bildschirm
    private static final float ZOOM = 1.0f;      // GUI-Pixel pro Block (1 = 80 Blöcke sichtbar)
    private static final int MARGIN = 6;

    // ---- Kartentextur ----
    private static final int R = 72;                 // eingelesener Radius in Blöcken
    private static final int TEX = R * 2;            // Texturgröße
    private static final int ROWS_PER_TICK = 12;     // so viele Zeilen werden pro Tick neu eingelesen
    private static final int RECENTER = 12;          // ab dieser Entfernung wird die Textur verschoben
    private static final int UNKNOWN = 0xFF15171C;
    private static final Identifier TEX_ID = FlugzeugMod.id("minimap");

    private static NativeImageBackedTexture texture;
    private static final int[] colors = new int[TEX * TEX];
    private static final int[] heights = new int[TEX * TEX];
    private static int originX;   // Weltkoordinate von Texturpixel (0, 0)
    private static int originZ;
    private static boolean hasOrigin;
    private static int scanRow;
    private static boolean dirty;

    // ---- Punkte auf der Karte (einmal pro Tick gesammelt) ----
    private record Marker(double x, double z, int color, int size) {
    }

    private static final List<Marker> markers = new ArrayList<>();

    private CityHud() {
    }

    public static boolean visible() {
        MinecraftClient client = MinecraftClient.getInstance();
        return enabled && client.player != null && !client.options.hudHidden;
    }

    // ==================================================================
    //  Tick: Karte schrittweise einlesen
    // ==================================================================

    public static void tick(MinecraftClient client) {
        if (!enabled || client.world == null || client.player == null) return;
        if (texture == null) {
            texture = new NativeImageBackedTexture(() -> "flugzeugmod_minimap", TEX, TEX, false);
            client.getTextureManager().registerTexture(TEX_ID, texture);
            java.util.Arrays.fill(colors, UNKNOWN);
        }
        ClientWorld world = client.world;
        BlockPos p = client.player.getBlockPos();

        if (!hasOrigin) {
            originX = p.getX() - R;
            originZ = p.getZ() - R;
            hasOrigin = true;
            for (int row = 0; row < TEX; row++) scanRow(world, p, row, 0, TEX);
        } else {
            int dx = p.getX() - R - originX;
            int dz = p.getZ() - R - originZ;
            if (Math.abs(dx) > RECENTER || Math.abs(dz) > RECENTER) {
                shift(dx, dz);
                // neu sichtbare Ränder sofort einlesen
                if (dx > 0) for (int r = 0; r < TEX; r++) scanRow(world, p, r, TEX - dx, TEX);
                if (dx < 0) for (int r = 0; r < TEX; r++) scanRow(world, p, r, 0, -dx);
                if (dz > 0) for (int r = TEX - dz; r < TEX; r++) scanRow(world, p, r, 0, TEX);
                if (dz < 0) for (int r = 0; r < -dz; r++) scanRow(world, p, r, 0, TEX);
            }
        }
        // laufend ein paar Zeilen auffrischen (Bauen, Abbauen, Wasser …)
        for (int i = 0; i < ROWS_PER_TICK; i++) {
            scanRow(world, p, scanRow, 0, TEX);
            scanRow = (scanRow + 1) % TEX;
        }
        if (dirty) {
            NativeImage image = texture.getImage();
            if (image != null) {
                for (int z = 0; z < TEX; z++) {
                    for (int x = 0; x < TEX; x++) {
                        image.setColorArgb(x, z, colors[z * TEX + x]);
                    }
                }
                texture.upload();
            }
            dirty = false;
        }
        collectMarkers(client);
    }

    private static void shift(int dx, int dz) {
        int[] oldC = colors.clone();
        int[] oldH = heights.clone();
        java.util.Arrays.fill(colors, UNKNOWN);
        for (int z = 0; z < TEX; z++) {
            int sz = z + dz;
            if (sz < 0 || sz >= TEX) continue;
            for (int x = 0; x < TEX; x++) {
                int sx = x + dx;
                if (sx < 0 || sx >= TEX) continue;
                colors[z * TEX + x] = oldC[sz * TEX + sx];
                heights[z * TEX + x] = oldH[sz * TEX + sx];
            }
        }
        originX += dx;
        originZ += dz;
        dirty = true;
    }

    private static void scanRow(ClientWorld world, BlockPos player, int row, int fromX, int toX) {
        boolean ceiling = world.getDimension().hasCeiling();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int z = originZ + row;
        for (int col = Math.max(0, fromX); col < Math.min(TEX, toX); col++) {
            int x = originX + col;
            int y = ceiling ? player.getY() + 1 : world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z) - 1;
            int minY = ceiling ? player.getY() - 24 : world.getBottomY();
            MapColor mapColor = MapColor.CLEAR;
            while (y > minY) {
                pos.set(x, y, z);
                BlockState state = world.getBlockState(pos);
                mapColor = state.getMapColor(world, pos);
                if (mapColor != MapColor.CLEAR) break;
                y--;
            }
            int idx = row * TEX + col;
            heights[idx] = y;
            int color = mapColor == MapColor.CLEAR ? UNKNOWN : 0xFF000000 | mapColor.color;
            if (row > 0 && color != UNKNOWN) {
                int diff = y - heights[idx - TEX];
                color = scale(color, diff > 0 ? 1.12f : diff < 0 ? 0.84f : 1f);
            }
            colors[idx] = color;
        }
        dirty = true;
    }

    private static int scale(int argb, float f) {
        int r = Math.min(255, (int) (((argb >> 16) & 0xFF) * f));
        int g = Math.min(255, (int) (((argb >> 8) & 0xFF) * f));
        int b = Math.min(255, (int) ((argb & 0xFF) * f));
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    private static void collectMarkers(MinecraftClient client) {
        markers.clear();
        ClientPlayerEntity player = client.player;
        double range = MAP_SIZE / ZOOM * 0.75;
        for (Entity e : client.world.getEntities()) {
            if (e == player || markers.size() >= 64) continue;
            if (Math.abs(e.getX() - player.getX()) > range || Math.abs(e.getZ() - player.getZ()) > range) continue;
            if (e instanceof PlayerEntity) markers.add(new Marker(e.getX(), e.getZ(), 0xFFFFFFFF, 2));
            else if (e instanceof PlaneEntity || e instanceof CarEntity) markers.add(new Marker(e.getX(), e.getZ(), 0xFF33CCFF, 2));
            else if (e instanceof Monster) markers.add(new Marker(e.getX(), e.getZ(), 0xFFFF3333, 1));
            else if (e instanceof AnimalEntity) markers.add(new Marker(e.getX(), e.getZ(), 0xFF99EE77, 1));
        }
    }

    // ==================================================================
    //  Zeichnen
    // ==================================================================

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (!enabled || player == null || client.world == null || client.options.hudHidden) return;

        int mapX = MARGIN;
        int mapY = ctx.getScaledWindowHeight() - MARGIN - MAP_SIZE;
        float tickDelta = tickCounter.getTickProgress(false);
        drawMap(ctx, client, player, mapX, mapY, tickDelta);
        drawVehicleCard(ctx, client, player, mapX, mapY - 4);
        if (client.interactionManager != null && client.interactionManager.hasStatusBars()) {
            drawBars(ctx, player, MARGIN, MARGIN);
        }
        drawWeapon(ctx, client, player);
    }

    private static void smallText(DrawContext ctx, TextRenderer tr, String s, float x, float y, int color) {
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, y);
        ctx.getMatrices().scale(0.75f, 0.75f);
        ctx.drawText(tr, s, 0, 0, color, true);
        ctx.getMatrices().popMatrix();
    }

    private static void drawMap(DrawContext ctx, MinecraftClient client, ClientPlayerEntity player, int x0, int y0, float tickDelta) {
        double px = MathHelper.lerp(tickDelta, player.lastX, player.getX());
        double pz = MathHelper.lerp(tickDelta, player.lastZ, player.getZ());
        float yaw = player.getYaw(tickDelta) * MathHelper.RADIANS_PER_DEGREE;
        int cx = x0 + MAP_SIZE / 2;
        int cy = y0 + MAP_SIZE / 2;

        ctx.fill(x0 - 1, y0 - 1, x0 + MAP_SIZE + 1, y0 + MAP_SIZE + 1, 0xCC000000);

        // Kartentextur: gedreht, sodass die Blickrichtung oben ist
        if (texture != null && hasOrigin) {
            ctx.enableScissor(x0, y0, x0 + MAP_SIZE, y0 + MAP_SIZE);
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(cx, cy);
            ctx.getMatrices().rotate((float) Math.PI - yaw);
            ctx.getMatrices().scale(ZOOM, ZOOM);
            ctx.getMatrices().translate((float) (originX - px), (float) (originZ - pz));
            ctx.drawTexture(RenderPipelines.GUI_TEXTURED, TEX_ID, 0, 0, 0f, 0f, TEX, TEX, TEX, TEX);
            ctx.getMatrices().popMatrix();
            ctx.disableScissor();
        } else {
            ctx.fill(x0, y0, x0 + MAP_SIZE, y0 + MAP_SIZE, UNKNOWN);
        }

        // Punkte (Spieler, Fahrzeuge, Monster, Tiere)
        double fX = -MathHelper.sin(yaw), fZ = MathHelper.cos(yaw);
        double rX = -MathHelper.cos(yaw), rZ = -MathHelper.sin(yaw);
        int half = MAP_SIZE / 2 - 2;
        for (Marker m : markers) {
            double dx = m.x() - px, dz = m.z() - pz;
            int sx = cx + (int) Math.round((dx * rX + dz * rZ) * ZOOM);
            int sy = cy - (int) Math.round((dx * fX + dz * fZ) * ZOOM);
            if (Math.abs(sx - cx) > half || Math.abs(sy - cy) > half) continue;
            ctx.fill(sx - m.size(), sy - m.size(), sx + m.size(), sy + m.size(), m.color());
        }

        // Spieler-Pfeil
        for (int row = 0; row < 5; row++) {
            int w = row / 2;
            ctx.fill(cx - w, cy - 2 + row, cx + w + 1, cy - 1 + row, 0xFFFFFFFF);
        }

        // Norden
        double nR = -rZ, nF = -fZ;
        double len = Math.max(Math.abs(nR), Math.abs(nF));
        int edge = MAP_SIZE / 2 - 5;
        int nx = cx + (int) Math.round(nR / len * edge);
        int ny = cy - (int) Math.round(nF / len * edge);
        TextRenderer tr = client.textRenderer;
        ctx.fill(nx - 4, ny - 4, nx + 4, ny + 4, 0xDD000000);
        smallText(ctx, tr, "N", nx - 1.7f, ny - 2.6f, 0xFFFFFFFF);

        // Uhrzeit
        long time = (client.world.getTimeOfDay() + 6000) % 24000;
        String clock = String.format("%02d:%02d", time / 1000, (time % 1000) * 60 / 1000);
        smallText(ctx, tr, clock, x0 + MAP_SIZE - tr.getWidth(clock) * 0.75f - 3, y0 + 3, 0xFFFFFFFF);
    }

    private static void bar(DrawContext ctx, int x, int y, int w, int h, float value, int color, int back) {
        ctx.fill(x, y, x + w, y + h, back);
        ctx.fill(x, y, x + Math.round(w * MathHelper.clamp(value, 0f, 1f)), y + h, color);
    }

    /** Pixel-Symbole (5x5), '#' = Farbe. */
    private static final String[] ICON_HEALTH = {".###.", "#####", "#####", ".###.", "..#.."};
    private static final String[] ICON_ARMOR = {"#####", "#####", "#####", ".###.", "..#.."};
    private static final String[] ICON_FOOD = {"..###", ".####", "####.", "##...", "#...."};
    private static final String[] ICON_AIR = {".###.", "#...#", "#...#", "#...#", ".###."};

    private static void icon(DrawContext ctx, int x, int y, String[] rows, int color) {
        for (int r = 0; r < rows.length; r++) {
            String row = rows[r];
            int start = -1;
            for (int c = 0; c <= row.length(); c++) {
                boolean on = c < row.length() && row.charAt(c) == '#';
                if (on && start < 0) start = c;
                if (!on && start >= 0) {
                    ctx.fill(x + start, y + r, x + c, y + r + 1, color);
                    start = -1;
                }
            }
        }
    }

    private static void drawBars(DrawContext ctx, ClientPlayerEntity player, int x, int y) {
        int w = 56;
        int bx = x + 8;
        float health = player.getHealth() / player.getMaxHealth();
        boolean blink = health < 0.3f && (player.age / 5) % 2 == 0;
        int red = blink ? 0xFFFFFFFF : 0xFFE5484D;
        icon(ctx, x, y, ICON_HEALTH, red);
        bar(ctx, bx, y + 1, w, 3, health, red, 0x99000000);
        float absorption = player.getAbsorptionAmount() / player.getMaxHealth();
        if (absorption > 0) ctx.fill(bx, y + 1, bx + Math.round(w * Math.min(1f, absorption)), y + 2, 0xFFFFCC33);

        icon(ctx, x, y + 7, ICON_ARMOR, 0xFF4A9BE8);
        bar(ctx, bx, y + 8, w, 3, player.getArmor() / 20f, 0xFF4A9BE8, 0x99000000);

        if (player.isSubmergedInWater() || player.getAir() < player.getMaxAir()) {
            icon(ctx, x, y + 14, ICON_AIR, 0xFFB8E6FF);
            bar(ctx, bx, y + 15, w, 3, (float) player.getAir() / player.getMaxAir(), 0xFFB8E6FF, 0x99000000);
        } else {
            icon(ctx, x, y + 14, ICON_FOOD, 0xFFF0A030);
            bar(ctx, bx, y + 15, w, 3, player.getHungerManager().getFoodLevel() / 20f, 0xFFF0A030, 0x99000000);
        }
    }

    private static void drawVehicleCard(DrawContext ctx, MinecraftClient client, ClientPlayerEntity player, int x, int bottom) {
        Entity vehicle = player.getVehicle();
        Text name;
        float kmh;
        float fuel;
        float condition;
        if (vehicle instanceof PlaneEntity plane) {
            name = Text.translatable(plane.getPlaneType().translationKey());
            kmh = plane.getSpeed() * 72f;
            fuel = (float) plane.getFuel() / plane.getPlaneType().maxFuel;
            condition = plane.getHealth() / plane.getPlaneType().maxHealth;
        } else if (vehicle instanceof CarEntity car) {
            name = Text.translatable(car.getCarType().translationKey());
            kmh = Math.abs(car.getSpeed()) * 72f;
            fuel = (float) car.getFuel() / car.getCarType().maxFuel;
            condition = car.getHealth() / car.getCarType().maxHealth;
        } else {
            return;
        }
        TextRenderer tr = client.textRenderer;
        int h = 20;
        int y = bottom - h;
        ctx.fill(x - 1, y, x + MAP_SIZE + 1, y + h, 0xAA000000);
        String title = tr.trimToWidth(name.getString().toUpperCase(Locale.ROOT), (int) ((MAP_SIZE - 30) / 0.75f));
        smallText(ctx, tr, title, x + 2, y + 3, 0xFFFFFFFF);
        String speed = Math.round(kmh) + " km/h";
        smallText(ctx, tr, speed, x + MAP_SIZE - tr.getWidth(speed) * 0.75f - 2, y + 3, 0xFFFFDD66);
        int half = MAP_SIZE / 2 - 3;
        bar(ctx, x + 2, y + 13, half, 3, fuel, fuel < 0.15f ? 0xFFE04040 : 0xFFF0B030, 0xFF2A2210);
        bar(ctx, x + MAP_SIZE - 2 - half, y + 13, half, 3, condition, condition < 0.25f ? 0xFFE04040 : 0xFF50D050, 0xFF142A14);
    }

    private static void drawWeapon(DrawContext ctx, MinecraftClient client, ClientPlayerEntity player) {
        TextRenderer tr = client.textRenderer;
        int right = ctx.getScaledWindowWidth() - MARGIN;
        int y = player.getStatusEffects().isEmpty() ? MARGIN : MARGIN + 52;

        // Smaragde ("Geld")
        int emeralds = countItem(player.getInventory(), Items.EMERALD) + 9 * countItem(player.getInventory(), Items.EMERALD_BLOCK);
        String money = String.format(Locale.GERMANY, "%,d", emeralds);
        ctx.drawText(tr, money, right - 12 - tr.getWidth(money), y + 1, 0xFFFFFFFF, true);
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(right - 10, y);
        ctx.getMatrices().scale(0.625f, 0.625f);
        ctx.drawItem(new ItemStack(Items.EMERALD), 0, 0);
        ctx.getMatrices().popMatrix();
        y += 13;

        // Waffe / Item
        ItemStack main = player.getMainHandStack();
        ItemStack off = player.getOffHandStack();
        String name;
        String info = null;
        if (main.isEmpty()) {
            name = Text.translatable("hud.flugzeugmod.fists").getString();
        } else {
            name = main.getName().getString();
            if (main.getItem() instanceof BowItem || main.getItem() instanceof CrossbowItem) {
                String ammo = player.isInCreativeMode() ? "∞" : String.valueOf(countArrows(player.getInventory()));
                info = Text.translatable("hud.flugzeugmod.ammo", ammo).getString();
            } else if (main.isDamageable()) {
                int left = main.getMaxDamage() - main.getDamage();
                info = Text.translatable("hud.flugzeugmod.durability", Math.round(100f * left / main.getMaxDamage())).getString();
            } else if (main.getCount() > 1) {
                info = "× " + main.getCount();
            }
        }
        name = tr.trimToWidth(name, 120);
        float nameW = tr.getWidth(name) * 0.75f;
        float infoW = info == null ? 0 : tr.getWidth(info) * 0.75f;
        int boxW = (int) Math.max(nameW, infoW) + 26;
        ctx.fill(right - boxW, y, right, y + 20, 0x88000000);
        if (!main.isEmpty()) ctx.drawItem(main, right - 18, y + 2);
        smallText(ctx, tr, name, right - 21 - nameW, y + 3, 0xFFFFFFFF);
        if (info != null) smallText(ctx, tr, info, right - 21 - infoW, y + 11, 0xFFFFDD66);
        if (!off.isEmpty()) {
            ctx.drawItem(off, right - boxW - 17, y + 2);
        }
    }

    private static int countItem(PlayerInventory inventory, Item item) {
        int count = 0;
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack s = inventory.getStack(i);
            if (s.isOf(item)) count += s.getCount();
        }
        return count;
    }

    private static int countArrows(PlayerInventory inventory) {
        return countItem(inventory, Items.ARROW) + countItem(inventory, Items.SPECTRAL_ARROW)
                + countItem(inventory, Items.TIPPED_ARROW) + countItem(inventory, Items.FIREWORK_ROCKET);
    }
}
