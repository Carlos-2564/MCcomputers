package dev.mcterm.shop;

import dev.mcterm.registry.McRegistry;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * Puts dollars into chest loot so the shop has an income without touching vanilla loot tables.
 *
 * <p>Fabric's {@code MODIFY_DROPS} fires once per evaluated loot table and hands over the finished
 * drop list, so a handful of "village chest / dungeon chest" checks is all it takes.
 */
public final class ShopLoot {
    private static final String[] CHEST_PATHS = {
            "chests/village/",
            "chests/simple_dungeon",
            "chests/abandoned_mineshaft",
            "chests/shipwreck_supply",
            "chests/shipwreck_treasure",
            "chests/stronghold_library",
            "chests/desert_pyramid",
            "chests/jungle_temple"
    };

    private ShopLoot() {
    }

    public static void register() {
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            Identifier id = table.unwrapKey().map(key -> key.identifier()).orElse(null);
            if (id == null || !"minecraft".equals(id.getNamespace())) {
                return;
            }
            String path = id.getPath();
            boolean village = path.startsWith("chests/village/");
            boolean matched = village;
            for (String chest : CHEST_PATHS) {
                if (path.startsWith(chest)) {
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                return;
            }
            // village houses hand out pocket money, the real treasure chests pay properly
            int count = village
                    ? 1 + context.getRandom().nextInt(3)
                    : 3 + context.getRandom().nextInt(6);
            drops.add(new ItemStack(McRegistry.DOLLAR, count));
        });
    }
}
