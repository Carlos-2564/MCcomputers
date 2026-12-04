package dev.mcterm.block;

import dev.mcterm.registry.McRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A monitor block: shows the framebuffer of the computer it is bound to.
 *
 * <p>The link is a block position, not just a name, so a monitor can tell "that computer was broken"
 * from "that computer was never assembled": the server re-validates the link every second and pushes
 * {@link #signal()} to the client, which is what decides between a live picture and the no-signal
 * bars. Nothing on the client has to trust a stale block entity copy.
 */
public class MonitorBlockEntity extends BlockEntity {
    /** No computer linked (or it is gone): show no-signal bars. */
    public static final int SIGNAL_NONE = 0;
    /** Linked to a case that is not fully assembled yet. */
    public static final int SIGNAL_OFFLINE = 1;
    /** Linked to an assembled computer: stream the desktop. */
    public static final int SIGNAL_LIVE = 2;
    /** Bound to an assembled computer that has no power: show the "no power" screen. */
    public static final int SIGNAL_UNPOWERED = 3;

    private static final int VALIDATE_INTERVAL = 20;

    private BlockPos computerPos = BlockPos.ZERO;
    private String computerName = "";
    private int signal = SIGNAL_NONE;
    private int screenWidth = 640;
    private int screenHeight = 360;
    private int ticks;
    private boolean autoBindTried;
    // Screen grouping (cols x rows, and this block's position inside it). Derived from the world
    // layout, computed on the server so the renderer never has to scan neighbouring blocks.
    private int groupCols = 1;
    private int groupRows = 1;
    private int groupCol;
    private int groupRow;

    public MonitorBlockEntity(BlockPos pos, BlockState state) {
        this(McRegistry.MONITOR_BE, pos, state);
    }

    /** Lets a sub class (the 3x3 big monitor) re-use all the link handling with its own type. */
    protected MonitorBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type,
                                 BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public BlockPos computerPos() {
        return this.computerPos;
    }

    public String computerName() {
        return this.computerName;
    }

    public int signal() {
        return this.signal;
    }

    public int groupCols() {
        return this.groupCols;
    }

    public int groupRows() {
        return this.groupRows;
    }

    public int groupCol() {
        return this.groupCol;
    }

    public int groupRow() {
        return this.groupRow;
    }

    /** Applies a freshly computed group; pushes it to the client when it actually changed. */
    public void setGroup(int cols, int rows, int col, int row) {
        if (cols == this.groupCols && rows == this.groupRows && col == this.groupCol && row == this.groupRow) {
            return;
        }
        this.groupCols = cols;
        this.groupRows = rows;
        this.groupCol = col;
        this.groupRow = row;
        this.setChanged();
        this.syncToClient();
    }

    public boolean isLinked() {
        return !this.computerPos.equals(BlockPos.ZERO);
    }

    public int screenWidth() {
        return this.screenWidth;
    }

    public int screenHeight() {
        return this.screenHeight;
    }

    public void setScreenSize(int width, int height) {
        this.screenWidth = width;
        this.screenHeight = height;
        this.setChanged();
    }

    /** Links this monitor to the computer at {@code pos} (server side). */
    public void bindTo(BlockPos pos, String name) {
        this.computerPos = pos.immutable();
        this.computerName = name == null ? "" : name;
        this.autoBindTried = true;
        this.setChanged();
        this.validateLink();
        this.syncToClient();
        if (this.level != null) {
            this.level.blockEntityChanged(this.worldPosition);
        }
    }

    /** Removes the link so the monitor shows no-signal until it is bound again. */
    public void unbind() {
        this.computerPos = BlockPos.ZERO;
        this.computerName = "";
        this.signal = SIGNAL_NONE;
        this.autoBindTried = true;
        this.setChanged();
        this.syncToClient();
        if (this.level != null) {
            this.level.blockEntityChanged(this.worldPosition);
        }
    }

    /** Server tick: link up to a nearby assembled computer on first tick, then re-validate. */
    public void serverTick(Level level, BlockPos pos) {
        if (!this.autoBindTried) {
            this.autoBindTried = true;
            if (!this.isLinked()) {
                PcCaseBlockEntity nearest = PcCaseBlock.findNearestComputer(level, pos, 12);
                if (nearest != null && nearest.assembled()) {
                    this.bindTo(nearest.getBlockPos(), nearest.computerName());
                    return;
                }
            }
        }
        if (!this.validateDue()) {
            return;
        }
        this.validateLink();
        this.refreshGroup(level, pos);
    }

    /** Counts this down; true on every {@value #VALIDATE_INTERVAL}th server tick. */
    protected final boolean validateDue() {
        if (++this.ticks < VALIDATE_INTERVAL) {
            return false;
        }
        this.ticks = 0;
        return true;
    }

    /** Copies the link state of a master block onto this one (used by the slaves of a big screen). */
    protected final void copyLinkState(int signal, String name) {
        boolean changed = signal != this.signal || !name.equals(this.computerName);
        this.signal = signal;
        this.computerName = name;
        if (changed) {
            this.setChanged();
            this.syncToClient();
        }
    }

    /** True while this monitor should be drawn with the model that has the neck and the foot. */
    protected final boolean freeStanding() {
        return this.groupCols == 1 && this.groupRows == 1;
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
    }

    /** Recomputes screen grouping on the server (once per validation tick). */
    protected void refreshGroup(Level level, BlockPos pos) {
        BlockState state = this.getBlockState();
        if (!(state.getBlock() instanceof dev.mcterm.block.MonitorBlock monitor)) {
            return;
        }
        var facing = state.getValue(dev.mcterm.block.MonitorBlock.FACING);
        var group = dev.mcterm.client.MonitorRenderer.findGroup(level, pos, facing);
        this.setGroup(group.cols(), group.rows(), group.col(), group.row());
        // A lone monitor keeps the model with the neck and the foot; every tile of a wall uses the
        // bare panel so the group does not grow a stand per block.
        boolean stand = group.cols() == 1 && group.rows() == 1;
        if (state.getValue(dev.mcterm.block.MonitorBlock.STAND) != stand) {
            level.setBlock(pos, state.setValue(dev.mcterm.block.MonitorBlock.STAND, stand), 2);
        }
        // 2x2 and up counts as a wall: one picture spread over several blocks.
        if (!stand && group.cols() * group.rows() >= 4 && !level.isClientSide()) {
            dev.mcterm.progress.MccAdvancements.awardNear(level,
                    net.minecraft.world.phys.Vec3.atCenterOf(pos), 16.0D,
                    dev.mcterm.progress.MccAdvancements.TILE);
        }
    }

    protected void validateLink() {
        int wanted = SIGNAL_NONE;
        String name = "";
        boolean caseAssembled = false;
        if (!this.computerPos.equals(BlockPos.ZERO) && this.level != null) {
            if (!this.level.isLoaded(this.computerPos)) {
                // The case is in an unloaded chunk: do not downgrade to "no signal", that would make
                // every monitor in the world flicker whenever the far chunk is unloaded.
                return;
            }
            if (this.level.getBlockEntity(this.computerPos) instanceof PcCaseBlockEntity pc) {
                name = pc.computerName();
                caseAssembled = pc.assembled();
                if (!caseAssembled) {
                    wanted = SIGNAL_OFFLINE;
                } else {
                    wanted = pc.powered() ? SIGNAL_LIVE : SIGNAL_UNPOWERED;
                }
            }
        }
        boolean changed = wanted != this.signal || !name.equals(this.computerName);
        if (changed) {
            dev.mcterm.McComputerMod.LOGGER.info(
                    "[mccomputer] monitor {} signal {} -> {} case={} assembled={} server={}",
                    this.worldPosition, this.signal, wanted, this.computerPos, caseAssembled,
                    this.level != null && !this.level.isClientSide());
        }
        this.signal = wanted;
        this.computerName = name;
        if (changed) {
            this.setChanged();
            this.syncToClient();
            if (wanted == SIGNAL_LIVE && this.level != null && !this.level.isClientSide()) {
                // First time this monitor shows a picture: the player standing in front of it earned it.
                dev.mcterm.progress.MccAdvancements.awardNear(this.level,
                        net.minecraft.world.phys.Vec3.atCenterOf(this.worldPosition), 16.0D,
                        dev.mcterm.progress.MccAdvancements.ONLINE);
            }
        }
    }

    protected void syncToClient() {
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        // The update tag is a client-only snapshot: it carries the derived signal so the renderer
        // does not have to re-derive it, but that value is deliberately not written to disk.
        CompoundTag tag = this.saveCustomOnly(registries);
        tag.putInt("signal", this.signal);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("computer_pos", this.computerPos.asLong());
        output.putString("computer_name", this.computerName);

        output.putInt("screen_w", this.screenWidth);
        output.putInt("screen_h", this.screenHeight);
        output.putInt("group_cols", this.groupCols);
        output.putInt("group_rows", this.groupRows);
        output.putInt("group_col", this.groupCol);
        output.putInt("group_row", this.groupRow);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.computerPos = BlockPos.of(input.getLongOr("computer_pos", 0L));
        this.computerName = input.getStringOr("computer_name", "");
        this.signal = input.getIntOr("signal", SIGNAL_NONE);
        this.screenWidth = input.getIntOr("screen_w", 640);
        this.screenHeight = input.getIntOr("screen_h", 360);
        this.groupCols = input.getIntOr("group_cols", 1);
        this.groupRows = input.getIntOr("group_rows", 1);
        this.groupCol = input.getIntOr("group_col", 0);
        this.groupRow = input.getIntOr("group_row", 0);
    }
}
