package de.flugzeugmod.client.gui;

import de.flugzeugmod.daylength.DayClock;
import de.flugzeugmod.daylength.DayLength;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

/**
 * Einstellungsmenü für die Tageslänge (Taste O).
 * Speichern schickt den Befehl /tageslaenge an den Server – dafür braucht man Cheats bzw. OP-Rechte.
 */
public class DayLengthScreen extends Screen {
    private static final int MIN = 1;
    private static final int MAX = 120;

    private float day;
    private float night;
    private MinutesSlider daySlider;
    private MinutesSlider nightSlider;

    public DayLengthScreen(float day, float night) {
        super(Text.translatable("gui.flugzeugmod.daylength.title"));
        this.day = day;
        this.night = night;
    }

    @Override
    protected void init() {
        int cx = width / 2;
        int y = height / 2 - 50;
        daySlider = addDrawableChild(new MinutesSlider(cx - 100, y, "gui.flugzeugmod.daylength.day", day));
        nightSlider = addDrawableChild(new MinutesSlider(cx - 100, y + 26, "gui.flugzeugmod.daylength.night", night));

        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.flugzeugmod.daylength.default"), b -> {
            daySlider.setMinutes(DayClock.DEFAULT_MINUTES);
            nightSlider.setMinutes(DayClock.DEFAULT_MINUTES);
        }).dimensions(cx - 100, y + 56, 200, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.flugzeugmod.daylength.save"), b -> {
            if (client != null && client.player != null) {
                client.player.networkHandler.sendChatCommand("tageslaenge "
                        + daySlider.minutes() + " " + nightSlider.minutes());
            }
            close();
        }).dimensions(cx - 100, y + 86, 98, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.cancel"), b -> close())
                .dimensions(cx + 2, y + 86, 98, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        super.render(context, mouseX, mouseY, deltaTicks);
        int cx = width / 2;
        int y = height / 2 - 50;
        context.drawCenteredTextWithShadow(textRenderer, title, cx, y - 34, 0xFFFFFFFF);
        int total = daySlider.minutes() + nightSlider.minutes();
        context.drawCenteredTextWithShadow(textRenderer,
                Text.translatable("gui.flugzeugmod.daylength.total", total), cx, y - 18, 0xFFFFDD66);
        context.drawCenteredTextWithShadow(textRenderer,
                Text.translatable("gui.flugzeugmod.daylength.hint"), cx, y + 116, 0xFFAAAAAA);
    }

    /** Schieberegler von 1 bis 120 Minuten. */
    private static class MinutesSlider extends SliderWidget {
        private final String key;

        MinutesSlider(int x, int y, String key, float minutes) {
            super(x, y, 200, 20, Text.empty(), toValue(minutes));
            this.key = key;
            updateMessage();
        }

        private static double toValue(float minutes) {
            return MathHelper.clamp((minutes - MIN) / (double) (MAX - MIN), 0.0, 1.0);
        }

        int minutes() {
            return MIN + (int) Math.round(value * (MAX - MIN));
        }

        void setMinutes(float minutes) {
            value = toValue(minutes);
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Text.translatable(key, minutes()));
        }

        @Override
        protected void applyValue() {
            // Wert wird erst beim Speichern übernommen
        }
    }

    /** Für die Anzeige im Menü. */
    public static String describe(float day, float night) {
        return DayLength.fmt(day) + " / " + DayLength.fmt(night);
    }
}
