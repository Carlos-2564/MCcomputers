package dev.mcterm.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * A monitor. It is useless on its own: on its first tick it looks for an assembled PC case nearby
 * and binds to it, and shift-right-click rebinds it to the nearest assembled computer (or unbinds it
 * when it already points at that one). Without a live link it shows no-signal bars instead of a
 * desktop.
 */
public class MonitorBlock extends HorizontalDirectionalBlock implements EntityBlock {
    /** How far a monitor looks for the computer it should drive. */
    public static final int LINK_RADIUS = 16;

    /**
     * True while this block is a free standing single monitor: its model then carries a neck and a
     * foot. As soon as it becomes a tile of a multi block wall the bare panel model is used instead,
     * so a 2x3 screen does not grow three stands along its bottom row.
     */
    public static final BooleanProperty STAND = BooleanProperty.create("stand");

    public MonitorBlock(Properties properties) {
        super(properties);
    }

    /** The panel faces the player who placed it, so the screen is never on the far side. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(STAND, true);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STAND);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MonitorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                           BlockEntityType<T> type) {
        if (level.isClientSide()) {
            return null;
        }
        return (tickLevel, pos, tickState, entity) -> {
            if (entity instanceof MonitorBlockEntity monitor) {
                monitor.serverTick(tickLevel, pos);
            }
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown()) {
            // Plain right click opens the panel, but only when this monitor is actually driving a
            // live computer - that is what makes wiring power worth doing.
            if (level.isClientSide()) {
                dev.mcterm.client.MonitorControlScreen.openAt(net.minecraft.client.Minecraft.getInstance(), pos);
            }
            return InteractionResult.SUCCESS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof MonitorBlockEntity monitor)) {
            return InteractionResult.PASS;
        }
        PcCaseBlockEntity computer = PcCaseBlock.findNearestComputer(level, pos, LINK_RADIUS);
        if (computer == null || !computer.assembled()) {
            player.sendSystemMessage(Component.translatable("message.mccomputer.no_computer_nearby"));
            return InteractionResult.SUCCESS;
        }
        if (monitor.computerPos().equals(computer.getBlockPos())) {
            monitor.unbind();
            player.sendSystemMessage(Component.translatable("message.mccomputer.monitor_unbound"));
        } else {
            monitor.bindTo(computer.getBlockPos(), computer.computerName());
            player.sendSystemMessage(Component.translatable("message.mccomputer.monitor_bound",
                    computer.computerName()));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        // Holding something while sneaking still rebinds; otherwise let the item do its thing.
        if (player.isShiftKeyDown() && stack.isEmpty()) {
            return this.useWithoutItem(state, level, pos, player, hit);
        }
        return InteractionResult.PASS;
    }
}
