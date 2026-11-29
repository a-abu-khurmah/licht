package de.flugzeugmod.entity;

import de.flugzeugmod.FlugzeugMod;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;

import java.util.EnumMap;
import java.util.Map;

public final class ModEntities {
    private static final Map<PlaneType, EntityType<PlaneEntity>> TYPES = new EnumMap<>(PlaneType.class);

    public static final EntityType<PlaneEntity> PROPELLER_PLANE = register(PlaneType.PROPELLER);
    public static final EntityType<PlaneEntity> JET = register(PlaneType.JET);
    public static final EntityType<PlaneEntity> TRANSPORT_PLANE = register(PlaneType.TRANSPORT);

    private static final Map<CarType, EntityType<CarEntity>> CAR_TYPES = new EnumMap<>(CarType.class);
    public static final EntityType<CarEntity> SPORTS_CAR = registerCar(CarType.SPORTS);
    public static final EntityType<CarEntity> OFFROAD_CAR = registerCar(CarType.OFFROAD);
    public static final EntityType<CarEntity> DIRT_BIKE = registerCar(CarType.DIRT_BIKE);
    public static final EntityType<CarEntity> YACHT = registerCar(CarType.YACHT);

    private ModEntities() {
    }

    private static EntityType<PlaneEntity> register(PlaneType planeType) {
        RegistryKey<EntityType<?>> key = RegistryKey.of(RegistryKeys.ENTITY_TYPE, FlugzeugMod.id(planeType.id));
        EntityType<PlaneEntity> type = EntityType.Builder
                .<PlaneEntity>create((entityType, world) -> new PlaneEntity(entityType, world, planeType), SpawnGroup.MISC)
                .dimensions(planeType.width, planeType.height)
                .maxTrackingRange(10)
                .trackingTickInterval(1)
                .build(key);
        Registry.register(Registries.ENTITY_TYPE, key, type);
        TYPES.put(planeType, type);
        return type;
    }

    private static EntityType<CarEntity> registerCar(CarType carType) {
        RegistryKey<EntityType<?>> key = RegistryKey.of(RegistryKeys.ENTITY_TYPE, FlugzeugMod.id(carType.id));
        EntityType<CarEntity> type = EntityType.Builder
                .<CarEntity>create((entityType, world) -> new CarEntity(entityType, world, carType), SpawnGroup.MISC)
                .dimensions(carType.width, carType.height)
                .maxTrackingRange(10)
                .trackingTickInterval(1)
                .build(key);
        Registry.register(Registries.ENTITY_TYPE, key, type);
        CAR_TYPES.put(carType, type);
        return type;
    }

    public static EntityType<CarEntity> getCar(CarType carType) {
        return CAR_TYPES.get(carType);
    }

    public static EntityType<PlaneEntity> get(PlaneType planeType) {
        return TYPES.get(planeType);
    }

    public static void init() {
    }
}
