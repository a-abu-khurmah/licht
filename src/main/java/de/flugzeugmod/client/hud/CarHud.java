package de.flugzeugmod.client.hud;

import de.flugzeugmod.entity.CarEntity;
import de.flugzeugmod.entity.CarType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;

/** Tacho-Anzeige für Autos (Farben im Format 0xAARRGGBB). */
public final class CarHud {
    private static final int PANEL_WIDTH = 160;

    private CarHud() {
    }

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden) return;
        if (!(client.player.getVehicle() instanceof CarEntity car)) return;

        TextRenderer tr = client.textRenderer;
        CarType type = car.getCarType();
        float fuel = (float) car.getFuel() / type.maxFuel;

        if (!CityHud.visible()) { // sonst zeigt das Stadt-HUD die Fahrzeug-Karte
            int x = 8;
            int y = ctx.getScaledWindowHeight() - 96;
            ctx.fill(x - 4, y - 4, x + PANEL_WIDTH, y + 70, 0x90000000);

            ctx.drawText(tr, Text.translatable(type.translationKey()).formatted(Formatting.BOLD, Formatting.GOLD), x, y, 0xFFFFFFFF, true);
            y += 13;

            float speed = car.getSpeed();
            int kmh = Math.round(Math.abs(speed) * 72f);
            String gear = speed < -0.01f ? "R" : Math.abs(speed) < 0.01f ? "N" : "D";
            ctx.drawText(tr, Text.translatable("hud.flugzeugmod.speed", kmh), x, y, 0xFFFFFFFF, true);
            ctx.drawText(tr, Text.translatable("hud.flugzeugmod.gear", gear), x + 100, y, 0xFFFFFF55, true);
            y += 12;

            // Tachobalken
            float rel = MathHelper.clamp(Math.abs(speed) / type.maxSpeed, 0f, 1f);
            int bw = PANEL_WIDTH - 8;
            ctx.fill(x, y, x + bw, y + 5, 0xFF202020);
            ctx.fill(x, y, x + Math.round(bw * rel), y + 5, rel > 0.85f ? 0xFFE04040 : 0xFF3FA9F5);
            y += 10;

            float health = car.getHealth() / type.maxHealth;
            bar(ctx, tr, x, y, Text.translatable("hud.flugzeugmod.fuel"), fuel, fuel < 0.15f ? 0xFFE04040 : 0xFFF0B030);
            y += 14;
            bar(ctx, tr, x, y, Text.translatable("hud.flugzeugmod.health"), health, health < 0.25f ? 0xFFE04040 : 0xFF50D050);

        }
        int cx = ctx.getScaledWindowWidth() / 2;
        if (car.getFuel() <= 0) {
            ctx.drawCenteredTextWithShadow(tr, Text.translatable("hud.flugzeugmod.car_no_fuel"), cx, 32, 0xFFFF5050);
        } else if (fuel < 0.15f) {
            ctx.drawCenteredTextWithShadow(tr, Text.translatable("hud.flugzeugmod.low_fuel"), cx, 32, 0xFFFFCC33);
        }
    }

    private static void bar(DrawContext ctx, TextRenderer tr, int x, int y, Text label, float value, int color) {
        ctx.drawText(tr, label, x, y, 0xFFDDDDDD, true);
        int bx = x + 62;
        int bw = PANEL_WIDTH - 70;
        ctx.fill(bx, y, bx + bw, y + 8, 0xFF202020);
        ctx.fill(bx, y, bx + Math.round(bw * MathHelper.clamp(value, 0f, 1f)), y + 8, color);
        String pct = Math.round(MathHelper.clamp(value, 0f, 1f) * 100f) + "%";
        ctx.drawText(tr, pct, bx + bw / 2 - tr.getWidth(pct) / 2, y, 0xFFFFFFFF, true);
    }
}
