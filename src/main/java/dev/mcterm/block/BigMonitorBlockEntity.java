package dev.mcterm.block;

import dev.mcterm.registry.McRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One of the nine cells of a 3x3 big monitor.
 *
 * <p>The group is not derived from the world like a normal monitor wall: it is stamped once when the
 * item is placed, so every cell knows its own column/row and the position of the master cell. Only
 * the master (the lower left cell seen from the front) talks to the computer; the other eight copy
 * its signal every second, which is enough for them to draw their slice of the picture.
 */
public class BigMonitorBlockEntity extends MonitorBlockEntity {
    /** Cells across. */
    public static final int WIDTH = BigMonitorBlock.WIDTH;
    /** Cells up. */
    public static final int HEIGHT = BigMonitorBlock.HEIGHT;

    /** Lower left cell of the group, or {@link BlockPos#ZERO} while this block is not configured. */
    private BlockPos masterPos = BlockPos.ZERO;

    public BigMonitorBlockEntity(BlockPos pos, BlockState state) {
        super(McRegistry.BIG_MONITOR_BE, pos, state);
    }

    /** Stamps this cell as a member of the group whose master is {@code masterPos}. */
    public void configure(int col, int row, BlockPos masterPos) {
        this.masterPos = masterPos.immutable();
        this.setGroup(WIDTH, HEIGHT, col, row);
        this.setChanged();
        this.syncToClient();
    }

    public BlockPos masterAnchor() {
        return this.masterPos;
    }

    public boolean isMaster() {
        return this.masterPos.equals(this.worldPosition);
    }

    public boolean configured() {
        return !this.masterPos.equals(BlockPos.ZERO);
    }

    /**
     * A 3x3 screen has a fixed shape: the group comes from {@link #configure(int, int, BlockPos)} at placement time.
     * Letting the inherited wall scan run would see a single cell and reset every tile to "1x1, full picture".
     */
    @Override
    protected void refreshGroup(Level level, BlockPos pos) {
    }

    @Override
    public void serverTick(Level level, BlockPos pos) {
        if (this.isMaster()) {
            if (!this.groupIntact(level)) {
                this.clearGroup(level);
                return;
            }
            // The master is the only cell that talks to the computer: auto bind and re-validate.
            super.serverTick(level, pos);
            return;
        }
        if (!this.validateDue()) {
            return;
        }
        if (level.getBlockEntity(this.masterPos) instanceof BigMonitorBlockEntity master && master.isMaster()) {
            this.copyLinkState(master.signal(), master.computerName());
        } else {
            // The master vanished (broken, exploded, /setblock): the rest of the screen goes with it.
            this.clearGroup(level);
        }
    }

    /** True when all nine cells are still there and still point at this master. */
    private boolean groupIntact(Level level) {
        BlockState state = this.getBlockState();
        if (!(state.getBlock() instanceof BigMonitorBlock)) {
            return false;
        }
        for (BlockPos cell : BigMonitorBlock.cells(this.masterPos, state.getValue(BigMonitorBlock.FACING))) {
            if (!(level.getBlockEntity(cell) instanceof BigMonitorBlockEntity other)
                    || !other.masterPos.equals(this.masterPos)) {
                return false;
            }
        }
        return true;
    }

    /** Removes the whole screen without drops. The block that triggered the break drops the item. */
    public void clearGroup(Level level) {
        if (level.isClientSide()) {
            return;
        }
        BlockState state = this.getBlockState();
        if (state.getBlock() instanceof BigMonitorBlock && this.configured()) {
            for (BlockPos cell : BigMonitorBlock.cells(this.masterPos, state.getValue(BigMonitorBlock.FACING))) {
                if (!cell.equals(this.worldPosition)) {
                    level.removeBlock(cell, false);
                }
            }
        }
        level.removeBlock(this.worldPosition, false);
    }

    @Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("big_master", this.masterPos.asLong());
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput input) {
        super.loadAdditional(input);
        this.masterPos = BlockPos.of(input.getLongOr("big_master", 0L));
    }
}
