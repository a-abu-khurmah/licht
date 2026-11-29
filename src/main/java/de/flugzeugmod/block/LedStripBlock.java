package de.flugzeugmod.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * LED-Streifen: 1 Pixel dünn, klebt an Boden, Decke oder Wand und leuchtet hell.
 * <p>
 * FACING = Richtung, in die der Streifen zeigt (die angeklickte Seite).
 * ROTATED = Streifen um 90° gedreht (an Wänden: waagrecht statt senkrecht).
 * Rechtsklick: an/aus · Schleichen + Rechtsklick: drehen.
 */
public class LedStripBlock extends Block {
    public static final MapCodec<LedStripBlock> CODEC = createCodec(LedStripBlock::new);
    public static final BooleanProperty ROTATED = BooleanProperty.of("rotated");

    /** Umrisse: [nicht gedreht, gedreht] pro Richtung. */
    private static final Map<Direction, VoxelShape[]> SHAPES = new EnumMap<>(Direction.class);

    static {
        SHAPES.put(Direction.UP, new VoxelShape[]{
                createCuboidShape(6, 0, 0, 10, 1, 16), createCuboidShape(0, 0, 6, 16, 1, 10)});
        SHAPES.put(Direction.DOWN, new VoxelShape[]{
                createCuboidShape(6, 15, 0, 10, 16, 16), createCuboidShape(0, 15, 6, 16, 16, 10)});
        SHAPES.put(Direction.NORTH, new VoxelShape[]{
                createCuboidShape(6, 0, 15, 10, 16, 16), createCuboidShape(0, 6, 15, 16, 10, 16)});
        SHAPES.put(Direction.SOUTH, new VoxelShape[]{
                createCuboidShape(6, 0, 0, 10, 16, 1), createCuboidShape(0, 6, 0, 16, 10, 1)});
        SHAPES.put(Direction.EAST, new VoxelShape[]{
                createCuboidShape(0, 0, 6, 1, 16, 10), createCuboidShape(0, 6, 0, 1, 10, 16)});
        SHAPES.put(Direction.WEST, new VoxelShape[]{
                createCuboidShape(15, 0, 6, 16, 16, 10), createCuboidShape(15, 6, 0, 16, 10, 16)});
    }

    public LedStripBlock(Settings settings) {
        super(settings);
        setDefaultState(getDefaultState()
                .with(Properties.FACING, Direction.UP)
                .with(ROTATED, false)
                .with(Properties.LIT, true));
    }

    @Override
    protected MapCodec<? extends Block> getCodec() {
        return CODEC;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(Properties.FACING, ROTATED, Properties.LIT);
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPES.get(state.get(Properties.FACING))[state.get(ROTATED) ? 1 : 0];
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return VoxelShapes.empty();
    }

    @Override
    public @Nullable BlockState getPlacementState(ItemPlacementContext ctx) {
        Direction side = ctx.getSide();
        // Wände: waagrecht. Boden/Decke: in Blickrichtung des Spielers.
        boolean rotated = side.getAxis().isHorizontal()
                || ctx.getHorizontalPlayerFacing().getAxis() == Direction.Axis.X;
        BlockState state = getDefaultState()
                .with(Properties.FACING, side)
                .with(ROTATED, rotated)
                .with(Properties.LIT, true);
        return state.canPlaceAt(ctx.getWorld(), ctx.getBlockPos()) ? state : null;
    }

    /** Braucht eine feste Fläche dahinter. */
    @Override
    protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        Direction facing = state.get(Properties.FACING);
        BlockPos support = pos.offset(facing.getOpposite());
        return world.getBlockState(support).isSideSolidFullSquare(world, support, facing);
    }

    @Override
    protected BlockState getStateForNeighborUpdate(BlockState state, WorldView world, ScheduledTickView tickView,
                                                   BlockPos pos, Direction direction, BlockPos neighborPos,
                                                   BlockState neighborState, Random random) {
        if (direction == state.get(Properties.FACING).getOpposite() && !state.canPlaceAt(world, pos)) {
            return Blocks.AIR.getDefaultState(); // Untergrund weg -> Streifen fällt ab (droppt sich selbst)
        }
        return super.getStateForNeighborUpdate(state, world, tickView, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (!world.isClient()) {
            BlockState next = player.isSneaking() ? state.cycle(ROTATED) : state.cycle(Properties.LIT);
            world.setBlockState(pos, next, Block.NOTIFY_ALL);
            float pitch = next.get(Properties.LIT) ? 1.6f : 1.0f;
            world.playSound(null, pos, SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON, SoundCategory.BLOCKS, 0.4f, pitch);
        }
        return ActionResult.SUCCESS;
    }
}
