package dev.mcterm.item;

import net.minecraft.world.item.Item;

/**
 * The ordering tablet. Right clicking it opens {@code TabletScreen}; that is wired up by the client
 * initializer so this class never touches client-only types.
 */
public class TabletItem extends Item {
    public TabletItem(Properties properties) {
        super(properties);
    }
}
