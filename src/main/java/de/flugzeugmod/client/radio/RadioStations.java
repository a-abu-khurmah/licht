package de.flugzeugmod.client.radio;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.flugzeugmod.FlugzeugMod;
import net.fabricmc.loader.api.FabricLoader;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Senderliste fürs Radio.
 * <p>
 * 1. Eigene Sender aus config/flugzeugmod_radio.json (werden zuerst angezeigt).
 * 2. Jordanische Live-Sender aus dem freien Verzeichnis radio-browser.info (nur MP3-Streams,
 *    die das Verzeichnis zuletzt als funktionierend geprüft hat). So bleibt die Liste aktuell,
 *    auch wenn Sender ihre Stream-Adresse ändern.
 */
public final class RadioStations {
    public record Station(String name, String url, String info) {
    }

    private static final String[] API_SERVERS = {
            "https://all.api.radio-browser.info",
            "https://de1.api.radio-browser.info",
            "https://fi1.api.radio-browser.info",
            "https://de2.api.radio-browser.info"};
    private static final String QUERY = "/json/stations/search?countrycode=JO&codec=MP3&hidebroken=true"
            + "&order=clickcount&reverse=true&limit=60";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static volatile List<Station> cached;
    private static volatile CompletableFuture<List<Station>> loading;

    private RadioStations() {
    }

    public static List<Station> cached() {
        return cached;
    }

    /** Lädt die Liste im Hintergrund (nur einmal gleichzeitig). */
    public static synchronized CompletableFuture<List<Station>> load(boolean force) {
        if (!force && cached != null) return CompletableFuture.completedFuture(cached);
        if (loading != null && !loading.isDone()) return loading;
        loading = CompletableFuture.supplyAsync(() -> {
            Map<String, Station> result = new LinkedHashMap<>();
            for (Station s : loadCustom()) result.put(s.name().toLowerCase(Locale.ROOT), s);
            for (Station s : loadDirectory()) result.putIfAbsent(s.name().toLowerCase(Locale.ROOT), s);
            cached = new ArrayList<>(result.values());
            return cached;
        });
        return loading;
    }

    private static List<Station> loadDirectory() {
        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(6))
                .followRedirects(HttpClient.Redirect.ALWAYS)
                .build();
        for (String server : API_SERVERS) {
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(server + QUERY))
                        .header("User-Agent", "FlugzeugMod/1.0 (Minecraft Fabric)")
                        .timeout(Duration.ofSeconds(10))
                        .GET().build();
                HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                if (response.statusCode() != 200) continue;
                JsonArray array = GSON.fromJson(response.body(), JsonArray.class);
                List<Station> list = new ArrayList<>();
                for (JsonElement el : array) {
                    JsonObject o = el.getAsJsonObject();
                    String name = str(o, "name").trim();
                    String url = str(o, "url_resolved").trim();
                    if (url.isEmpty()) url = str(o, "url").trim();
                    if (name.isEmpty() || url.isEmpty() || url.contains(".m3u8")) continue;
                    if (o.has("hls") && o.get("hls").getAsInt() == 1) continue;
                    int bitrate = o.has("bitrate") ? o.get("bitrate").getAsInt() : 0;
                    String tags = str(o, "tags");
                    String info = (bitrate > 0 ? bitrate + " kbit/s" : "")
                            + (tags.isEmpty() ? "" : (bitrate > 0 ? " · " : "") + tags.replace(",", ", "));
                    list.add(new Station(name, url, info));
                }
                FlugzeugMod.LOGGER.info("Radio: {} jordanische Sender von {} geladen", list.size(), server);
                return list;
            } catch (Exception e) {
                FlugzeugMod.LOGGER.warn("Radio: Senderverzeichnis {} nicht erreichbar: {}", server, e.toString());
            }
        }
        return List.of();
    }

    private static String str(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : "";
    }

    /** Eigene Sender. Legt beim ersten Mal eine Beispieldatei an. */
    private static List<Station> loadCustom() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("flugzeugmod_radio.json");
        List<Station> list = new ArrayList<>();
        try {
            if (!Files.exists(file)) {
                JsonObject root = new JsonObject();
                root.addProperty("hinweis", "Eigene Sender: name + url (MP3-Stream, .pls oder .m3u). "
                        + "Die jordanischen Sender werden automatisch aus radio-browser.info geladen.");
                JsonArray stations = new JsonArray();
                root.add("sender", stations);
                Files.writeString(file, GSON.toJson(root));
                return list;
            }
            JsonObject root = GSON.fromJson(Files.readString(file), JsonObject.class);
            if (root != null && root.has("sender")) {
                for (JsonElement el : root.getAsJsonArray("sender")) {
                    JsonObject o = el.getAsJsonObject();
                    String name = str(o, "name");
                    String url = str(o, "url");
                    if (!name.isBlank() && !url.isBlank()) list.add(new Station(name, url, "eigener Sender"));
                }
            }
        } catch (Exception e) {
            FlugzeugMod.LOGGER.warn("Radio: {} konnte nicht gelesen werden", file, e);
        }
        return list;
    }
}
