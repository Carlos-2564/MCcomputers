package dev.mcterm.client;

import dev.mcterm.McComputerMod;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.trading.VillagerTrade;

/**
 * Proves the librarian dollar trades actually made it into the game.
 *
 * <p>Trades are pure data in 1.21.5+, which means a typo in a path or a missing tag append is
 * silent until a villager happens to roll the trade. This dumps both halves: the trade definition
 * is registered, and the vanilla level pool contains it.
 *
 * <p>Run with {@code -Dmccomputer.tradetest=true}; it prints a report and quits.
 */
public final class TradeSelfTest {

    private static final String NAMESPACE = "mccomputer";
    private static final int LEVELS = 5;

    private static int ticks = -1;
    private static boolean done;

    private TradeSelfTest() {
    }

    public static void register() {
        if (!Boolean.getBoolean("mccomputer.tradetest")) {
            return;
        }
        McComputerMod.LOGGER.info("[mccomputer] trade self test enabled");
        ClientTickEvents.END_CLIENT_TICK.register(TradeSelfTest::tick);
    }

    private static void tick(Minecraft mc) {
        if (done || mc.level == null) {
            return;
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        if (ticks < 0) {
            ticks = 0;
            return;
        }
        if (++ticks < 40) {
            return;
        }
        done = true;
        // Read-only registry access, so run it on the client thread and only then quit: handing the
        // probe to the server thread raced with the exit request and the report never printed.
        probe(server);
        McComputerMod.LOGGER.info("[mccomputer] tradetest finished");
        System.exit(0);
    }

    private static void probe(MinecraftServer server) {
        Registry<VillagerTrade> registry = server.registryAccess().lookupOrThrow(Registries.VILLAGER_TRADE);

        List<String> ours = new ArrayList<>();
        registry.listElements()
                .filter(ref -> ref.key().identifier().getNamespace().equals(NAMESPACE))
                .forEach(ref -> ours.add(ref.key().identifier().getPath()));
        McComputerMod.LOGGER.info("[mccomputer] tradetest loaded {} mccomputer trades: {}", ours.size(), ours);

        for (int level = 1; level <= LEVELS; level++) {
            String id = "librarian/" + level + "/" + tradeName(level);
            ResourceKey<VillagerTrade> key = ResourceKey.create(Registries.VILLAGER_TRADE,
                    Identifier.fromNamespaceAndPath(NAMESPACE, id));
            boolean registered = registry.containsKey(key);

            TagKey<VillagerTrade> tag = TagKey.create(Registries.VILLAGER_TRADE,
                    Identifier.fromNamespaceAndPath("minecraft", "librarian/level_" + level));
            String pool = registry.get(tag)
                    .map(named -> report(named, NAMESPACE + ":" + id))
                    .orElse("TAG MISSING");

            McComputerMod.LOGGER.info("[mccomputer] tradetest level {} trade={} registered={} pool={}",
                    level, id, registered, pool);
        }
    }

    private static String report(HolderSet.Named<VillagerTrade> named, String wanted) {
        int size = named.size();
        boolean found = false;
        for (Holder<VillagerTrade> holder : named) {
            if (holder.unwrapKey().map(k -> k.identifier().toString().equals(wanted)).orElse(false)) {
                found = true;
                break;
            }
        }
        return size + " entries, contains mccomputer=" + found;
    }

    private static String tradeName(int level) {
        return switch (level) {
            case 1 -> "emerald_dollars";
            case 2 -> "emerald_2_dollars";
            case 3 -> "emerald_3_dollars";
            case 4 -> "emerald_4_dollars";
            default -> "emerald_8_dollars";
        };
    }
}
