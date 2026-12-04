package dev.mcterm.menu;

import dev.mcterm.block.PcCaseBlock;
import dev.mcterm.block.PcCaseBlockEntity;
import dev.mcterm.registry.McRegistry;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The five part slots of one PC case, plus the player inventory.
 *
 * <p>Server side the slots are backed by the {@link PcCaseBlockEntity} itself (which is a
 * {@link Container}), client side by a plain {@link SimpleContainer} whose contents arrive from the
 * server through the normal container synchronisation, so the screen needs no extra packets.</p>
 */
public class PcCaseMenu extends AbstractContainerMenu {
    /** Screen position of the first part slot; the rest follow one step to the right each. */
    public static final int SLOT_X = 20;
    public static final int SLOT_Y = 26;
    public static final int SLOT_STEP = 22;
    public static final int INV_X = 8;
    public static final int INV_Y = 84;

    private final Container container;

    /** Client side factory: the real contents are pushed by the server into this placeholder. */
    public PcCaseMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, new SimpleContainer(PcCaseBlockEntity.SLOTS));
    }

    public PcCaseMenu(int containerId, Inventory inventory, Container container) {
        super(McRegistry.PC_CASE_MENU, containerId);
        checkContainerSize(container, PcCaseBlockEntity.SLOTS);
        this.container = container;
        container.startOpen(inventory.player);
        for (int i = 0; i < PcCaseBlockEntity.SLOTS; i++) {
            final int slotIndex = i;
            this.addSlot(new Slot(container, i, SLOT_X + i * SLOT_STEP, SLOT_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    // Every socket only takes its own kind of part, so the layout explains itself.
                    return PcCaseBlock.slotFor(stack) == slotIndex;
                }
            });
        }
        this.addStandardInventorySlots(inventory, INV_X, INV_Y);
    }

    public Container container() {
        return this.container;
    }

    public int filledCount() {
        int n = 0;
        for (int i = 0; i < PcCaseBlockEntity.SLOTS; i++) {
            if (!this.container.getItem(i).isEmpty()) {
                n++;
            }
        }
        return n;
    }

    public boolean assembled() {
        return this.filledCount() == PcCaseBlockEntity.SLOTS;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack result = stack.copy();
        int caseSlots = PcCaseBlockEntity.SLOTS;
        boolean moved;
        if (index < caseSlots) {
            moved = this.moveItemStackTo(stack, caseSlots, this.slots.size(), true);
        } else {
            if (PcCaseBlock.slotFor(stack) < 0) {
                return ItemStack.EMPTY;
            }
            moved = this.moveItemStackTo(stack, 0, caseSlots, false);
        }
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return result;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.container.stopOpen(player);
    }
}
