package dev.mcterm.power;

import dev.mcterm.block.PcCaseBlockEntity;
import dev.mcterm.block.PowerGeneratorBlockEntity;
import dev.mcterm.block.PowerOutletBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * The power chain: a fuelled {@code generator} energises every {@code outlet} within
 * {@link #GENERATOR_RANGE} blocks, and a computer draws from any energised outlet within
 * {@link #OUTLET_RANGE} blocks of its case.
 *
 * <p>There are no cables yet, on purpose: the ranges are small enough that a player reads the
 * layout as "generator next to the desk, socket on the wall behind the case". Cables can be added
 * later without changing any of the call sites below.
 *
 * <p>Every question here is answered by walking a cube of blocks, so the answers go through
 * {@link PowerCache}: several cases around one socket ask for the same generator scan, and every
 * generator asks whether anybody needs power on the same tick. The cached answer may lag by a few
 * ticks, which is invisible for a machine that burns coal for 15 minutes.
 */
public final class PowerGrid {
    /** How far a running generator reaches. */
    public static final int GENERATOR_RANGE = 8;
    /** How close a computer case has to be to a socket. */
    public static final int OUTLET_RANGE = 3;

    /** How long a generator scan may be reused, in ticks. */
    private static final int GENERATOR_TTL = 10;
    /** How long a case power verdict may be reused, in ticks. */
    private static final int CASE_TTL = 10;
    /** How long the "is anybody using power" answer may be reused, in ticks. */
    private static final int DEMAND_TTL = 20;

    private PowerGrid() {
    }

    /** True when any generator inside {@code radius} is currently burning fuel. */
    public static boolean anyBurningGenerator(Level level, BlockPos center, int radius) {
        return PowerCache.get(level, "gen" + radius, center, GENERATOR_TTL,
                () -> computeBurningGenerator(level, center, radius));
    }

    /** Is this socket receiving power from some generator? */
    public static boolean outletEnergised(Level level, BlockPos outletPos) {
        return anyBurningGenerator(level, outletPos, GENERATOR_RANGE);
    }

    /** True when an assembled case at {@code casePos} can draw power from a nearby socket. */
    public static boolean casePowered(Level level, BlockPos casePos) {
        return PowerCache.get(level, "case", casePos, CASE_TTL, () -> computeCasePowered(level, casePos));
    }

    /**
     * Does anything near this generator actually want power? Used so a fuelled generator idles
     * (and keeps its fuel) instead of burning a stack of coal while nobody is at the desk.
     */
    public static boolean demandNear(Level level, BlockPos generatorPos) {
        return PowerCache.get(level, "demand", generatorPos, DEMAND_TTL,
                () -> computeDemandNear(level, generatorPos));
    }

    private static boolean computeBurningGenerator(Level level, BlockPos center, int radius) {
        int r2 = radius * radius;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dy * dy + dz * dz > r2) {
                        continue;
                    }
                    cursor.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    if (!level.isLoaded(cursor)) {
                        continue;
                    }
                    if (level.getBlockEntity(cursor) instanceof PowerGeneratorBlockEntity generator
                            && generator.burning()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** How many fuel ticks per tick the computers around this generator want (0.10 idle + part weights). */
    public static double totalLoadNear(Level level, BlockPos generatorPos) {
        return LoadCache.get(level, "load", generatorPos, DEMAND_TTL,
                () -> computeTotalLoadNear(level, generatorPos));
    }

    private static double computeTotalLoadNear(Level level, BlockPos generatorPos) {
        java.util.Set<BlockPos> cases = new java.util.HashSet<>();
        // A computer within reach of the generator itself counts too: the socket is a convenience
        // for tidy walls, not a mandatory hop. Requiring the socket would deadlock the generator
        // ("draws power only if powered" -> "burns only if somebody draws").
        collectCasesNear(level, generatorPos, GENERATOR_RANGE, cases);
        int radius = GENERATOR_RANGE;
        int r2 = radius * radius;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dy * dy + dz * dz > r2) {
                        continue;
                    }
                    cursor.set(generatorPos.getX() + dx, generatorPos.getY() + dy, generatorPos.getZ() + dz);
                    if (!level.isLoaded(cursor)) {
                        continue;
                    }
                    if (level.getBlockState(cursor).getBlock() instanceof PowerOutletBlock) {
                        collectCases(level, cursor.immutable(), cases);
                    }
                }
            }
        }
        double total = 0.0;
        for (BlockPos pos : cases) {
            // A plugged-in, assembled computer draws power whether or not its outlet is
            // energised yet; requiring "already powered" here would deadlock with the
            // generator's demand check (never burns -> never powers -> never draws).
            if (level.getBlockEntity(pos) instanceof PcCaseBlockEntity pc && pc.assembled()) {
                total += pc.loadFactor();
            }
        }
        return total;
    }

    /** Adds every assembled case inside {@code radius} of {@code center}. */
    private static void collectCasesNear(Level level, BlockPos center, int radius, java.util.Set<BlockPos> out) {
        int r2 = radius * radius;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dy * dy + dz * dz > r2) {
                        continue;
                    }
                    cursor.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    if (!level.isLoaded(cursor)) {
                        continue;
                    }
                    if (level.getBlockEntity(cursor) instanceof PcCaseBlockEntity pc && pc.assembled()) {
                        out.add(cursor.immutable());
                    }
                }
            }
        }
    }

    private static void collectCases(Level level, BlockPos outletPos, java.util.Set<BlockPos> out) {
        int radius = OUTLET_RANGE;
        int r2 = radius * radius;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dy * dy + dz * dz > r2) {
                        continue;
                    }
                    cursor.set(outletPos.getX() + dx, outletPos.getY() + dy, outletPos.getZ() + dz);
                    if (!level.isLoaded(cursor)) {
                        continue;
                    }
                    if (level.getBlockEntity(cursor) instanceof PcCaseBlockEntity pc && pc.assembled()) {
                        out.add(cursor.immutable());
                    }
                }
            }
        }
    }
    private static boolean computeCasePowered(Level level, BlockPos casePos) {
        if (!(level.getBlockEntity(casePos) instanceof PcCaseBlockEntity pc) || !pc.assembled()) {
            return false;
        }
        // A burning generator next to the desk powers the case directly; the socket is a tidy way
        // to reach further, not the only way to get current into the case.
        if (anyBurningGenerator(level, casePos, GENERATOR_RANGE)) {
            return true;
        }
        int r2 = OUTLET_RANGE * OUTLET_RANGE;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -OUTLET_RANGE; dx <= OUTLET_RANGE; dx++) {
            for (int dy = -OUTLET_RANGE; dy <= OUTLET_RANGE; dy++) {
                for (int dz = -OUTLET_RANGE; dz <= OUTLET_RANGE; dz++) {
                    if (dx * dx + dy * dy + dz * dz > r2) {
                        continue;
                    }
                    cursor.set(casePos.getX() + dx, casePos.getY() + dy, casePos.getZ() + dz);
                    if (!level.isLoaded(cursor)) {
                        continue;
                    }
                    if (level.getBlockState(cursor).getBlock() instanceof PowerOutletBlock
                            && outletEnergised(level, cursor)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean computeDemandNear(Level level, BlockPos generatorPos) {
        // Same question as "is anybody drawing power", so share the (cached) answer instead of
        // walking the world twice and risking the two answers disagreeing.
        return totalLoadNear(level, generatorPos) > 0.0D;
    }
}
