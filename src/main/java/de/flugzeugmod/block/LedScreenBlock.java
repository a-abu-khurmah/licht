package de.flugzeugmod.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;
import org.jetbrains.annotations.Nullable;

/**
 * LED-Werbetafel aus 4 × 2 Blöcken.
 * <p>
 * Jeder Block kennt seine Position im Bildschirm (px = Spalte von links, py = Zeile von unten) und
 * zeigt den passenden Ausschnitt einer animierten Textur. Weil alle animierten Texturen in Minecraft
 * gleichzeitig laufen, ergeben die 8 Blöcke zusammen ein großes, flüssiges Video.
 * Die Werbespots selbst sind ganz normale animierte Block-Texturen (PNG + .mcmeta).
 */
public class LedScreenBlock extends Block {
    public static final MapCodec<LedScreenBlock> CODEC = createCodec(LedScreenBlock::new);

    public static final int WIDTH = 4;
    public static final int HEIGHT = 2;
    /** Anzahl der Programme. Kanal-Wert CHANNELS bedeutet "aus". */
    public static final int CHANNELS = 3;
    public static final int OFF = CHANNELS;

    public static final IntProperty PART_X = IntProperty.of("px", 0, WIDTH - 1);
    public static final IntProperty PART_Y = IntProperty.of("py", 0, HEIGHT - 1);
    public static final IntProperty CHANNEL = IntProperty.of("channel", 0, CHANNELS);

    public LedScreenBlock(Settings settings) {
        super(settings);
        setDefaultState(getDefaultState()
                .with(Properties.HORIZONTAL_FACING, Direction.NORTH)
                .with(PART_X, 0)
                .with(PART_Y, 0)
                .with(CHANNEL, 0));
    }

    @Override
    protected MapCodec<? extends Block> getCodec() {
        return CODEC;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(Properties.HORIZONTAL_FACING, PART_X, PART_Y, CHANNEL);
    }

    /** Richtung "nach rechts", wenn man vor dem Bildschirm steht und ihn anschaut. */
    private static Direction right(Direction facing) {
        return facing.rotateYCounterclockwise();
    }

    private static BlockPos partPos(BlockPos origin, Direction facing, int x, int y) {
        return origin.offset(right(facing), x).up(y);
    }

    /** Linke untere Ecke des Bildschirms, zu dem dieser Block gehört. */
    public static BlockPos origin(BlockState state, BlockPos pos) {
        return originOf(state, pos);
    }

    /** Richtung "nach rechts" (für Bildschirmmitte usw.). */
    public static Direction rightOf(Direction facing) {
        return right(facing);
    }

    private static BlockPos originOf(BlockState state, BlockPos pos) {
        Direction facing = state.get(Properties.HORIZONTAL_FACING);
        return pos.offset(right(facing), -state.get(PART_X)).down(state.get(PART_Y));
    }

    // ------------------------------------------------------------------
    //  Platzieren: Der angeklickte Platz ist die linke untere Ecke
    // ------------------------------------------------------------------

    @Override
    public @Nullable BlockState getPlacementState(ItemPlacementContext ctx) {
        Direction facing = ctx.getHorizontalPlayerFacing().getOpposite(); // Bildschirm schaut zum Spieler
        BlockPos origin = ctx.getBlockPos();
        World world = ctx.getWorld();
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                BlockPos p = partPos(origin, facing, x, y);
                if (world.isOutOfHeightLimit(p) || !world.getBlockState(p).canReplace(ctx)) {
                    if (ctx.getPlayer() != null && world.isClient()) {
                        ctx.getPlayer().sendMessage(Text.translatable("message.flugzeugmod.led_no_space").formatted(Formatting.RED), true);
                    }
                    return null;
                }
            }
        }
        return getDefaultState().with(Properties.HORIZONTAL_FACING, facing);
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack itemStack) {
        super.onPlaced(world, pos, state, placer, itemStack);
        if (world.isClient()) return;
        Direction facing = state.get(Properties.HORIZONTAL_FACING);
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                if (x == 0 && y == 0) continue;
                world.setBlockState(partPos(pos, facing, x, y), state.with(PART_X, x).with(PART_Y, y), Block.NOTIFY_ALL);
            }
        }
    }

    // ------------------------------------------------------------------
    //  Zusammenhalt: Fehlt ein Nachbarteil, verschwindet der ganze Bildschirm
    // ------------------------------------------------------------------

    @Override
    protected BlockState getStateForNeighborUpdate(BlockState state, WorldView world, ScheduledTickView tickView,
                                                   BlockPos pos, Direction direction, BlockPos neighborPos,
                                                   BlockState neighborState, Random random) {
        Direction facing = state.get(Properties.HORIZONTAL_FACING);
        Direction right = right(facing);
        int x = state.get(PART_X);
        int y = state.get(PART_Y);

        int expectX = x;
        int expectY = y;
        boolean partner = false;
        if (direction == right && x < WIDTH - 1) {
            expectX = x + 1;
            partner = true;
        } else if (direction == right.getOpposite() && x > 0) {
            expectX = x - 1;
            partner = true;
        } else if (direction == Direction.UP && y < HEIGHT - 1) {
            expectY = y + 1;
            partner = true;
        } else if (direction == Direction.DOWN && y > 0) {
            expectY = y - 1;
            partner = true;
        }

        if (partner && !(neighborState.isOf(this)
                && neighborState.get(Properties.HORIZONTAL_FACING) == facing
                && neighborState.get(PART_X) == expectX
                && neighborState.get(PART_Y) == expectY)) {
            return Blocks.AIR.getDefaultState();
        }
        return super.getStateForNeighborUpdate(state, world, tickView, pos, direction, neighborPos, neighborState, random);
    }

    // ------------------------------------------------------------------
    //  Rechtsklick: Kanal wechseln
    // ------------------------------------------------------------------

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (!world.isClient()) {
            int next = (state.get(CHANNEL) + 1) % (CHANNELS + 1);
            BlockPos origin = originOf(state, pos);
            Direction facing = state.get(Properties.HORIZONTAL_FACING);
            for (int y = 0; y < HEIGHT; y++) {
                for (int x = 0; x < WIDTH; x++) {
                    BlockPos p = partPos(origin, facing, x, y);
                    BlockState part = world.getBlockState(p);
                    if (part.isOf(this)) {
                        world.setBlockState(p, part.with(CHANNEL, next), Block.NOTIFY_ALL);
                    }
                }
            }
            world.playSound(null, pos, SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON, SoundCategory.BLOCKS, 0.6f, 1.4f);
            player.sendMessage(Text.translatable("message.flugzeugmod.led_channel_" + next).formatted(Formatting.AQUA), true);
        }
        return ActionResult.SUCCESS;
    }
}
