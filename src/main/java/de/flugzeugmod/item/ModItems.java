package de.flugzeugmod.item;

import de.flugzeugmod.FlugzeugMod;
import de.flugzeugmod.block.ModBlocks;
import de.flugzeugmod.entity.CarType;
import de.flugzeugmod.entity.PlaneType;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;

import java.util.function.Function;

public final class ModItems {
    public static final Item PROPELLER_PLANE = register("propeller_plane",
            settings -> new PlaneItem(PlaneType.PROPELLER, settings), new Item.Settings().maxCount(1));
    public static final Item JET = register("jet",
            settings -> new PlaneItem(PlaneType.JET, settings), new Item.Settings().maxCount(1));
    public static final Item TRANSPORT_PLANE = register("transport_plane",
            settings -> new PlaneItem(PlaneType.TRANSPORT, settings), new Item.Settings().maxCount(1));
    public static final Item SPORTS_CAR = register("sports_car",
            settings -> new CarItem(CarType.SPORTS, settings), new Item.Settings().maxCount(1));
    public static final Item OFFROAD_CAR = register("offroad_car",
            settings -> new CarItem(CarType.OFFROAD, settings), new Item.Settings().maxCount(1));
    public static final Item DIRT_BIKE = register("dirt_bike",
            settings -> new CarItem(CarType.DIRT_BIKE, settings), new Item.Settings().maxCount(1));
    public static final Item YACHT = register("yacht",
            settings -> new CarItem(CarType.YACHT, settings), new Item.Settings().maxCount(1));
    public static final Item TIRE = register("tire", Item::new, new Item.Settings().maxCount(16));
    public static final Item ENGINE = register("engine", Item::new, new Item.Settings().maxCount(16));
    public static final Item FUEL_CANISTER = register("fuel_canister", Item::new, new Item.Settings().maxCount(16));

    public static final ItemGroup GROUP = Registry.register(Registries.ITEM_GROUP, FlugzeugMod.id("planes"),
            FabricItemGroup.builder()
                    .icon(() -> new ItemStack(PROPELLER_PLANE))
                    .displayName(Text.translatable("itemGroup.flugzeugmod.planes"))
                    .entries((context, entries) -> {
                        entries.add(PROPELLER_PLANE);
                        entries.add(JET);
                        entries.add(TRANSPORT_PLANE);
                        entries.add(SPORTS_CAR);
                        entries.add(OFFROAD_CAR);
                        entries.add(DIRT_BIKE);
                        entries.add(YACHT);
                        entries.add(ENGINE);
                        entries.add(TIRE);
                        entries.add(ModBlocks.LED_SCREEN_ITEM);
                        ModBlocks.LED_STRIP_ITEMS.values().forEach(entries::add);
                        entries.add(FUEL_CANISTER);
                    })
                    .build());

    private ModItems() {
    }

    /** Seit 1.21.2 braucht jedes Item seinen Registry-Schlüssel schon in den Settings. */
    private static Item register(String name, Function<Item.Settings, Item> factory, Item.Settings settings) {
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, FlugzeugMod.id(name));
        Item item = factory.apply(settings.registryKey(key));
        return Registry.register(Registries.ITEM, key, item);
    }

    public static Item forPlane(PlaneType type) {
        return switch (type) {
            case PROPELLER -> PROPELLER_PLANE;
            case JET -> JET;
            case TRANSPORT -> TRANSPORT_PLANE;
        };
    }

    public static Item forCar(CarType type) {
        return switch (type) {
            case SPORTS -> SPORTS_CAR;
            case OFFROAD -> OFFROAD_CAR;
            case DIRT_BIKE -> DIRT_BIKE;
            case YACHT -> YACHT;
        };
    }

    /** Wie viel Treibstoff ein Item gibt (0 = kein Treibstoff). */
    public static int fuelValue(ItemStack stack) {
        if (stack.isOf(FUEL_CANISTER)) return 4000;
        if (stack.isOf(Items.COAL_BLOCK)) return 4500;
        if (stack.isOf(Items.BLAZE_ROD)) return 1000;
        if (stack.isOf(Items.COAL) || stack.isOf(Items.CHARCOAL)) return 500;
        return 0;
    }

    public static void init() {
    }
}
