package dev.mcterm.block;

import dev.mcterm.power.PowerGrid;
import dev.mcterm.registry.McRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Burns fuel to keep the sockets around it live.
 *
 * <p>Idles (without consuming fuel) while nothing nearby is asking for power, so a stack of coal
 * is not silently burnt while the player is out mining.
 */
public class PowerGeneratorBlockEntity extends BlockEntity {
    /** One piece of coal keeps a desk running for this long; every other fuel is scaled to it. */
    public static final int COAL_TICKS = 20 * 900;

    /** Largest reserve a single generator holds (20 coal, or one lava bucket). */
    public static final int MAX_FUEL_TICKS = COAL_TICKS * 20;

    private int fuelTicks;
    private boolean burning;
    private boolean demand;
    private int checkTimer;

    /** Fuel ticks owed by the fractional part of the load (always 0.0..1.0). */
    private double fuelDebt;

    /** How many fuel ticks per tick the computers around this generator currently draw. */
    private double demandLoad;

    public PowerGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(McRegistry.POWER_GENERATOR_BE, pos, state);
    }

    public boolean burning() {
        return this.burning;
    }

    public int fuelTicks() {
        return this.fuelTicks;
    }

    /** Remaining fuel in whole seconds; what the Jade tooltip prints. */
    public int fuelSeconds() {
        return this.fuelTicks / 20;
    }

    /** Adds fuel and wakes the generator up; call with the already-consumed amount. */
    public void addFuel(int ticks) {
        this.fuelTicks = Math.min(this.fuelTicks + ticks, MAX_FUEL_TICKS);
        this.demand = true;
        dev.mcterm.McComputerMod.LOGGER.info("[power] gen {} fuel+{} -> fuelTicks={}", this.getBlockPos(), ticks, this.fuelTicks);
        this.setChanged();
        this.syncToClient();
    }

    public void serverTick(Level level, BlockPos pos) {
        if (--this.checkTimer <= 0) {
            this.checkTimer = 20;
            this.demandLoad = PowerGrid.totalLoadNear(level, pos);
            this.demand = this.demandLoad > 0.0D;
        }
        boolean was = this.burning;
        this.burning = this.fuelTicks > 0 && this.demand;
        if (this.burning) {
            double load = this.demandLoad <= 0.0D ? 0.1D : this.demandLoad;
            this.fuelDebt += load;
            while (this.fuelDebt >= 1.0D && this.fuelTicks > 0) {
                this.fuelDebt -= 1.0D;
                this.fuelTicks--;
            }
            if (level instanceof ServerLevel server && this.fuelTicks % 8 == 0) {
                server.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                        pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 1, 0.15, 0.05, 0.15, 0.005);
            }
        }
        if (was != this.burning) {
            dev.mcterm.McComputerMod.LOGGER.info("[power] gen {} burning={} fuel={} load={}", this.getBlockPos(), this.burning, this.fuelTicks, this.demandLoad);
            this.setChanged();
            this.syncToClient();
        }
    }

    private void syncToClient() {
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveCustomOnly(registries);
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("fuel_ticks", this.fuelTicks);
        output.putInt("fuel_debt_milli", (int) Math.round(this.fuelDebt * 1000.0D));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.fuelTicks = input.getIntOr("fuel_ticks", 0);
        this.fuelDebt = input.getIntOr("fuel_debt_milli", 0) / 1000.0D;
    }
}
