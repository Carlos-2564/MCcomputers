package dev.mcterm.block;

import dev.mcterm.power.PowerFeedback;
import dev.mcterm.power.PowerGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Wall socket: the point where a computer actually draws power. An assembled case within
 * {@link PowerGrid#OUTLET_RANGE} blocks of a live socket runs; otherwise it has no power at all.
 *
 * <p>The socket itself has no state: whether it is live is derived from the generators around it,
 * so a generator that runs out of fuel instantly turns every socket off (no stale cached state).
 */
public class PowerOutletBlock extends HorizontalDirectionalBlock {
    /** Plate bolted to the wall face: 12x12 pixels, two pixels thick. */
    private static final double PLATE_MIN = 2.0D;
    private static final double PLATE_MAX = 14.0D;
    private static final double THICKNESS = 2.0D;

    private static final VoxelShape SHAPE_SOUTH = Block.box(
            PLATE_MIN, PLATE_MIN, 16.0D - THICKNESS, PLATE_MAX, PLATE_MAX, 16.0D);
    private static final VoxelShape SHAPE_NORTH = Block.box(
            PLATE_MIN, PLATE_MIN, 0.0D, PLATE_MAX, PLATE_MAX, THICKNESS);
    private static final VoxelShape SHAPE_WEST = Block.box(
            0.0D, PLATE_MIN, PLATE_MIN, THICKNESS, PLATE_MAX, PLATE_MAX);
    private static final VoxelShape SHAPE_EAST = Block.box(
            16.0D - THICKNESS, PLATE_MIN, PLATE_MIN, 16.0D, PLATE_MAX, PLATE_MAX);

    public PowerOutletBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    private static VoxelShape shapeFor(Direction facing) {
        return switch (facing) {
            case SOUTH -> SHAPE_SOUTH;
            case WEST -> SHAPE_WEST;
            case EAST -> SHAPE_EAST;
            default -> SHAPE_NORTH;
        };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeFor(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
            CollisionContext context) {
        return shapeFor(state.getValue(FACING));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        boolean energised = PowerGrid.outletEnergised(level, pos);
        PowerFeedback.actionBar(player, Component.translatable(
                energised ? "message.mccomputer.outlet_live" : "message.mccomputer.outlet_off"));
        return InteractionResult.SUCCESS;
    }
}
