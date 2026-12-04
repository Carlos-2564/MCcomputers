package dev.mcterm.power;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Short-lived memo for the expensive power scans.
 *
 * <p>{@link PowerGrid} answers its questions by walking a cube of blocks, and a single case asks
 * the same question for every socket around it, every validation tick. Several desks next to one
 * generator therefore pay for the same generator scan again and again. Caching per position for a
 * few ticks keeps the behaviour identical (the answer can lag by at most {@code ttl} ticks) while
 * collapsing the repeated walks into one.
 */
final class PowerCache {
    private record Entry(long tick, boolean value) {
    }

    private static final Map<String, Entry> CACHE = new HashMap<>();
    private static final int PRUNE_AFTER_TICKS = 200;
    private static final int PRUNE_AT_SIZE = 4096;

    private PowerCache() {
    }

    static boolean get(Level level, String kind, BlockPos pos, int ttl, BooleanSupplier compute) {
        long now = level.getGameTime();
        String key = kind + '|' + level.dimension().identifier() + '|' + pos.asLong();
        Entry entry = CACHE.get(key);
        if (entry != null && now - entry.tick() < ttl) {
            return entry.value();
        }
        boolean value = compute.getAsBoolean();
        if (CACHE.size() >= PRUNE_AT_SIZE) {
            prune(now);
        }
        CACHE.put(key, new Entry(now, value));
        return value;
    }

    private static void prune(long now) {
        Iterator<Map.Entry<String, Entry>> it = CACHE.entrySet().iterator();
        while (it.hasNext()) {
            if (now - it.next().getValue().tick() > PRUNE_AFTER_TICKS) {
                it.remove();
            }
        }
    }
}
