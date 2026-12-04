package dev.mcterm.block;

import dev.mcterm.power.PowerFeedback;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Portable generator: feed it anything a furnace would burn and it keeps nearby sockets live.
 *
 * <p>Burn times are read from vanilla's own fuel data ({@code minecraft:cooking_fuel}), so coal,
 * charcoal, planks, logs, sticks, blaze rods, dried kelp blocks, lava buckets and anything a mod
 * registers as cooking fuel all work, and always scale the same way: one coal (1600 vanilla burn
 * ticks) buys {@value PowerGeneratorBlockEntity#COAL_TICKS} fuel ticks, i.e. 900 seconds at full
 * load.
 */
public class PowerGeneratorBlock extends Block implements EntityBlock {
    /** Vanilla burn ticks of one coal; every other fuel is scaled against it. */
    private static final double VANILLA_COAL_TICKS = 1600.0D;

    /** Fuel ticks this generator stores per vanilla burn tick. */
    private static final double FUEL_SCALE = PowerGeneratorBlockEntity.COAL_TICKS / VANILLA_COAL_TICKS;

    public PowerGeneratorBlock(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PowerGeneratorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        if (level.isClientSide()) {
            return null;
        }
        return (tickLevel, pos, tickState, blockEntity) -> {
            if (blockEntity instanceof PowerGeneratorBlockEntity generator) {
                generator.serverTick(tickLevel, pos);
            }
        };
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof PowerGeneratorBlockEntity generator)) {
            return InteractionResult.PASS;
        }
        int ticks = fuelTicksOf(level, pos, state, stack);
        if (ticks <= 0) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        // Name the fuel before the stack is consumed, otherwise this reads "Air".
        Component fuelName = stack.getHoverName();
        generator.addFuel(ticks);
        if (!player.getAbilities().instabuild) {
            if (stack.is(Items.LAVA_BUCKET)) {
                player.setItemInHand(hand, new ItemStack(Items.BUCKET));
            } else {
                stack.shrink(1);
            }
        }
        PowerFeedback.actionBar(player, Component.translatable("message.mccomputer.generator_fuel",
                fuelName, ticks / 20));
        if (level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.02);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            net.minecraft.world.phys.BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof PowerGeneratorBlockEntity generator) {
            boolean live = generator.burning();
            PowerFeedback.actionBar(player, Component.translatable(live ? "message.mccomputer.generator_status_live" : "message.mccomputer.generator_status_idle",
                    generator.fuelTicks() / 20));
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Converts an item into fuel ticks, using vanilla's own fuel table so that every furnace fuel
     * works: coal, charcoal, planks, logs, sticks, blaze rods, dried kelp blocks, lava buckets and
     * anything a mod registers with {@code DataComponents.COOKING_FUEL}.
     *
     * <p>The client only decides whether the click looks like a fuel click (the burn time needs a
     * loot context and lives on the server); the server resolves the real number and scales it
     * against coal, so one coal is always exactly {@link PowerGeneratorBlockEntity#COAL_TICKS}.
     *
     * <p>Public so the self test can print the resolved table.
     */
    public static int fuelTicksOf(Level level, BlockPos pos, BlockState state, ItemStack stack) {
        if (!(level instanceof ServerLevel server)) {
            return stack.has(DataComponents.COOKING_FUEL) ? 1 : 0;
        }
        int burnTicks = ResolvableInt.getFromItem(stack, DataComponents.COOKING_FUEL, CookingFuel::burnTime,
                lootContext(server, pos, state), 0);
        if (burnTicks <= 0) {
            return 0;
        }
        return Math.max(1, (int) Math.round(burnTicks * FUEL_SCALE));
    }

    /**
     * Minimal loot context for {@link ResolvableInt}: the vanilla burn time is data driven and asks
     * whether the cooking block "cooks fast" (smoker / blast furnace), which needs the block state.
     */
    private static LootContext lootContext(ServerLevel level, BlockPos pos, BlockState state) {
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.BLOCK_STATE, state)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .create(LootContextParamSets.COMMAND_COMPUTE_POSITION);
        return new LootContext.Builder(params).create(Optional.empty());
    }
}
