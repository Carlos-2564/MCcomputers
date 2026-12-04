package dev.mcterm.block;

import dev.mcterm.menu.PcCaseMenu;
import dev.mcterm.power.PowerGrid;
import dev.mcterm.registry.McRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The case of one computer. Holds the five ordered parts and is itself the container behind the
 * assembly GUI, so slot contents are saved, synced and validated without any extra bookkeeping.
 */
public class PcCaseBlockEntity extends BlockEntity implements Container, MenuProvider {
    public static final int SLOT_CPU = 0;
    public static final int SLOT_RAM = 1;
    public static final int SLOT_GPU = 2;
    public static final int SLOT_MOTHERBOARD = 3;
    public static final int SLOT_HDD = 4;
    public static final int SLOTS = 5;

    private final NonNullList<ItemStack> parts = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private String computerName = "";
    private boolean assembled;

    public PcCaseBlockEntity(BlockPos pos, BlockState state) {
        super(McRegistry.PC_CASE_BE, pos, state);
    }

    public NonNullList<ItemStack> parts() {
        return this.parts;
    }

    public ItemStack part(int slot) {
        return this.parts.get(slot);
    }

    public void setPart(int slot, ItemStack stack) {
        this.setItem(slot, stack);
        this.syncToClient();
    }

    public String computerName() {
        return this.computerName;
    }

    public void setComputerName(String name) {
        this.computerName = name;
        this.setChanged();
    }

    /** True when the part in {@code slot} is a shop-only (advanced) variant. */
    public boolean advancedAt(int slot) {
        ItemStack stack = this.part(slot);
        return !stack.isEmpty() && PcCaseBlock.isAdvancedPart(stack);
    }

    public boolean cpuAdvanced() {
        return this.advancedAt(SLOT_CPU);
    }

    public boolean ramAdvanced() {
        return this.advancedAt(SLOT_RAM);
    }

    public boolean gpuAdvanced() {
        return this.advancedAt(SLOT_GPU);
    }

    public boolean motherboardAdvanced() {
        return this.advancedAt(SLOT_MOTHERBOARD);
    }

    public boolean hddAdvanced() {
        return this.advancedAt(SLOT_HDD);
    }

    /** How many of the five parts are advanced, for tooltips and Jade. */
    public int tierCount() {
        int n = 0;
        for (int slot = 0; slot < SLOTS; slot++) {
            if (this.advancedAt(slot)) {
                n++;
            }
        }
        return n;
    }

    /** Ticks of fuel this machine burns per tick: 1.0 with all-basic parts, 0.4 with all-advanced. */
    public double loadFactor() {
        if (!this.assembled()) {
            return 0.0;
        }
        double load = 0.10; // fixed overhead: case, wiring, idle electronics
        load += this.cpuAdvanced() ? 0.08 : 0.25;
        load += this.ramAdvanced() ? 0.05 : 0.15;
        load += this.gpuAdvanced() ? 0.10 : 0.30;
        load += this.motherboardAdvanced() ? 0.05 : 0.10;
        load += this.hddAdvanced() ? 0.02 : 0.10;
        return load;
    }

    public boolean assembled() {
        return this.assembled;
    }

    public void setAssembled(boolean assembled) {
        this.assembled = assembled;
        this.setChanged();
        this.syncToClient();
    }

    /** Whether a live socket is in range; recomputed every second, never persisted. */
    public boolean powered() {
        return this.powered;
    }

    private static final int POWER_INTERVAL = 20;
    private boolean powered;
    private int powerTicks;

    /** Server tick: keep {@link #powered()} in step with the sockets around the case. */
    public void serverTick(net.minecraft.world.level.Level level, BlockPos pos) {
        if (++this.powerTicks < POWER_INTERVAL) {
            return;
        }
        this.powerTicks = 0;
        boolean now = PowerGrid.casePowered(level, pos);
        if (now != this.powered) {
            this.powered = now;
            this.setChanged();
            if (now) {
                dev.mcterm.progress.MccAdvancements.awardNear(level, Vec3.atCenterOf(pos), 8.0D,
                        dev.mcterm.progress.MccAdvancements.POWER);
            }
        }
    }

    public int filledCount() {
        int n = 0;
        for (int i = 0; i < SLOTS; i++) {
            if (!this.parts.get(i).isEmpty()) {
                n++;
            }
        }
        return n;
    }

    public boolean hasAllParts() {
        for (int i = 0; i < SLOTS; i++) {
            if (this.parts.get(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Called whenever a socket changes: the machine counts as assembled exactly while it is full. */
    private void refreshAssembly() {
        boolean full = this.hasAllParts();
        if (full && !this.assembled) {
            this.assembled = true;
            this.computerName = "pc-" + this.worldPosition.toShortString();
            this.setChanged();
            if (this.level != null && !this.level.isClientSide()) {
                this.level.blockEntityChanged(this.worldPosition);
                dev.mcterm.progress.MccAdvancements.awardNear(this.level,
                        Vec3.atCenterOf(this.worldPosition), 8.0D,
                        dev.mcterm.progress.MccAdvancements.ASSEMBLE);
            }
        } else if (!full && this.assembled) {
            this.assembled = false;
            this.setChanged();
        }
    }

    // ------------------------------------------------------------------ container

    @Override
    public int getContainerSize() {
        return SLOTS;
    }

    @Override
    public boolean isEmpty() {
        return this.filledCount() == 0;
    }

    @Override
    public ItemStack getItem(int slot) {
        return this.parts.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack removed = ContainerHelper.removeItem(this.parts, slot, count);
        if (!removed.isEmpty()) {
            this.setChanged();
            this.refreshAssembly();
        }
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(this.parts, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        this.parts.set(slot, stack);
        this.setChanged();
        this.refreshAssembly();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return PcCaseBlock.slotFor(stack) == slot;
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        this.parts.clear();
        this.setChanged();
        this.refreshAssembly();
    }

    // ------------------------------------------------------------------ menu provider

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mccomputer.pc_case");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new PcCaseMenu(containerId, inventory, this);
    }

    // ------------------------------------------------------------------ saving

    @Override
    public CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        return this.saveCustomOnly(registries);
    }

    private void syncToClient() {
        if (this.level instanceof net.minecraft.server.level.ServerLevel) {
            net.minecraft.world.level.block.state.BlockState state = this.getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, 3);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.parts);
        output.putString("computer_name", this.computerName);
        output.putBoolean("assembled", this.assembled);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.parts.clear();
        ContainerHelper.loadAllItems(input, this.parts);
        this.computerName = input.getStringOr("computer_name", "");
        this.assembled = input.getBooleanOr("assembled", false);
    }
}
