package de.flugzeugmod.client.gui;

import de.flugzeugmod.client.radio.RadioControl;
import de.flugzeugmod.client.radio.RadioPlayer;
import de.flugzeugmod.client.radio.RadioStations;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;

import java.util.List;

/** Radio-Menü (Taste R im Auto oder Flugzeug). */
public class RadioScreen extends Screen {
    private static final int PER_PAGE = 10;
    private static int page;

    public RadioScreen() {
        super(Text.translatable("radio.flugzeugmod.title"));
    }

    @Override
    protected void init() {
        List<RadioStations.Station> stations = RadioStations.cached();
        if (stations == null) {
            RadioStations.load(false).thenRun(this::refreshLater);
        }
        int cx = width / 2;
        int top = 46;

        if (stations != null && !stations.isEmpty()) {
            int pages = (stations.size() + PER_PAGE - 1) / PER_PAGE;
            page = Math.max(0, Math.min(page, pages - 1));
            for (int i = 0; i < PER_PAGE; i++) {
                int index = page * PER_PAGE + i;
                if (index >= stations.size()) break;
                RadioStations.Station s = stations.get(index);
                boolean playing = RadioPlayer.current() != null && RadioPlayer.current().url().equals(s.url());
                String label = (playing ? "▶ " : "") + textRenderer.trimToWidth(s.name(), 132);
                ButtonWidget button = ButtonWidget.builder(Text.literal(label), b -> {
                            RadioControl.select(s);
                            clearAndInit();
                        })
                        .dimensions(cx - 152 + (i % 2) * 154, top + (i / 2) * 22, 150, 20)
                        .tooltip(s.info().isEmpty() ? null : net.minecraft.client.gui.tooltip.Tooltip.of(Text.literal(s.info())))
                        .build();
                addDrawableChild(button);
            }
            int y = top + (PER_PAGE / 2) * 22 + 4;
            addDrawableChild(ButtonWidget.builder(Text.literal("◀"), b -> { page--; clearAndInit(); })
                    .dimensions(cx - 152, y, 30, 20).build()).active = page > 0;
            addDrawableChild(ButtonWidget.builder(Text.literal("▶"), b -> { page++; clearAndInit(); })
                    .dimensions(cx + 122, y, 30, 20).build()).active = page < pages - 1;
        }

        int y = top + (PER_PAGE / 2) * 22 + 4;
        addDrawableChild(ButtonWidget.builder(Text.translatable("radio.flugzeugmod.off"), b -> {
            RadioControl.select(null);
            clearAndInit();
        }).dimensions(cx - 118, y, 116, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("radio.flugzeugmod.reload"), b -> {
            RadioStations.load(true).thenRun(this::refreshLater);
            clearAndInit();
        }).dimensions(cx + 2, y, 116, 20).build());

        addDrawableChild(new VolumeSlider(cx - 100, y + 26));
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"), b -> close())
                .dimensions(cx - 100, y + 52, 200, 20).build());
    }

    private void refreshLater() {
        if (client != null) {
            client.execute(() -> {
                if (client.currentScreen == this) clearAndInit();
            });
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        super.render(context, mouseX, mouseY, deltaTicks);
        int cx = width / 2;
        context.drawCenteredTextWithShadow(textRenderer, title, cx, 12, 0xFFFFFFFF);
        String status;
        RadioStations.Station current = RadioPlayer.current();
        if (RadioStations.cached() == null) {
            status = Text.translatable("radio.flugzeugmod.loading").getString();
        } else if (RadioStations.cached().isEmpty()) {
            status = Text.translatable("radio.flugzeugmod.none").getString();
        } else if (current == null) {
            status = Text.translatable("radio.flugzeugmod.choose").getString();
        } else if (RadioPlayer.state() == RadioPlayer.State.CONNECTING) {
            status = current.name() + " – " + Text.translatable("radio.flugzeugmod.connecting").getString();
        } else if (RadioPlayer.state() == RadioPlayer.State.ERROR) {
            status = current.name() + " – " + Text.translatable("radio.flugzeugmod.error").getString();
        } else {
            status = "♪ " + current.name() + (RadioPlayer.nowPlaying().isEmpty() ? "" : " – " + RadioPlayer.nowPlaying());
        }
        context.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(status, 300), cx, 28, 0xFFFFDD66);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private static class VolumeSlider extends SliderWidget {
        VolumeSlider(int x, int y) {
            super(x, y, 200, 20, Text.empty(), RadioPlayer.volume);
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Text.translatable("radio.flugzeugmod.volume", Math.round(value * 100)));
        }

        @Override
        protected void applyValue() {
            RadioPlayer.volume = (float) value;
        }
    }
}
