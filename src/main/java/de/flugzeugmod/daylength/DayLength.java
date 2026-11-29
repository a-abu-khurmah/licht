package de.flugzeugmod.daylength;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.context.CommandContext;
import de.flugzeugmod.FlugzeugMod;
import de.flugzeugmod.network.DayLengthPayload;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.WorldSavePath;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Einstellbare Tages- und Nachtlänge (Server-Seite).
 * <p>
 * Befehl:  /tageslaenge                    zeigt die aktuelle Einstellung
 *          /tageslaenge <tag> [nacht]      setzt die Länge in Minuten (eine Zahl = Tag und Nacht gleich)
 *          /tageslaenge standard           zurück auf Minecraft-Standard (10 + 10 Minuten)
 * Gespeichert wird pro Welt in der Datei flugzeugmod_tageslaenge.json im Weltordner.
 */
public final class DayLength {
    public static final DayClock SERVER_CLOCK = new DayClock();
    private static final String FILE = "flugzeugmod_tageslaenge.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private DayLength() {
    }

    public static void init() {
        PayloadTypeRegistry.playS2C().register(DayLengthPayload.ID, DayLengthPayload.CODEC);

        ServerLifecycleEvents.SERVER_STARTED.register(DayLength::load);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SERVER_CLOCK.reset());

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            ServerWorld overworld = server.getOverworld();
            if (overworld == null) return;
            long now = overworld.getTimeOfDay();
            long target = SERVER_CLOCK.adjust(now);
            if (target != now) overworld.setTimeOfDay(target);
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sender.sendPacket(payload()));

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            for (String name : new String[]{"tageslaenge", "daylength"}) {
                dispatcher.register(CommandManager.literal(name)
                        .executes(DayLength::show)
                        .then(CommandManager.literal("standard")
                                .requires(CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK))
                                .executes(ctx -> set(ctx, DayClock.DEFAULT_MINUTES, DayClock.DEFAULT_MINUTES)))
                        .then(CommandManager.argument("tag", FloatArgumentType.floatArg(0.5f, 1440f))
                                .requires(CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK))
                                .executes(ctx -> {
                                    float day = FloatArgumentType.getFloat(ctx, "tag");
                                    return set(ctx, day, day);
                                })
                                .then(CommandManager.argument("nacht", FloatArgumentType.floatArg(0.5f, 1440f))
                                        .executes(ctx -> set(ctx,
                                                FloatArgumentType.getFloat(ctx, "tag"),
                                                FloatArgumentType.getFloat(ctx, "nacht"))))));
            }
        });
    }

    private static DayLengthPayload payload() {
        return new DayLengthPayload(SERVER_CLOCK.dayMinutes(), SERVER_CLOCK.nightMinutes());
    }

    public static String fmt(float minutes) {
        return minutes == Math.round(minutes)
                ? String.valueOf(Math.round(minutes))
                : String.format(Locale.GERMANY, "%.1f", minutes);
    }

    private static int show(CommandContext<ServerCommandSource> ctx) {
        float d = SERVER_CLOCK.dayMinutes();
        float n = SERVER_CLOCK.nightMinutes();
        ctx.getSource().sendFeedback(() -> Text.translatable("message.flugzeugmod.daylength_show",
                fmt(d), fmt(n), fmt(d + n)).formatted(Formatting.GOLD), false);
        return 1;
    }

    private static int set(CommandContext<ServerCommandSource> ctx, float day, float night) {
        MinecraftServer server = ctx.getSource().getServer();
        SERVER_CLOCK.set(day, night);
        save(server);
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            ServerPlayNetworking.send(player, payload());
        }
        ctx.getSource().sendFeedback(() -> Text.translatable("message.flugzeugmod.daylength_set",
                fmt(day), fmt(night), fmt(day + night)).formatted(Formatting.GREEN), true);
        return 1;
    }

    private static Path file(MinecraftServer server) {
        return server.getSavePath(WorldSavePath.ROOT).resolve(FILE);
    }

    private static void load(MinecraftServer server) {
        SERVER_CLOCK.reset();
        Path path = file(server);
        if (!Files.exists(path)) return;
        try (Reader reader = Files.newBufferedReader(path)) {
            JsonObject json = GSON.fromJson(reader, JsonObject.class);
            float day = json.has("tagMinuten") ? json.get("tagMinuten").getAsFloat() : DayClock.DEFAULT_MINUTES;
            float night = json.has("nachtMinuten") ? json.get("nachtMinuten").getAsFloat() : DayClock.DEFAULT_MINUTES;
            SERVER_CLOCK.set(Math.max(0.5f, day), Math.max(0.5f, night));
            FlugzeugMod.LOGGER.info("Tageslänge geladen: Tag {} min, Nacht {} min", fmt(day), fmt(night));
        } catch (Exception e) {
            FlugzeugMod.LOGGER.warn("Konnte {} nicht lesen", path, e);
        }
    }

    private static void save(MinecraftServer server) {
        JsonObject json = new JsonObject();
        json.addProperty("tagMinuten", SERVER_CLOCK.dayMinutes());
        json.addProperty("nachtMinuten", SERVER_CLOCK.nightMinutes());
        try (Writer writer = Files.newBufferedWriter(file(server))) {
            GSON.toJson(json, writer);
        } catch (Exception e) {
            FlugzeugMod.LOGGER.warn("Konnte Tageslänge nicht speichern", e);
        }
    }
}
