package dev.mcterm.block;

import dev.mcterm.registry.McRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * PC case: right-click opens the assembly GUI. Clicking it with a part in hand still installs that
 * part straight into its socket, which keeps the old quick-build flow.
 */
public class PcCaseBlock extends Block implements EntityBlock {
    public PcCaseBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PcCaseBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(
            Level level, BlockState state, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        if (level.isClientSide()) {
            return null;
        }
        return (tickLevel, pos, tickState, blockEntity) -> {
            if (blockEntity instanceof PcCaseBlockEntity pc) {
                pc.serverTick(tickLevel, pos);
            }
        };
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof PcCaseBlockEntity be)) {
            return InteractionResult.PASS;
        }
        int slot = slotFor(stack);
        boolean quickInstall = slot >= 0 && !be.assembled() && be.part(slot).isEmpty();
        if (quickInstall) {
            if (!level.isClientSide()) {
                install(be, player, stack, slot);
            }
            return InteractionResult.SUCCESS;
        }
        if (!level.isClientSide()) {
            // Everything else (empty hand, wrong part, full or finished machine) opens the GUI,
            // which is where parts can now be moved in and out.
            player.openMenu(be);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof PcCaseBlockEntity be) {
            player.openMenu(be);
        }
        return InteractionResult.SUCCESS;
    }

    private static void install(PcCaseBlockEntity be, Player player, ItemStack stack, int slot) {
        be.setPart(slot, stack.copyWithCount(1));
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        if (be.hasAllParts()) {
            be.setAssembled(true);
            be.setComputerName("pc-" + be.getBlockPos().toShortString());
            player.sendSystemMessage(Component.translatable("message.mccomputer.assembled", be.computerName()));
        } else {
            player.sendSystemMessage(Component.translatable("message.mccomputer.part_added"));
            reportStatus(be, player);
        }
    }

    private static void reportStatus(PcCaseBlockEntity be, Player player) {
        player.sendSystemMessage(Component.translatable("message.mccomputer.case_status",
                be.filledCount(), PcCaseBlockEntity.SLOTS, be.assembled() ? be.computerName() : "-"));
    }

    /** Index of the socket a part belongs into, or -1 when the stack is not a computer part. */
    public static int slotFor(ItemStack stack) {        if (stack.is(McRegistry.CPU)) return PcCaseBlockEntity.SLOT_CPU;
        if (stack.is(McRegistry.RAM)) return PcCaseBlockEntity.SLOT_RAM;
        if (stack.is(McRegistry.GPU)) return PcCaseBlockEntity.SLOT_GPU;
        if (stack.is(McRegistry.MOTHERBOARD)) return PcCaseBlockEntity.SLOT_MOTHERBOARD;
        if (stack.is(McRegistry.HDD)) return PcCaseBlockEntity.SLOT_HDD;
        // shop-only upgrades go into the same sockets, they just perform better
        if (stack.is(McRegistry.ADVANCED_CPU)) return PcCaseBlockEntity.SLOT_CPU;
        if (stack.is(McRegistry.ADVANCED_RAM)) return PcCaseBlockEntity.SLOT_RAM;
        if (stack.is(McRegistry.ADVANCED_GPU)) return PcCaseBlockEntity.SLOT_GPU;
        if (stack.is(McRegistry.ADVANCED_MOTHERBOARD)) return PcCaseBlockEntity.SLOT_MOTHERBOARD;
        if (stack.is(McRegistry.ADVANCED_HDD)) return PcCaseBlockEntity.SLOT_HDD;
        return -1;
    }

    /** True when the stack is a shop-only (advanced) part, used by tooltips and the shop. */
    public static boolean isAdvancedPart(ItemStack stack) {
        return stack.is(McRegistry.ADVANCED_CPU) || stack.is(McRegistry.ADVANCED_RAM)
                || stack.is(McRegistry.ADVANCED_GPU) || stack.is(McRegistry.ADVANCED_MOTHERBOARD)
                || stack.is(McRegistry.ADVANCED_HDD);
    }

    /**
     * Nearest computer case around {@code pos}, used to bind a monitor by proximity. The search box
     * is deliberately flat: a computer and its screen live on the same desk, not three floors apart.
     */
    @Nullable
    public static PcCaseBlockEntity findNearestComputer(Level level, BlockPos pos, int radius) {
        int vertical = Math.min(radius, 8);
        PcCaseBlockEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -vertical; dy <= vertical; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    cursor.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    if (level.getBlockEntity(cursor) instanceof PcCaseBlockEntity candidate) {
                        double distance = cursor.distSqr(pos);
                        if (distance < bestDistance) {
                            bestDistance = distance;
                            best = candidate;
                        }
                    }
                }
            }
        }
        return best;
    }
}
