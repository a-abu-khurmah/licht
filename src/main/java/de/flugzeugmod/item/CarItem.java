package de.flugzeugmod.item;

import de.flugzeugmod.entity.CarEntity;
import de.flugzeugmod.entity.CarType;
import de.flugzeugmod.entity.ModEntities;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;

/** Item, mit dem man ein Auto auf einen Block stellt. */
public class CarItem extends Item {
    private final CarType carType;

    public CarItem(CarType carType, Settings settings) {
        super(settings);
        this.carType = carType;
    }

    public CarType getCarType() {
        return carType;
    }

    /** Boote: auf die Wasseroberfläche zielen (wie beim normalen Boot). */
    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        if (!carType.boat) return super.use(world, user, hand);
        BlockHitResult hit = raycast(world, user, RaycastContext.FluidHandling.ANY);
        if (hit.getType() != HitResult.Type.BLOCK) return ActionResult.PASS;
        if (!world.isClient()) {
            CarEntity boat = new CarEntity(ModEntities.getCar(carType), world, carType);
            boat.refreshPositionAndAngles(hit.getPos().x, hit.getPos().y, hit.getPos().z, user.getYaw(), 0f);
            if (!world.isSpaceEmpty(boat, boat.getBoundingBox().contract(0.1))) {
                user.sendMessage(Text.translatable("message.flugzeugmod.no_space_car").formatted(Formatting.RED), true);
                return ActionResult.FAIL;
            }
            boat.setFuel(carType.maxFuel / 4);
            world.spawnEntity(boat);
            world.emitGameEvent(user, GameEvent.ENTITY_PLACE, boat.getBlockPos());
            user.getStackInHand(hand).decrementUnlessCreative(1, user);
        }
        return ActionResult.SUCCESS;
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        if (carType.boat) return ActionResult.PASS; // Boote werden über use() aufs Wasser gesetzt
        World world = context.getWorld();
        PlayerEntity player = context.getPlayer();
        BlockPos placePos = context.getBlockPos().offset(context.getSide());

        if (!world.isClient()) {
            CarEntity car = new CarEntity(ModEntities.getCar(carType), world, carType);
            float yaw = player != null ? player.getYaw() : 0f;
            car.refreshPositionAndAngles(placePos.getX() + 0.5, placePos.getY(), placePos.getZ() + 0.5, yaw, 0f);
            if (!world.isSpaceEmpty(car, car.getBoundingBox())) {
                if (player != null) {
                    player.sendMessage(Text.translatable("message.flugzeugmod.no_space_car").formatted(Formatting.RED), true);
                }
                return ActionResult.FAIL;
            }
            car.setFuel(carType.maxFuel / 4);
            world.spawnEntity(car);
            world.emitGameEvent(player, GameEvent.ENTITY_PLACE, car.getBlockPos());
            context.getStack().decrementUnlessCreative(1, player);
        }
        return ActionResult.SUCCESS;
    }
}
