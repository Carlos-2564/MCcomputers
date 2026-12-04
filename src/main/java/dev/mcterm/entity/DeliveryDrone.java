package dev.mcterm.entity;

import dev.mcterm.registry.McRegistry;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The delivery drone that flies in from the horizon after an order is placed.
 *
 * <p>One is spawned per order, roughly a hundred blocks away and high in the sky. It homes in on the
 * player at {@value #SPEED} blocks per tick, then holds station a couple of blocks in front of their
 * face for {@value #HOVER_TICKS} ticks - cargo crate dangling underneath - before handing it over and
 * climbing away. It is indestructible and gives up after {@link #MAX_LIFE} ticks, dropping the cargo
 * where it is.
 */
public class DeliveryDrone extends Entity {
    /** Do not chase a player forever if they log out or go somewhere unreachable. */
    private static final int MAX_LIFE = 20 * 90;
    private static final double SPEED = 1.45D;
    /** How long the drone hangs in front of the player before dropping the crate. */
    public static final int HOVER_TICKS = 30;
    /** Blocks in front of the player's eyes that the drone holds station at. */
    private static final double HOVER_FORWARD = 2.4D;
    private static final double HOVER_UP = 1.0D;
    private static final int LEAVE_TICKS = 24;
    /** The self test should not wait five seconds per delivery. */
    private static final boolean TEST_MODE = Boolean.getBoolean("mccomputer.shoptest");

    /** 0 approaching, 1 hovering, 3 climbing away (2 is a one tick transition). */
    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(DeliveryDrone.class, EntityDataSerializers.INT);

    private ItemStack cargo = ItemStack.EMPTY;
    private UUID target;
    private int life;
    private int phase;
    private int phaseTicks;
    private Vec3 station = Vec3.ZERO;

    public DeliveryDrone(EntityType<? extends DeliveryDrone> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    /** Spawns a drone for this order and tells the player to expect it. */
    public static void dispatch(ServerPlayer player, ItemStack cargo) {
        ServerLevel level = (ServerLevel) player.level();
        float angle = level.getRandom().nextFloat() * (float) (Math.PI * 2.0D);
        double distance = TEST_MODE ? 26.0D : 90.0D + level.getRandom().nextDouble() * 25.0D;
        double height = TEST_MODE ? 8.0D : 28.0D + level.getRandom().nextDouble() * 10.0D;

        DeliveryDrone drone = new DeliveryDrone(McRegistry.DELIVERY_DRONE, level);
        drone.setPos(
                player.getX() + Math.cos(angle) * distance,
                player.getY() + height,
                player.getZ() + Math.sin(angle) * distance);
        drone.cargo = cargo.copy();
        drone.target = player.getUUID();
        drone.setYRot((float) (Mth.atan2(-Math.cos(angle), -Math.sin(angle)) * 180.0D / Math.PI));

        level.addFreshEntity(drone);

        int seconds = Math.max(1, (int) Math.ceil(distance / (SPEED * 20.0D)) + 1);
        player.sendSystemMessage(Component.translatable("message.mccomputer.drone_inbound", seconds));
    }

    /** What the renderer uses to bob the model and spin the rotors harder. */
    public int phase() {
        return this.entityData.get(DATA_PHASE);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            return;
        }

        this.life++;
        ServerLevel level = (ServerLevel) this.level();
        if (this.life > MAX_LIFE) {
            this.abort(level);
            return;
        }

        ServerPlayer player = this.findTarget(level);
        if (player == null) {
            if (this.life > 40) {
                this.abort(level);
            }
            return;
        }

        switch (this.phase) {
            case 0 -> this.approach(level, player);
            case 1 -> this.hover(level, player);
            case 2 -> this.deliver(level, player);
            case 3 -> this.leave();
            default -> this.abort(level);
        }
    }

    private void approach(ServerLevel level, ServerPlayer player) {
        Vec3 aim = stationOf(player);
        Vec3 delta = aim.subtract(this.position());
        double distance = delta.length();

        if (distance <= 0.45D) {
            this.setPos(aim.x, aim.y, aim.z);
            this.station = aim;
            this.setPhase(1, HOVER_TICKS);
            return;
        }

        Vec3 step = delta.normalize().scale(Math.min(SPEED, distance));
        this.setPos(this.getX() + step.x, this.getY() + step.y, this.getZ() + step.z);
        this.setYRot((float) (Mth.atan2(step.x, step.z) * 180.0D / Math.PI));
        this.setYHeadRot(this.getYRot());

        if (this.life % 8 == 0) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    this.getX(), this.getY(), this.getZ(), 4, 0.12D, 0.12D, 0.12D, 0.01D);
        }
    }

    /** Holds station in front of the player's face, slowly turning to keep facing them. */
    private void hover(ServerLevel level, ServerPlayer player) {
        this.setPos(this.station.x, this.station.y, this.station.z);
        double dx = player.getX() - this.getX();
        double dz = player.getZ() - this.getZ();
        this.setYRot((float) (Mth.atan2(dx, dz) * 180.0D / Math.PI));
        this.setYHeadRot(this.getYRot());

        if (this.phaseTicks % 12 == 0) {
            // a thin wisp of smoke from the crate instead of sparks right on top of the drone
            level.sendParticles(ParticleTypes.CLOUD,
                    this.getX(), this.getY() - 0.22D, this.getZ(), 1, 0.06D, 0.02D, 0.06D, 0.002D);
        }

        if (--this.phaseTicks <= 0) {
            this.phase = 2;
        }
    }

    /** Climbs straight up and fades out of the scene. */
    private void leave() {
        this.setPos(this.getX(), this.getY() + 0.32D, this.getZ());
        if (--this.phaseTicks <= 0) {
            this.discard();
        }
    }

    private static Vec3 stationOf(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0D, look.z);
        Vec3 forward = flat.lengthSqr() < 1.0E-4D ? Vec3.ZERO : flat.normalize();
        return player.getEyePosition()
                .add(forward.scale(HOVER_FORWARD))
                .add(0.0D, HOVER_UP, 0.0D);
    }

    private void setPhase(int next, int ticks) {
        this.phase = next;
        this.phaseTicks = ticks;
        this.entityData.set(DATA_PHASE, next);
    }

    private ServerPlayer findTarget(ServerLevel level) {
        if (this.target == null || level.getServer() == null) {
            return null;
        }
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(this.target);
        if (player == null || !player.isAlive() || player.level() != level) {
            return null;
        }
        return player;
    }

    private void deliver(ServerLevel level, ServerPlayer player) {
        ItemStack stack = this.cargo;
        if (!stack.isEmpty()) {
            // hand the parts over before Inventory.add empties the stack we are reporting on
            Component name = stack.getHoverName();
            if (player.getInventory().getFreeSlot() >= 0) {
                player.getInventory().add(stack.copy());
                player.containerMenu.broadcastChanges();
                player.sendSystemMessage(Component.translatable("message.mccomputer.drone_delivered", name));
            } else {
                ItemEntity drop = new ItemEntity(level, player.getX(), player.getY() + 0.4D, player.getZ(),
                        stack.copy());
                level.addFreshEntity(drop);
                player.sendSystemMessage(Component.translatable("message.mccomputer.drone_dropped", name));
            }
            this.cargo = ItemStack.EMPTY;
        }

        level.sendParticles(ParticleTypes.CLOUD,
                this.getX(), this.getY(), this.getZ(), 14, 0.3D, 0.25D, 0.3D, 0.03D);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                this.getX(), this.getY(), this.getZ(), 10, 0.25D, 0.2D, 0.25D, 0.04D);
        this.setPhase(3, LEAVE_TICKS);
    }

    private void abort(ServerLevel level) {
        if (!this.cargo.isEmpty()) {
            ItemEntity drop = new ItemEntity(level, this.getX(), this.getY(), this.getZ(), this.cargo.copy());
            drop.setDeltaMovement(0.0D, -0.2D, 0.0D);
            level.addFreshEntity(drop);
            this.cargo = ItemStack.EMPTY;
        }
        this.discard();
    }

    /** Only the phase is synched; the cargo lives on the server. */
    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        entityData.define(DATA_PHASE, 0);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.cargo = input.read("cargo", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        String owner = input.getStringOr("target", "");
        this.target = owner.isEmpty() ? null : parseUuid(owner);
        this.life = input.getIntOr("life", 0);
        this.phase = input.getIntOr("phase", 0);
        this.entityData.set(DATA_PHASE, this.phase);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        if (!this.cargo.isEmpty()) {
            output.store("cargo", ItemStack.CODEC, this.cargo);
        }
        if (this.target != null) {
            output.putString("target", this.target.toString());
        }
        output.putInt("life", this.life);
        output.putInt("phase", this.phase);
    }

    private static UUID parseUuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    /** The drone cannot be shot down; the order is already paid for. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSq) {
        return distanceSq < 16384.0D;
    }
}
