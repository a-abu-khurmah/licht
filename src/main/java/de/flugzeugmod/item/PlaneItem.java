package de.flugzeugmod.item;

import de.flugzeugmod.entity.ModEntities;
import de.flugzeugmod.entity.PlaneEntity;
import de.flugzeugmod.entity.PlaneType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;

/** Item, mit dem man ein Flugzeug auf einen Block stellt. (Tooltip: siehe FlugzeugModClient) */
public class PlaneItem extends Item {
    private final PlaneType planeType;

    public PlaneItem(PlaneType planeType, Settings settings) {
        super(settings);
        this.planeType = planeType;
    }

    public PlaneType getPlaneType() {
        return planeType;
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        World world = context.getWorld();
        PlayerEntity player = context.getPlayer();
        BlockPos placePos = context.getBlockPos().offset(context.getSide());

        if (!world.isClient()) {
            PlaneEntity plane = new PlaneEntity(ModEntities.get(planeType), world, planeType);
            float yaw = player != null ? player.getYaw() : 0f;
            plane.refreshPositionAndAngles(placePos.getX() + 0.5, placePos.getY(), placePos.getZ() + 0.5, yaw, 0f);
            if (!world.isSpaceEmpty(plane, plane.getBoundingBox())) {
                if (player != null) {
                    player.sendMessage(Text.translatable("message.flugzeugmod.no_space").formatted(Formatting.RED), true);
                }
                return ActionResult.FAIL;
            }
            plane.setFuel(planeType.maxFuel / 4);
            world.spawnEntity(plane);
            world.emitGameEvent(player, GameEvent.ENTITY_PLACE, plane.getBlockPos());
            context.getStack().decrementUnlessCreative(1, player);
        }
        return ActionResult.SUCCESS;
    }
}
