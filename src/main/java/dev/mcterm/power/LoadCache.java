package dev.mcterm.power;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.DoubleSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Tiny per-tick cache for fractional power draws (the load of the computers a generator feeds). */
public final class LoadCache {
    private record Entry(long tick, double value) {
    }

    private static final long PRUNE_AFTER_TICKS = 200L;
    private static final int PRUNE_AT_SIZE = 4096;
    private static final Map<String, Entry> CACHE = new HashMap<>();

    private LoadCache() {
    }

    public static double get(Level level, String kind, BlockPos pos, int ttlTicks, DoubleSupplier supplier) {
        String key = kind + '|' + level.dimension().identifier() + '|' + pos.asLong();
        long now = level.getGameTime();
        Entry entry = CACHE.get(key);
        if (entry != null && now - entry.tick() < ttlTicks) {
            return entry.value();
        }
        if (CACHE.size() > PRUNE_AT_SIZE) {
            Iterator<Map.Entry<String, Entry>> it = CACHE.entrySet().iterator();
            while (it.hasNext()) {
                if (now - it.next().getValue().tick() > PRUNE_AFTER_TICKS) {
                    it.remove();
                }
            }
        }
        double value = supplier.getAsDouble();
        CACHE.put(key, new Entry(now, value));
        return value;
    }

    public static void clear() {
        CACHE.clear();
    }
}