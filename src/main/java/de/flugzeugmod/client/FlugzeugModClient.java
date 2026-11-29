package de.flugzeugmod.client;

import de.flugzeugmod.FlugzeugMod;
import de.flugzeugmod.ModSounds;
import de.flugzeugmod.client.gui.DayLengthScreen;
import de.flugzeugmod.client.gui.RadioScreen;
import de.flugzeugmod.client.radio.RadioControl;
import de.flugzeugmod.client.light.ColorLightEngine;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import de.flugzeugmod.client.hud.CarHud;
import de.flugzeugmod.client.hud.CityHud;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.util.Identifier;
import de.flugzeugmod.daylength.DayClock;
import de.flugzeugmod.network.DayLengthPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import de.flugzeugmod.client.hud.PlaneHud;
import de.flugzeugmod.client.model.CarModels;
import de.flugzeugmod.client.render.CarRenderer;
import de.flugzeugmod.client.sound.CarEngineSound;
import de.flugzeugmod.entity.CarEntity;
import de.flugzeugmod.entity.CarType;
import de.flugzeugmod.item.CarItem;
import de.flugzeugmod.block.ModBlocks;
import de.flugzeugmod.network.HornPayload;
import de.flugzeugmod.client.model.PlaneModels;
import de.flugzeugmod.client.render.PlaneRenderer;
import de.flugzeugmod.client.sound.PlaneEngineSound;
import de.flugzeugmod.entity.ModEntities;
import de.flugzeugmod.entity.PlaneEntity;
import de.flugzeugmod.entity.PlaneType;
import de.flugzeugmod.network.ControlPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.minecraft.block.Block;
import net.minecraft.client.render.BlockRenderLayer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.PlayerInput;
import de.flugzeugmod.item.PlaneItem;
import org.lwjgl.glfw.GLFW;

public class FlugzeugModClient implements ClientModInitializer {
    public static final EntityModelLayer PROPELLER_LAYER = new EntityModelLayer(FlugzeugMod.id("propeller_plane"), "main");
    public static final EntityModelLayer JET_LAYER = new EntityModelLayer(FlugzeugMod.id("jet"), "main");
    public static final EntityModelLayer TRANSPORT_LAYER = new EntityModelLayer(FlugzeugMod.id("transport_plane"), "main");

    /** Leertaste = Nase hoch (Sprungtaste), diese Taste = Nase runter. In den Steuerungs-Optionen änderbar. */
    public static KeyBinding pitchDownKey;
    /** Hupe im Auto (Standard: H). */
    public static KeyBinding hornKey;
    /** Menü für die Tageslänge (Standard: O). */
    public static KeyBinding dayLengthKey;
    /** Stadt-HUD an/aus (Standard: U). */
    public static KeyBinding cityHudKey;
    /** Radio-Menü im Fahrzeug (Standard: R). */
    public static KeyBinding radioKey;
    /** Farblicht-Engine an/aus (Standard: K). */
    public static KeyBinding colorLightKey;

    /** Tageslänge auf dem Client – läuft parallel zum Server, damit die Sonne nicht ruckelt. */
    public static final DayClock CLIENT_CLOCK = new DayClock();

    public static final EntityModelLayer SPORTS_CAR_LAYER = new EntityModelLayer(FlugzeugMod.id("sports_car"), "main");
    public static final EntityModelLayer OFFROAD_CAR_LAYER = new EntityModelLayer(FlugzeugMod.id("offroad_car"), "main");
    public static final EntityModelLayer DIRT_BIKE_LAYER = new EntityModelLayer(FlugzeugMod.id("dirt_bike"), "main");
    public static final EntityModelLayer YACHT_LAYER = new EntityModelLayer(FlugzeugMod.id("yacht"), "main");

    private float lastSentThrottle = -1f;
    private int resendTimer;
    private int stallBeepTimer;

    @Override
    public void onInitializeClient() {
        // LED-Streifen: halbtransparenter, farbiger Lichtschein
        BlockRenderLayerMap.putBlocks(BlockRenderLayer.TRANSLUCENT, ModBlocks.LED_STRIPS.values().toArray(new Block[0]));

        EntityModelLayerRegistry.registerModelLayer(PROPELLER_LAYER, PlaneModels::createPropeller);
        EntityModelLayerRegistry.registerModelLayer(JET_LAYER, PlaneModels::createJet);
        EntityModelLayerRegistry.registerModelLayer(TRANSPORT_LAYER, PlaneModels::createTransport);
        EntityModelLayerRegistry.registerModelLayer(SPORTS_CAR_LAYER, CarModels::createSports);
        EntityModelLayerRegistry.registerModelLayer(OFFROAD_CAR_LAYER, CarModels::createOffroad);
        EntityModelLayerRegistry.registerModelLayer(DIRT_BIKE_LAYER, CarModels::createDirtBike);
        EntityModelLayerRegistry.registerModelLayer(YACHT_LAYER, CarModels::createYacht);

        EntityRendererRegistry.register(ModEntities.PROPELLER_PLANE, ctx -> new PlaneRenderer(ctx, PROPELLER_LAYER,
                FlugzeugMod.id("textures/entity/propeller_plane.png"), PlaneType.PROPELLER.scale));
        EntityRendererRegistry.register(ModEntities.JET, ctx -> new PlaneRenderer(ctx, JET_LAYER,
                FlugzeugMod.id("textures/entity/jet.png"), PlaneType.JET.scale));
        EntityRendererRegistry.register(ModEntities.TRANSPORT_PLANE, ctx -> new PlaneRenderer(ctx, TRANSPORT_LAYER,
                FlugzeugMod.id("textures/entity/transport_plane.png"), PlaneType.TRANSPORT.scale));
        EntityRendererRegistry.register(ModEntities.SPORTS_CAR, ctx -> new CarRenderer(ctx, SPORTS_CAR_LAYER,
                FlugzeugMod.id("textures/entity/sports_car.png"), CarType.SPORTS.scale));
        EntityRendererRegistry.register(ModEntities.OFFROAD_CAR, ctx -> new CarRenderer(ctx, OFFROAD_CAR_LAYER,
                FlugzeugMod.id("textures/entity/offroad_car.png"), CarType.OFFROAD.scale));
        EntityRendererRegistry.register(ModEntities.DIRT_BIKE, ctx -> new CarRenderer(ctx, DIRT_BIKE_LAYER,
                FlugzeugMod.id("textures/entity/dirt_bike.png"), CarType.DIRT_BIKE.scale));
        EntityRendererRegistry.register(ModEntities.YACHT, ctx -> new CarRenderer(ctx, YACHT_LAYER,
                FlugzeugMod.id("textures/entity/yacht.png"), CarType.YACHT.scale));

        KeyBinding.Category category = KeyBinding.Category.create(FlugzeugMod.id("controls"));
        pitchDownKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.flugzeugmod.pitch_down", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, category));
        hornKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.flugzeugmod.horn", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, category));
        dayLengthKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.flugzeugmod.daylength", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_O, category));
        cityHudKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.flugzeugmod.city_hud", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_U, category));
        radioKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.flugzeugmod.radio", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, category));

        // ---- Farblicht-Engine ----
        colorLightKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.flugzeugmod.color_light", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, category));
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(ColorLightEngine::render);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ColorLightEngine.tick(client);
            while (colorLightKey.wasPressed()) {
                ColorLightEngine.enabled = !ColorLightEngine.enabled;
                if (client.player != null) {
                    client.player.sendMessage(Text.translatable(ColorLightEngine.enabled
                            ? "message.flugzeugmod.color_light_on" : "message.flugzeugmod.color_light_off"), true);
                }
            }
        });

        // ---- Radio ----
        HudElementRegistry.addLast(FlugzeugMod.id("radio"), RadioControl::renderHud);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> RadioControl.onDisconnect());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            DeckWalking.tick(client); // auf der Yacht herumlaufen
            RadioControl.tick(client);
            while (radioKey.wasPressed()) {
                if (client.player == null || client.currentScreen != null) continue;
                if (RadioControl.inVehicle(client)) {
                    client.setScreen(new RadioScreen());
                } else {
                    client.player.sendMessage(Text.translatable("radio.flugzeugmod.only_vehicle"), true);
                }
            }
        });

        // ---- Stadt-HUD: Minikarte, Balken, Waffenanzeige ----
        HudElementRegistry.addLast(FlugzeugMod.id("city_hud"), CityHud::render);
        // Normale Leben-/Rüstungs-/Hunger-/Luftanzeige ausblenden, solange das Stadt-HUD an ist
        for (Identifier vanilla : new Identifier[]{VanillaHudElements.HEALTH_BAR, VanillaHudElements.ARMOR_BAR,
                VanillaHudElements.FOOD_BAR, VanillaHudElements.AIR_BAR}) {
            HudElementRegistry.replaceElement(vanilla, original -> (context, tickCounter) -> {
                if (!CityHud.enabled) original.render(context, tickCounter);
            });
        }
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            CityHud.tick(client);
            while (cityHudKey.wasPressed()) {
                CityHud.enabled = !CityHud.enabled;
                if (client.player != null) {
                    client.player.sendMessage(Text.translatable(CityHud.enabled
                            ? "message.flugzeugmod.city_hud_on" : "message.flugzeugmod.city_hud_off"), true);
                }
            }
        });

        // ---- Tageslänge ----
        ClientPlayNetworking.registerGlobalReceiver(DayLengthPayload.ID, (payload, context) ->
                CLIENT_CLOCK.set(payload.dayMinutes(), payload.nightMinutes()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> CLIENT_CLOCK.reset());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.world != null) {
                long now = client.world.getTimeOfDay();
                long target = CLIENT_CLOCK.adjust(now);
                if (target != now) client.world.getLevelProperties().setTimeOfDay(target);
            }
            while (dayLengthKey.wasPressed()) {
                if (client.player != null && client.currentScreen == null) {
                    client.setScreen(new DayLengthScreen(CLIENT_CLOCK.dayMinutes(), CLIENT_CLOCK.nightMinutes()));
                }
            }
        });

        PlaneEntity.clientPacketSender = payload -> {
            if (ClientPlayNetworking.canSend(payload.getId())) {
                ClientPlayNetworking.send(payload);
            }
        };

        ClientEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof PlaneEntity plane) {
                MinecraftClient.getInstance().getSoundManager().play(new PlaneEngineSound(plane));
            } else if (entity instanceof CarEntity car) {
                MinecraftClient.getInstance().getSoundManager().play(new CarEngineSound(car));
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
        HudElementRegistry.addLast(FlugzeugMod.id("plane_hud"), PlaneHud::render);
        HudElementRegistry.addLast(FlugzeugMod.id("car_hud"), CarHud::render);

        // Tooltip der Flugzeug-Items (Item#appendTooltip ist seit 1.21.5 veraltet)
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            if (stack.getItem() instanceof PlaneItem planeItem) {
                PlaneType planeType = planeItem.getPlaneType();
                lines.add(Text.translatable("tooltip.flugzeugmod.speed", Math.round(planeType.maxSpeed * 72)).formatted(Formatting.GRAY));
                lines.add(Text.translatable("tooltip.flugzeugmod.seats", planeType.seatCount()).formatted(Formatting.GRAY));
                lines.add(Text.translatable("tooltip.flugzeugmod.place").formatted(Formatting.DARK_GRAY));
            } else if (stack.isOf(ModBlocks.LED_SCREEN_ITEM)) {
                lines.add(Text.translatable("tooltip.flugzeugmod.led_size").formatted(Formatting.GRAY));
                lines.add(Text.translatable("tooltip.flugzeugmod.led_use").formatted(Formatting.DARK_GRAY));
            } else if (ModBlocks.LED_STRIP_ITEMS.containsValue(stack.getItem())) {
                lines.add(Text.translatable("tooltip.flugzeugmod.led_strip_use").formatted(Formatting.DARK_GRAY));
            } else if (stack.getItem() instanceof CarItem carItem) {
                CarType carType = carItem.getCarType();
                lines.add(Text.translatable("tooltip.flugzeugmod.speed", Math.round(carType.maxSpeed * 72)).formatted(Formatting.GRAY));
                lines.add(Text.translatable("tooltip.flugzeugmod.seats", carType.seatCount()).formatted(Formatting.GRAY));
                lines.add(Text.translatable("tooltip.flugzeugmod.place").formatted(Formatting.DARK_GRAY));
            }
        });
    }

    private void onClientTick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player != null && player.getVehicle() instanceof CarEntity car && car.getControllingPassenger() == player) {
            tickCar(car, player);
            return;
        }
        while (hornKey.wasPressed()) {
            // Tastendruck außerhalb eines Autos verwerfen
        }
        if (player == null || !(player.getVehicle() instanceof PlaneEntity plane) || plane.getControllingPassenger() != player) {
            lastSentThrottle = -1f;
            return;
        }

        // Steuerung: W/S = Schub, A/D = lenken, Leertaste = Nase hoch, V = Nase runter
        PlayerInput input = player.input.playerInput;
        plane.inputThrottle = input.forward() ? 1f : input.backward() ? -1f : 0f;
        plane.inputTurn = input.right() ? 1f : input.left() ? -1f : 0f;
        plane.inputPitch = input.jump() ? -1f : pitchDownKey.isPressed() ? 1f : 0f;

        // Schub an den Server melden (für den Treibstoffverbrauch)
        float throttle = plane.getDisplayThrottle();
        if (Math.abs(throttle - lastSentThrottle) > 0.01f || ++resendTimer >= 20) {
            PlaneEntity.clientPacketSender.accept(new ControlPayload(throttle));
            lastSentThrottle = throttle;
            resendTimer = 0;
        }

        // Warnton bei Strömungsabriss
        if (plane.isStalling()) {
            if (stallBeepTimer-- <= 0) {
                client.getSoundManager().play(PositionedSoundInstance.master(ModSounds.STALL_WARNING, 1.6f, 0.5f));
                stallBeepTimer = 10;
            }
        } else {
            stallBeepTimer = 0;
        }
    }

    private void tickCar(CarEntity car, ClientPlayerEntity player) {
        // Steuerung: W = Gas, S = Bremse/Rückwärts, A/D = Lenken, H = Hupe
        PlayerInput input = player.input.playerInput;
        car.inputPedal = input.forward() ? 1f : input.backward() ? -1f : 0f;
        car.inputSteer = input.right() ? 1f : input.left() ? -1f : 0f;

        while (hornKey.wasPressed()) {
            PlaneEntity.clientPacketSender.accept(HornPayload.INSTANCE);
        }

        float pedal = car.getPedal();
        if (Math.abs(pedal - lastSentThrottle) > 0.01f || ++resendTimer >= 20) {
            PlaneEntity.clientPacketSender.accept(new ControlPayload(pedal));
            lastSentThrottle = pedal;
            resendTimer = 0;
        }
    }
}
