# Flugzeug- & Auto-Mod (Fabric 1.21.11)

Mit LED-Werbetafeln für deine Stadt.

Drei fliegbare Flugzeuge und zwei fahrbare Autos für Minecraft Java 1.21.11 mit Fabric.

| Flugzeug | Sitze | Höchstgeschw. | Besonderheit |
|---|---|---|---|
| Sportflugzeug | 2 | ~86 km/h | wendig, leicht zu landen |
| Düsenjet | 1 | ~158 km/h | Nachbrenner-Flamme, Fahrwerk fährt in der Luft ein |
| Transportflugzeug | 4 | ~68 km/h | 2 Propeller, Glaskabine, sehr robust |

| Auto | Sitze | Höchstgeschw. | Besonderheit |
|---|---|---|---|
| Sportwagen | 2 | ~79 km/h | Cabrio, schnell, Spoiler |
| Geländewagen | 4 | ~58 km/h | fährt 1,3 Blöcke hohe Stufen hoch, sehr robust |
| Motocross MX 450 | 2 | ~112 km/h | legt sich in Kurven, Wheelie beim Gasgeben, klettert 1,5 Blöcke |

| Boot | Plätze | Höchstgeschw. | Besonderheit |
|---|---|---|---|
| Motoryacht | 7 | ~61 km/h | begehbar (auch in Fahrt), Salon mit Sofa, Küche, TV und Steuerstand, Achterdeck, Sonnenliege, Gischt am Heck |

## Bauen

1. **JDK 21** installieren (z. B. Temurin 21: https://adoptium.net).
2. Im Projektordner ein Terminal öffnen:
   - Windows: `gradlew.bat build`
   - Mac/Linux: `./gradlew build`
3. Die fertige Mod liegt danach in `build/libs/flugzeugmod-1.0.0.jar`.

Direkt testen ohne Installation: `gradlew runClient` startet Minecraft mit der Mod.

Falls Gradle meldet, dass eine Version nicht gefunden wird: auf https://fabricmc.net/develop
die aktuellen Werte für 1.21.11 nachschauen und in `gradle.properties` eintragen
(`loader_version`, `fabric_version`).

## Installieren

1. Den Fabric Loader für 1.21.11 installieren (https://fabricmc.net/use/installer).
2. In den Ordner `.minecraft/mods` legen:
   - `flugzeugmod-1.0.0.jar`
   - die **Fabric API** für 1.21.11 (https://modrinth.com/mod/fabric-api)
3. Minecraft mit dem Fabric-Profil starten.

## Spielen

**Herstellen:** Flugzeugmotor (Eisen, Kolben, Redstone, Schmelzofen) → daraus die Flugzeuge.
Im Kreativmodus gibt es einen eigenen Tab „Flugzeuge“.

**Abstellen:** Mit dem Flugzeug-Item auf einen Block rechtsklicken (es startet mit 25 % Tank).

**Einsteigen:** Rechtsklick auf das Flugzeug. Wer zuerst einsteigt, ist der Pilot.

| Taste | Funktion |
|---|---|
| W / S | Schub erhöhen / verringern (S am Boden bei 0 % = Bremse) |
| A / D | Lenken (in der Luft legt sich das Flugzeug in die Kurve) |
| Leertaste | Nase hoch (zum Abheben genug Tempo aufbauen!) |
| V | Nase runter (in den Optionen änderbar) |
| Shift | Aussteigen (Vorsicht in der Luft!) |

### Autos

**Herstellen:** Reifen (getrockneter Seetang + Schleimball) → Sportwagen oder Geländewagen
(Eisenblöcke, Flugzeugmotor, Glasscheibe, Reifen).

| Taste | Funktion |
|---|---|
| W | Gas |
| S | Bremsen – im Stand: rückwärts fahren |
| A / D | Lenken (nur während der Fahrt) |
| H | Hupe (in den Optionen änderbar) |
| Shift | Aussteigen |

Autos fahren automatisch kleine Stufen hoch, fallen von Klippen und nehmen bei Unfällen
(über ~32 km/h gegen eine Wand) Schaden. Tanken und Reparieren funktionieren wie beim Flugzeug.

### LED-Werbetafeln

Große Bildschirme (4 × 2 Blöcke), die Werbung in Endlosschleife zeigen – wie am Times Square.
Sie leuchten auch nachts in voller Helligkeit.

**Herstellen:** 3 Glasscheiben, 2 Redstone, 1 Leuchtstein, 3 Eisenbarren → 1 LED-Werbetafel.

**Aufstellen:** Auf den Platz klicken, der die **linke untere Ecke** werden soll. Die Tafel wächst
4 Blöcke nach rechts und 2 nach oben und schaut dich an. Baut man einen Teil ab, verschwindet
die ganze Tafel und droppt 1 Item.

**Rechtsklick** wechselt den Kanal:

| Kanal | Inhalt |
|---|---|
| 1 – Werbung | Block Cola, SkyAir, Turbo Autohaus, Pixel Pizza, Diamantbank, Kubus Burger, Yalla Food (Jordanien) (~35 s Schleife) |
| 2 – Stadt & Kultur | Kino, Konzert, Flugschule, Stadtwerke, „Willkommen in der Stadt“, Frankfurt-Skyline mit SkyAir (~31 s) |
| 3 – Lichtshow | bunte Farbwellen mit „CITY LIGHTS“ |
| Aus | schwarz, leuchtet nicht |

Alle Tafeln laufen synchron – stellst du mehrere nebeneinander, zeigen sie denselben Spot.

**Aus der Ferne:** Jede eingeschaltete Tafel strahlt einen großen, farbigen Lichtschein ab,
der **mit dem laufenden Werbespot die Farbe wechselt** – so sieht man bis etwa 160 Blöcke weit,
dass die Werbung wechselt (gehört zur Farblicht-Engine, Taste K). Tafeln, an denen du einmal
vorbeigekommen bist, merkt sich die Mod dafür.
Mit **Sodium**: Videoeinstellungen → Leistung → „Nur sichtbare Texturen animieren“ ausschalten,
sonst bleiben die Bilder in der Ferne manchmal stehen. Mit **Distant Horizons**: Die weit
entfernten Ersatz-Landschaften zeigen keine Animationen – dort ist nur der Lichtschein sichtbar.

#### Eigene Werbung

Mit `tools/eigene_werbung.py` machst du aus eigenen Bildern einen Kanal (braucht Python 3 und
Pillow: `pip3 install pillow`):

```
python3 tools/eigene_werbung.py bild1.png bild2.jpg animation.gif --kanal 1 --sekunden 5
```

Beste Bildgröße: **256 × 128 Pixel** (2:1). Animierte GIFs werden mit abgespielt.
Das Skript erzeugt den Ordner `Eigene-LED-Werbung` – kopiere ihn nach `.minecraft/resourcepacks`
und aktiviere ihn im Spiel unter Optionen → Ressourcenpakete. Kein neues Bauen der Mod nötig!

### LED-Streifen

Hell leuchtende, 1 Pixel dünne Lichtstreifen in **16 Farben** plus **Regenbogen** (wechselt
langsam und weich alle Farben). Lichtstärke 15 – so hell wie Leuchtstein – und auch im Dunkeln
voll leuchtend.

**Herstellen (formlos):** 1 Farbstoff + 2 Glowstonestaub + 1 Redstone → **8 Streifen**.
Regenbogen: roter + grüner + blauer Farbstoff + 2 Glowstonestaub + 1 Redstone.
(Schwarzer Farbstoff = Schwarzlicht, brauner Farbstoff = Warmweiß.)

**Anbringen:** Auf Boden, Decke oder Wand klicken. Auf dem Boden läuft der Streifen in deine
Blickrichtung, an Wänden waagrecht. Nebeneinander gesetzte Streifen ergeben eine durchgehende Linie.

| Aktion | Wirkung |
|---|---|
| Rechtsklick | an / aus |
| Schleichen + Rechtsklick | um 90° drehen (z. B. an der Wand senkrecht) |

Fällt der Block dahinter weg, fällt der Streifen ab. Man kann durch Streifen hindurchlaufen.

### Tageslänge

Tag und Nacht können getrennt verlängert oder verkürzt werden (Standard: je 10 Minuten).

**Im Menü:** Taste **O** drücken → Schieberegler für Tag und Nacht (1–120 Minuten) → Speichern.

**Per Befehl:**

| Befehl | Wirkung |
|---|---|
| `/tageslaenge` | zeigt die aktuelle Einstellung |
| `/tageslaenge 30` | Tag und Nacht je 30 Minuten |
| `/tageslaenge 40 10` | 40 Minuten Tag, 10 Minuten Nacht |
| `/tageslaenge standard` | zurück zu Minecraft-Standard |

Ändern geht nur mit Cheats (Einzelspieler: „Cheats erlauben“ beim Erstellen der Welt oder
über „Im LAN öffnen“) bzw. mit OP-Rechten auf einem Server. Die Einstellung wird pro Welt
gespeichert (`flugzeugmod_tageslaenge.json` im Weltordner). Schlafen und `/time set`
funktionieren weiterhin normal; ist `doDaylightCycle` aus, bleibt die Zeit stehen.

### Stadt-HUD

Kompakte Großstadt-Anzeige (Taste **U** schaltet zwischen Stadt-HUD und normaler Anzeige um):

- **Oben links:** schmale Balken für Leben, Rüstung und Hunger (unter Wasser: Luft).
- **Unten links:** Minikarte (80 × 80 Pixel, 1 Pixel = 1 Block), dreht sich mit der
  Blickrichtung; Uhrzeit, Norden, Punkte für Spieler (weiß), Fahrzeuge (hellblau),
  Monster (rot) und Tiere (grün).
- **Über der Karte (im Fahrzeug):** Name, Tempo, Treibstoff, Zustand.
- **Oben rechts:** Smaragde als „Geld“ und das Item in der Hand mit Munition/Haltbarkeit.

Die Karte wird als eine einzige Textur gezeichnet und im Hintergrund nach und nach
aktualisiert – das kostet kaum Leistung. Größe und Zoom: `MAP_SIZE` und `ZOOM` in
`client/hud/CityHud.java`.

### Radio (im Auto und Flugzeug)

Im Fahrzeug **Taste R** drücken → Radio-Menü mit **jordanischen Live-Sendern**.

- Die Senderliste wird beim Öffnen live aus dem freien Verzeichnis
  [radio-browser.info](https://www.radio-browser.info) geladen (nur MP3-Streams, die zuletzt
  funktioniert haben). „Sender neu laden“ holt eine frische Liste.
- Oben im Bild steht der Sender und – wenn der Sender ihn mitschickt – der aktuelle Titel.
- Lautstärke im Menü einstellbar (zusätzlich gilt die Minecraft-Gesamtlautstärke).
- Aussteigen pausiert das Radio, Einsteigen spielt den letzten Sender weiter.
- Das Radio hörst nur du selbst (nicht die anderen Spieler).

**Eigene Sender** trägst du in `.minecraft/config/flugzeugmod_radio.json` ein
(die Datei wird beim ersten Öffnen angelegt):

```json
{
  "sender": [
    { "name": "Mein Sender", "url": "https://beispiel.de/stream.mp3" }
  ]
}
```

Unterstützt: MP3-Streams sowie `.pls`/`.m3u`-Links darauf. Nicht unterstützt: AAC- und
HLS-Streams (`.m3u8`).

### Motorrad und Yacht

**Motocross MX 450:** Rezept: oben rechts Eisen, Mitte Eisen–Motor–Eisen, unten zwei Reifen.
Steuerung wie beim Auto. Bei Vollgas aus niedrigem Tempo steigt das Vorderrad (Wheelie),
in Kurven legt sich die Maschine in die Kurve.

**Motoryacht:** Rezept: 3 Glasscheiben, weiße Wolle–Motor–weiße Wolle, 3 Quarzblöcke.
Zum Aufstellen mit dem Item **auf eine Wasserfläche zielen** und rechtsklicken. Die Yacht
schwimmt, fährt nur im Wasser (auf Land sitzt sie fest), schaukelt leicht und zieht Gischt
hinter sich her. 7 Plätze: Steuerstand (fährt), 2× Salonsofa, 2× Achterdeck, 2× Sonnenliege.
Durch die getönten Scheiben sieht man den Salon. H = Schiffshorn, R = Radio.

**Auf der Yacht herumlaufen (auch während der Fahrt):** Die Mod hat dafür ein eigenes
Deck-System. Du kommst über die **Badeplattform am Heck** aus dem Wasser an Bord, läufst über
Achterdeck, Seitendecks und Bug und durch die offene Glastür **in den Salon**. Die Reling und
die Salonwände halten dich auf dem Schiff; ins Wasser geht es über die Badeplattform (oder per
Sprung über die Reling). Fährt oder dreht die Yacht, wirst du mitgenommen – ein Freund kann
steuern, während du an Deck stehst.
Rechtsklick auf Boden/Rumpf = hinsetzen. **Schleichen + Schlagen** beschädigt die Yacht
(normales Schlagen nicht, damit du sie beim Herumlaufen nicht kaputt machst).
Grenzen: Möbel sind nicht fest (man läuft durch Sofas), nur Spieler werden mitgenommen
(keine Tiere/Items). Auf Mehrspieler-Servern ggf. `allow-flight=true` setzen, da der Server
unter dem Deck keine Blöcke sieht.

### Farblicht-Engine

Minecraft kennt nur weißes Licht. Die Farblicht-Engine legt **farbiges Licht** über die Welt
(Taste **K** schaltet sie an/aus):

- **Farbige Beleuchtung:** Jede Lichtquelle in deiner Nähe färbt die Wände, Böden und Decken
  um sich herum in ihrer Farbe – mit weichem Verlauf, und Wände dazwischen werfen Schatten.
- **Glühen (Bloom):** ein weicher Lichthof um jede Lichtquelle, auch aus der Ferne sichtbar.
- **Farben:** LED-Streifen in ihrer Farbe (Regenbogen wechselt), LED-Tafeln je nach Kanal,
  Fackeln/Laternen/Kerzen warm-orange, Seelenfeuer blau, Redstone rot, Seelaterne eisblau,
  Amethyst lila, Lava/Feuer/Magma orange-rot, Froschlichter gelb/grün/rosa …
- Tagsüber und unter freiem Himmel wird der Effekt automatisch schwächer, nachts und in
  Höhlen/Gebäuden ist er am stärksten.

Leistung: Die Engine sucht im Hintergrund die nächsten 96 Lichtquellen im Umkreis von
20 Blöcken und berechnet die beleuchteten Flächen nach und nach vor. Bei schwachen
Rechnern mit K ausschalten. Einstellungen (Reichweite, Anzahl) oben in
`client/light/ColorLightEngine.java`.

### Für alle Fahrzeuge

**Tanken:** Rechtsklick mit Kerosin-Kanister, Kohle, Holzkohle, Kohleblock oder Lohenrute.
**Reparieren:** Rechtsklick mit Eisenbarren.
**Abbauen:** Draufschlagen, bis es kaputt ist (droppt das Item).

**Schaden:** Gegen Wände fliegen oder zu hart landen beschädigt Flugzeug und Insassen.
Bei 0 % explodiert das Flugzeug (ohne Blöcke zu zerstören).
Bei zu wenig Tempo gibt es einen Strömungsabriss: Die Nase sinkt, ein Warnton piept.

## Projektaufbau

```
src/main/java/de/flugzeugmod/
  FlugzeugMod.java          Hauptklasse
  ModSounds.java            Sounds
  entity/PlaneType.java     ALLE Werte der Flugzeuge (Tempo, Tank, Sitze …) – hier anpassen!
  entity/PlaneEntity.java   Flugphysik, Treibstoff, Schaden, Einsteigen
  entity/CarType.java       ALLE Werte der Autos – hier anpassen!
  entity/CarEntity.java     Fahrphysik der Autos
  block/LedScreenBlock.java LED-Werbetafel (4×2 Blöcke, Kanäle)
  block/LedStripBlock.java  LED-Streifen (Farben in ModBlocks.java)
  daylength/                Tageslänge (Befehl, Speichern, Uhr)
  client/gui/               Einstellungsmenüs (Tageslänge, Radio)
  client/radio/             Radio: Senderliste, Stream-Wiedergabe
  client/DeckWalking.java   Herumlaufen auf der fahrenden Yacht (eigene Deck-Physik)
  client/light/             Farblicht-Engine (farbiges Licht + Glühen)
  item/                     Items, Rezept-Treibstoffwerte, Kreativ-Tab
  network/                  Pakete Client -> Server (Schub, Aufprall)
  client/model/             3D-Modelle (aus Quadern)
  client/render/            Renderer (Neigen, Rollen, Wackeln bei Treffern)
  client/hud/               Cockpit-Anzeige
  client/sound/             Motorgeräusch
src/main/resources/assets/flugzeugmod/
  textures/entity/*.png     Flugzeugtexturen: 8 Farbstreifen à 64 px – einfach umfärben!
  textures/block/led/       Werbespots: c<Kanal>_<Spalte>_<Zeile>.png (+ .mcmeta = Abspielfolge)
tools/eigene_werbung.py     eigene Bilder als LED-Werbung
```
