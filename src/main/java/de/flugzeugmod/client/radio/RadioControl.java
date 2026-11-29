package de.flugzeugmod.client.radio;

import de.flugzeugmod.entity.CarEntity;
import de.flugzeugmod.entity.PlaneEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;

/** Radio nur im Fahrzeug: Aussteigen pausiert, Einsteigen spielt den letzten Sender weiter. */
public final class RadioControl {
    private static RadioStations.Station lastStation;
    private static boolean pausedByExit;

    private RadioControl() {
    }

    public static boolean inVehicle(MinecraftClient client) {
        return client.player != null
                && (client.player.getVehicle() instanceof PlaneEntity || client.player.getVehicle() instanceof CarEntity);
    }

    public static void select(RadioStations.Station station) {
        lastStation = station;
        pausedByExit = false;
        if (station == null) RadioPlayer.stop();
        else RadioPlayer.play(station);
    }

    public static void tick(MinecraftClient client) {
        RadioPlayer.masterVolume = client.options.getSoundVolume(SoundCategory.MASTER);
        boolean inVehicle = inVehicle(client);
        if (!inVehicle && RadioPlayer.current() != null) {
            RadioPlayer.stop();
            pausedByExit = true;
        } else if (inVehicle && pausedByExit && lastStation != null) {
            pausedByExit = false;
            RadioPlayer.play(lastStation);
        }
    }

    public static void onDisconnect() {
        RadioPlayer.stop();
        pausedByExit = false;
    }

    /** Kleine Anzeige oben in der Mitte: Sender und aktueller Titel. */
    public static void renderHud(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        RadioStations.Station station = RadioPlayer.current();
        if (station == null || client.options.hudHidden) return;
        TextRenderer tr = client.textRenderer;
        String second = switch (RadioPlayer.state()) {
            case CONNECTING -> Text.translatable("radio.flugzeugmod.connecting").getString();
            case ERROR -> Text.translatable("radio.flugzeugmod.error").getString();
            default -> RadioPlayer.nowPlaying();
        };
        String first = "♪ " + tr.trimToWidth(station.name(), 200);
        second = tr.trimToWidth(second, 260);
        int cx = ctx.getScaledWindowWidth() / 2;
        int w = (int) (Math.max(tr.getWidth(first), tr.getWidth(second)) * 0.75f) + 10;
        ctx.fill(cx - w / 2, 2, cx + w / 2, second.isEmpty() ? 12 : 20, 0x88000000);
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(cx, 4);
        ctx.getMatrices().scale(0.75f, 0.75f);
        ctx.drawText(tr, first, -tr.getWidth(first) / 2, 0, 0xFF33CCFF, true);
        if (!second.isEmpty()) {
            int color = RadioPlayer.state() == RadioPlayer.State.ERROR ? 0xFFFF6060 : 0xFFFFFFFF;
            ctx.drawText(tr, second, -tr.getWidth(second) / 2, 11, color, true);
        }
        ctx.getMatrices().popMatrix();
    }
}
