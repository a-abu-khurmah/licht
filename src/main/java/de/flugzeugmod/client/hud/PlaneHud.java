package de.flugzeugmod.client.hud;

import de.flugzeugmod.entity.PlaneEntity;
import de.flugzeugmod.entity.PlaneType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;

/** Cockpit-Anzeige unten links + Warnungen oben in der Mitte (Farben im Format 0xAARRGGBB). */
public final class PlaneHud {
    private static final int PANEL_WIDTH = 160;

    private PlaneHud() {
    }

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden) return;
        if (!(client.player.getVehicle() instanceof PlaneEntity plane)) return;

        TextRenderer tr = client.textRenderer;
        PlaneType type = plane.getPlaneType();
        float fuel = (float) plane.getFuel() / type.maxFuel;
        float health = plane.getHealth() / type.maxHealth;

        if (!CityHud.visible()) { // sonst zeigt das Stadt-HUD die Fahrzeug-Karte
            int x = 8;
            int y = ctx.getScaledWindowHeight() - 120;
            ctx.fill(x - 4, y - 4, x + PANEL_WIDTH, y + 94, 0x90000000);

            ctx.drawText(tr, Text.translatable(type.translationKey()).formatted(Formatting.BOLD, Formatting.AQUA), x, y, 0xFFFFFFFF, true);
            y += 13;

            int kmh = Math.round(plane.getSpeed() * 72f);
            ctx.drawText(tr, Text.translatable("hud.flugzeugmod.speed", kmh), x, y, 0xFFFFFFFF, true);
            y += 10;
            ctx.drawText(tr, Text.translatable("hud.flugzeugmod.altitude", (int) Math.floor(plane.getY())), x, y, 0xFFFFFFFF, true);
            y += 10;
            int pitch = Math.round(-plane.getPitch());
            ctx.drawText(tr, Text.translatable("hud.flugzeugmod.pitch", (pitch > 0 ? "+" : "") + pitch), x, y, 0xFFFFFFFF, true);
            y += 14;

            float throttle = plane.getDisplayThrottle();

            bar(ctx, tr, x, y, Text.translatable("hud.flugzeugmod.throttle"), throttle, 0xFF3FA9F5);
            y += 14;
            bar(ctx, tr, x, y, Text.translatable("hud.flugzeugmod.fuel"), fuel, fuel < 0.15f ? 0xFFE04040 : 0xFFF0B030);
            y += 14;
            bar(ctx, tr, x, y, Text.translatable("hud.flugzeugmod.health"), health, health < 0.25f ? 0xFFE04040 : 0xFF50D050);

        }
        // ---- Warnungen ----
        int cx = ctx.getScaledWindowWidth() / 2;
        int wy = 32;
        boolean blink = (plane.age / 6) % 2 == 0;
        if (plane.isStalling() && plane.getControllingPassenger() == client.player && blink) {
            ctx.drawCenteredTextWithShadow(tr, Text.translatable("hud.flugzeugmod.stall").formatted(Formatting.BOLD), cx, wy, 0xFFFF5050);
            wy += 12;
        }
        if (plane.getFuel() <= 0) {
            ctx.drawCenteredTextWithShadow(tr, Text.translatable("hud.flugzeugmod.no_fuel"), cx, wy, 0xFFFF5050);
            wy += 12;
        } else if (fuel < 0.15f) {
            ctx.drawCenteredTextWithShadow(tr, Text.translatable("hud.flugzeugmod.low_fuel"), cx, wy, 0xFFFFCC33);
            wy += 12;
        }
        if (health < 0.25f) {
            ctx.drawCenteredTextWithShadow(tr, Text.translatable("hud.flugzeugmod.damaged"), cx, wy, 0xFFFF8833);
        }
    }

    private static void bar(DrawContext ctx, TextRenderer tr, int x, int y, Text label, float value, int color) {
        ctx.drawText(tr, label, x, y, 0xFFDDDDDD, true);
        int bx = x + 62;
        int bw = PANEL_WIDTH - 70;
        ctx.fill(bx, y, bx + bw, y + 8, 0xFF202020);
        int filled = Math.round(bw * MathHelper.clamp(value, 0f, 1f));
        ctx.fill(bx, y, bx + filled, y + 8, color);
        String pct = Math.round(MathHelper.clamp(value, 0f, 1f) * 100f) + "%";
        ctx.drawText(tr, pct, bx + bw / 2 - tr.getWidth(pct) / 2, y, 0xFFFFFFFF, true);
    }
}
