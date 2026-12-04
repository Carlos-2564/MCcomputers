package dev.mcterm.block;

import dev.mcterm.registry.McRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * A 3x3 big monitor. One item places nine blocks, so the screen is exactly as wide and tall as the
 * player asked for and cannot be half built: the whole grid is stamped in one go, and breaking any
 * one cell takes the whole screen down and returns a single monitor.
 *
 * <p>The grid is deliberately {@code 3 (width) x 3 (height)} in world space, up and to the right of
 * the lower left cell, so every cell can work out its own column and row from the master position and
 * its own facing.
 */
public class BigMonitorBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final int WIDTH = 3;
    public static final int HEIGHT = 3;
    public static final int LINK_RADIUS = MonitorBlock.LINK_RADIUS;

    public BigMonitorBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BigMonitorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                           BlockEntityType<T> type) {
        if (level.isClientSide()) {
            return null;
        }
        return (tickLevel, pos, tickState, entity) -> {
            if (entity instanceof BigMonitorBlockEntity monitor) {
                monitor.serverTick(tickLevel, pos);
            }
        };
    }

    // ------------------------------------------------------------------ grid

    /** All nine cells of the screen whose master (lower left) is {@code master}. */
    public static List<BlockPos> cells(BlockPos master, net.minecraft.core.Direction facing) {
        net.minecraft.core.Direction right = facing.getCounterClockWise();
        List<BlockPos> out = new ArrayList<>(WIDTH * HEIGHT);
        for (int row = 0; row < HEIGHT; row++) {
            for (int col = 0; col < WIDTH; col++) {
                out.add(master.relative(right, col).above(row));
            }
        }
        return out;
    }

    /** The cell the item is clicked on becomes the middle of the bottom row. */
    public static BlockPos masterFor(BlockPos pos, net.minecraft.core.Direction facing) {
        return pos.relative(facing.getCounterClockWise(), -(WIDTH / 2));
    }

    /** True when all nine cells are free to be replaced by this screen. */
    public static boolean canPlaceGroup(Level level, BlockPos master, net.minecraft.core.Direction facing) {
        return canPlaceGroup(level, master, facing, null);
    }

    /**
     * True when the eight cells around {@code alreadyPlaced} are free.
     *
     * <p>{@code alreadyPlaced} is the cell the player just clicked: by the time {@code setPlacedBy}
     * runs it holds this very block, so it must not be tested for "can be replaced" - doing that
     * made every placement fail and the screen vanish the instant it appeared.
     */
    public static boolean canPlaceGroup(Level level, BlockPos master, net.minecraft.core.Direction facing,
                                        @Nullable BlockPos alreadyPlaced) {
        for (BlockPos cell : cells(master, facing)) {
            if (cell.equals(alreadyPlaced)) {
                continue;
            }
            if (!level.getBlockState(cell).canBeReplaced()) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------- placement

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
                            ItemStack stack) {
        if (level.isClientSide()) {
            return;
        }
        net.minecraft.core.Direction facing = state.getValue(FACING);
        BlockPos master = masterFor(pos, facing);
        if (!canPlaceGroup(level, master, facing, pos)) {
            // Not enough room for 3x3: do not leave a lone tile behind, hand the item back.
            for (BlockPos cell : cells(master, facing)) {
                if (!cell.equals(pos) && !level.getBlockState(cell).canBeReplaced()) {
                    dev.mcterm.McComputerMod.LOGGER.info(
                            "[mccomputer] 3x3 monitor does not fit: {} is {} (master {})",
                            cell, level.getBlockState(cell), master);
                }
            }
            level.removeBlock(pos, false);
            if (placer instanceof Player player && !player.getAbilities().instabuild) {
                Block.popResource(level, pos, new ItemStack(McRegistry.BIG_MONITOR_ITEM));
            }
            return;
        }
        List<BlockPos> cells = cells(master, facing);
        for (BlockPos cell : cells) {
            if (!cell.equals(pos)) {
                level.setBlock(cell, state, 3);
            }
        }
        for (int i = 0; i < cells.size(); i++) {
            if (level.getBlockEntity(cells.get(i)) instanceof BigMonitorBlockEntity cell) {
                cell.configure(i % WIDTH, i / WIDTH, master);
            }
        }
        if (placer instanceof net.minecraft.server.level.ServerPlayer player) {
            dev.mcterm.progress.MccAdvancements.award(player,
                    dev.mcterm.progress.MccAdvancements.BIG_SCREEN);
        }
    }

    // ------------------------------------------------------------ destroying

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof BigMonitorBlockEntity cell) {
            if (!player.getAbilities().instabuild) {
                // One item for the whole screen: the loot table of this block is empty on purpose.
                Block.popResource(level, pos, new ItemStack(McRegistry.BIG_MONITOR_ITEM));
            }
            cell.clearGroup(level);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void wasExploded(ServerLevel level, BlockPos pos, Explosion explosion) {
        if (level.getBlockEntity(pos) instanceof BigMonitorBlockEntity cell) {
            cell.clearGroup(level);
        }
        super.wasExploded(level, pos, explosion);
    }

    // -------------------------------------------------------------- linking

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown()) {
            // Plain right click opens the panel when the screen is driving a live computer.
            if (level.isClientSide()) {
                dev.mcterm.client.MonitorControlScreen.openAt(net.minecraft.client.Minecraft.getInstance(), pos);
            }
            return InteractionResult.SUCCESS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof BigMonitorBlockEntity cell)) {
            return InteractionResult.PASS;
        }
        BlockPos anchor = cell.masterAnchor();
        if (!(level.getBlockEntity(anchor) instanceof BigMonitorBlockEntity master)) {
            return InteractionResult.PASS;
        }
        PcCaseBlockEntity computer = PcCaseBlock.findNearestComputer(level, anchor, LINK_RADIUS);
        if (computer == null || !computer.assembled()) {
            player.sendSystemMessage(Component.translatable("message.mccomputer.no_computer_nearby"));
            return InteractionResult.SUCCESS;
        }
        if (master.computerPos().equals(computer.getBlockPos())) {
            master.unbind();
            player.sendSystemMessage(Component.translatable("message.mccomputer.monitor_unbound"));
        } else {
            master.bindTo(computer.getBlockPos(), computer.computerName());
            player.sendSystemMessage(Component.translatable("message.mccomputer.monitor_bound",
                    computer.computerName()));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.isShiftKeyDown() && stack.isEmpty()) {
            return this.useWithoutItem(state, level, pos, player, hit);
        }
        return InteractionResult.PASS;
    }
}
