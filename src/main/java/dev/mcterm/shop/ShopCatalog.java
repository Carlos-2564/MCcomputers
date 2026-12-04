package dev.mcterm.shop;

import dev.mcterm.registry.McRegistry;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * What the ordering tablet sells.
 *
 * <p>Two shelves: the basic parts (which are also craftable, so the shop only saves time) and the
 * {@code advanced_*} parts, which have no recipe at all - they can only be bought here. Prices are in
 * dollars; the catalogue is static so the client can render it without a menu.
 */
public final class ShopCatalog {
    public enum Tier {
        BASIC,
        ADVANCED
    }

    public record Offer(Tier tier, Item item, int price) {
        public ItemStack createStack() {
            return new ItemStack(this.item);
        }
    }

    private ShopCatalog() {
    }

    /** Five basic offers followed by five advanced offers; the screen relies on that order. */
    public static final List<Offer> OFFERS = List.of(
            new Offer(Tier.BASIC, McRegistry.CPU, 12),
            new Offer(Tier.BASIC, McRegistry.RAM, 10),
            new Offer(Tier.BASIC, McRegistry.GPU, 16),
            new Offer(Tier.BASIC, McRegistry.MOTHERBOARD, 14),
            new Offer(Tier.BASIC, McRegistry.HDD, 8),
            new Offer(Tier.ADVANCED, McRegistry.ADVANCED_CPU, 48),
            new Offer(Tier.ADVANCED, McRegistry.ADVANCED_RAM, 40),
            new Offer(Tier.ADVANCED, McRegistry.ADVANCED_GPU, 56),
            new Offer(Tier.ADVANCED, McRegistry.ADVANCED_MOTHERBOARD, 44),
            new Offer(Tier.ADVANCED, McRegistry.ADVANCED_HDD, 32));

    /** @return the offer at {@code index}, or {@code null} when the index is out of range */
    public static Offer offer(int index) {
        if (index < 0 || index >= OFFERS.size()) {
            return null;
        }
        return OFFERS.get(index);
    }

    /** Number of offers per shelf; used for laying the screen out. */
    public static final int PER_SHELF = 5;
}
