#!/usr/bin/env python3
"""
Eigene Werbung für die LED-Werbetafeln erstellen.

Aus deinen Bildern (PNG, JPG oder animierte GIFs) wird ein Ressourcenpaket gebaut,
das einen Kanal der LED-Tafeln ersetzt. Die Bilder laufen nacheinander in einer
Endlosschleife und schieben sich beim Wechsel ins Bild.

Benötigt: Python 3 und Pillow   (Mac: pip3 install pillow)

Beispiele:
    python3 eigene_werbung.py bild1.png bild2.jpg animation.gif
    python3 eigene_werbung.py --kanal 2 --sekunden 6 *.png

Danach den Ordner "Eigene-LED-Werbung" in den Ordner resourcepacks von Minecraft
kopieren und im Spiel unter Optionen → Ressourcenpakete aktivieren.
Beste Bildgröße: 256 × 128 Pixel (Seitenverhältnis 2:1).
"""
import argparse
import json
import os
import sys

try:
    from PIL import Image, ImageEnhance, ImageSequence
except ImportError:
    sys.exit("Pillow fehlt. Installiere es mit:  pip3 install pillow")

# Bildschirm: 4 × 2 Blöcke, 64 Pixel pro Block
TILES_X, TILES_Y, TILE = 4, 2, 64
W, H = TILES_X * TILE, TILES_Y * TILE
TRANSITION_FRAMES = 6


def led_effect(img):
    """Lässt ein 256×128-Bild wie eine LED-Wand aussehen (sichtbare Leuchtpunkte)."""
    img = img.convert("RGB")
    small = img.resize((W // 2, H // 2), Image.LANCZOS)
    small = ImageEnhance.Color(small).enhance(1.25)
    small = ImageEnhance.Contrast(small).enhance(1.15)
    small = ImageEnhance.Brightness(small).enhance(1.08)
    big = small.resize((W, H), Image.NEAREST)
    px = big.load()
    for y in range(H):
        for x in range(W):
            r, g, b = px[x, y]
            # dezentes Raster: aus der Ferne (verkleinerte Textur) bleibt das Bild hell und klar
            if x % 2 == 1 and y % 2 == 1:
                f = 0.78
            elif x % 2 == 1 or y % 2 == 1:
                f = 0.92
            else:
                continue
            px[x, y] = (int(r * f), int(g * f), int(b * f))
    return big


def fit_cover(img):
    """Skaliert ein Bild so, dass es den Bildschirm komplett füllt (Ränder werden abgeschnitten)."""
    img = img.convert("RGB")
    scale = max(W / img.width, H / img.height)
    img = img.resize((max(W, round(img.width * scale)), max(H, round(img.height * scale))), Image.LANCZOS)
    left = (img.width - W) // 2
    top = (img.height - H) // 2
    return img.crop((left, top, left + W, top + H))


def slide(old, new, steps=TRANSITION_FRAMES):
    """Neues Bild schiebt das alte nach links aus dem Bildschirm."""
    frames = []
    for i in range(1, steps + 1):
        t = i / (steps + 1)
        t = t * t * (3 - 2 * t)  # weich abbremsen
        off = round(W * t)
        f = Image.new("RGB", (W, H))
        f.paste(old, (-off, 0))
        f.paste(new, (W - off, 0))
        frames.append(f)
    return frames


class Channel:
    """Sammelt die Einzelbilder und die Abspielreihenfolge eines Kanals."""

    def __init__(self):
        self.frames = []    # einzigartige Bilder (bereits mit LED-Effekt)
        self.sequence = []  # (index, ticks)

    def add_frame(self, img, already_led=False):
        self.frames.append(img if already_led else led_effect(img))
        return len(self.frames) - 1

    def play(self, index, ticks):
        self.sequence.append((index, max(1, int(ticks))))


def build_playlist(spots, channel=None):
    """
    spots: Liste von Werbespots. Jeder Spot ist eine Liste von (Bild, Ticks).
    Zwischen den Spots wird automatisch eine Schiebe-Überblendung eingefügt.
    """
    channel = channel or Channel()
    led_cache = {}  # gleiches Ausgangsbild -> nur einmal umrechnen und speichern

    def led(img):
        if id(img) not in led_cache:
            led_cache[id(img)] = led_effect(img)
        return led_cache[id(img)]

    led_spots = [[(led(img), t) for img, t in spot] for spot in spots]
    index_of = {}
    for i, spot in enumerate(led_spots):
        prev_last = led_spots[i - 1][-1][0]
        for f in slide(prev_last, spot[0][0]):
            channel.play(channel.add_frame(f, already_led=True), 1)
        for img, ticks in spot:
            if id(img) not in index_of:
                index_of[id(img)] = channel.add_frame(img, already_led=True)
            channel.play(index_of[id(img)], ticks)
    return channel


def average_color(img):
    """Mittlere Farbe eines Bildes (für den farbigen Lichtschein der Tafel)."""
    small = img.convert("RGB").resize((1, 1), Image.BOX)
    return list(small.getpixel((0, 0)))


def write_glow_timeline(channel, number, texture_dir):
    """Farbverlauf des Lichtscheins: pro Abschnitt (Ticks, R, G, B) – passend zur Animation."""
    colors = [average_color(f) for f in channel.frames]
    timeline = [[t] + colors[i] for i, t in channel.sequence]
    path = os.path.join(texture_dir, "..", "..", "..", "led", f"channel_{number}.json")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump({"timeline": timeline}, f)


def write_channel(channel, number, texture_dir):
    """Zerlegt den Kanal in 8 Kacheln (eine pro Block) und schreibt PNG + .mcmeta."""
    os.makedirs(texture_dir, exist_ok=True)
    write_glow_timeline(channel, number, texture_dir)
    meta = {"animation": {"frames": [{"index": i, "time": t} for i, t in channel.sequence]}}
    for py in range(TILES_Y):
        for px in range(TILES_X):
            strip = Image.new("RGB", (TILE, TILE * len(channel.frames)))
            x0, y0 = px * TILE, (TILES_Y - 1 - py) * TILE
            for n, frame in enumerate(channel.frames):
                strip.paste(frame.crop((x0, y0, x0 + TILE, y0 + TILE)), (0, n * TILE))
            name = f"c{number}_{px}_{py}.png"
            strip.save(os.path.join(texture_dir, name), optimize=True)
            with open(os.path.join(texture_dir, name + ".mcmeta"), "w") as f:
                json.dump(meta, f)


def load_spot(path, seconds):
    """Lädt ein Bild oder GIF als Werbespot."""
    img = Image.open(path)
    if getattr(img, "is_animated", False):
        frames = []
        for frame in ImageSequence.Iterator(img):
            ms = frame.info.get("duration", 100) or 100
            frames.append((fit_cover(frame), max(1, round(ms / 50))))
        total = sum(t for _, t in frames)
        repeats = max(1, round(seconds * 20 / max(total, 1)))
        return frames * repeats
    return [(fit_cover(img), seconds * 20)]


def main():
    parser = argparse.ArgumentParser(description="Eigene Werbung für die LED-Werbetafeln der Flugzeug- & Auto-Mod")
    parser.add_argument("bilder", nargs="+", help="PNG-, JPG- oder GIF-Dateien")
    parser.add_argument("--kanal", type=int, default=1, choices=[1, 2, 3], help="welcher Kanal ersetzt wird (Standard: 1)")
    parser.add_argument("--sekunden", type=float, default=5, help="Anzeigedauer pro Bild (Standard: 5)")
    parser.add_argument("--ausgabe", default="Eigene-LED-Werbung", help="Name des Ressourcenpakets")
    args = parser.parse_args()

    spots = [load_spot(p, args.sekunden) for p in args.bilder]
    channel = build_playlist(spots)

    tex = os.path.join(args.ausgabe, "assets", "flugzeugmod", "textures", "block", "led")
    write_channel(channel, args.kanal - 1, tex)
    with open(os.path.join(args.ausgabe, "pack.mcmeta"), "w", encoding="utf-8") as f:
        json.dump({"pack": {"description": f"Eigene LED-Werbung (Kanal {args.kanal})",
                            "min_format": 75, "max_format": 75}}, f, ensure_ascii=False, indent=2)
    print(f"Fertig! {len(args.bilder)} Werbespot(s), {len(channel.frames)} Einzelbilder.")
    print(f"Kopiere den Ordner '{args.ausgabe}' nach .minecraft/resourcepacks und aktiviere ihn im Spiel.")


if __name__ == "__main__":
    main()
