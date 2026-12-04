package dev.mcterm.progress;

import dev.mcterm.McComputerMod;

import java.util.List;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The mod's own advancement tree.
 *
 * <p>Every criterion in the data files is {@code minecraft:impossible}: the mod knows exactly when
 * something interesting happened, so it simply hands the player the advancement instead of asking the
 * game to poll for a condition. Vanilla's own triggers stay in use where they fit (picking up the
 * monitor, trading with a librarian).
 */
public final class MccAdvancements {

    /** Player picks up a monitor for the first time. */
    public static final String ROOT = "main/root";
    /** All five parts are in one case. */
    public static final String ASSEMBLE = "main/assemble";
    /** That case is wired to a burning generator. */
    public static final String POWER = "main/power";
    /** A monitor goes from black to showing the computer. */
    public static final String ONLINE = "main/online";
    /** Two or more monitors make one picture. */
    public static final String TILE = "main/tile";
    /** A 3x3 large monitor is standing in the world. */
    public static final String BIG_SCREEN = "main/big_screen";
    /** The first order goes out through the tablet. */
    public static final String ORDER = "main/order";

    private static final String NAMESPACE = "mccomputer";

    private MccAdvancements() {
    }

    /**
     * Grants one advancement to one player. Safe to call on the client, on a dedicated server tick,
     * twice, or before the data pack is ready: unknown ids are ignored.
     */
    public static void award(ServerPlayer player, String path) {
        AdvancementHolder holder = holder(player, path);
        if (holder == null) {
            return;
        }
        // One criterion per file, but iterate anyway so a hand written file with several still works.
        for (String criterion : holder.value().criteria().keySet()) {
            player.getAdvancements().award(holder, criterion);
        }
    }

    /**
     * Grants the advancement to whoever is closest to {@code pos}, which is how the block side awards
     * things: an assembled case or a lit monitor does not keep a pointer to the player who did it.
     */
    public static void awardNear(Level level, Vec3 pos, double radius, String path) {
        ServerPlayer player = nearestPlayer(level, pos, radius);
        if (player != null) {
            award(player, path);
        }
    }

    private static @Nullable ServerPlayer nearestPlayer(Level level, Vec3 pos, double radius) {
        if (!(level instanceof ServerLevel server)) {
            return null;
        }
        AABB box = AABB.ofSize(pos, radius * 2.0, radius * 2.0, radius * 2.0);
        List<Entity> found = server.getEntities((Entity) null, box, entity -> entity instanceof ServerPlayer);
        ServerPlayer best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity entity : found) {
            double distance = entity.distanceToSqr(pos);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = (ServerPlayer) entity;
            }
        }
        return best;
    }

    private static @Nullable AdvancementHolder holder(ServerPlayer player, String path) {
        var server = player.level().getServer();
        if (server == null) {
            return null;
        }
        AdvancementHolder holder = server.getAdvancements()
                .get(Identifier.fromNamespaceAndPath(NAMESPACE, path));
        if (holder == null) {
            McComputerMod.LOGGER.warn("[mccomputer] missing advancement mccomputer:{}", path);
        }
        return holder;
    }
}
