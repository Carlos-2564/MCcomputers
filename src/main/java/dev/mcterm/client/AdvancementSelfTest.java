package dev.mcterm.client;

import dev.mcterm.McComputerMod;

import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.server.level.ServerPlayer;

/**
 * Self test for the advancement tree: {@code -Pmccomputer.advtest=true}.
 *
 * <p>Loads every {@code mccomputer:} advancement from the data pack, grants them to the player, opens the
 * advancements screen on our tab and takes a screenshot, then quits.
 */
public final class AdvancementSelfTest {

    private static final String LOG = "[mccomputer] advtest";

    private static int ticks;
    private static boolean opened;
    private static boolean shot;
    private static int shotTicks;

    private AdvancementSelfTest() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(AdvancementSelfTest::tick);
    }

    private static void tick(Minecraft mc) {
        if (!Boolean.getBoolean("mccomputer.advtest") || mc.level == null || mc.player == null) {
            return;
        }
        ticks++;
        if (ticks == 40) {
            grant(mc);
        }
        if (opened && !shot && ++shotTicks > 30) {
            shot = true;
            Path path = mc.gameDirectory.toPath().resolve("screenshots").resolve("advtest-tree.png");
            Screenshot.grab(mc.gameDirectory, "advtest-tree.png", mc.gameRenderer.mainRenderTarget(), 1, message -> {
                McComputerMod.LOGGER.info("{} screenshot {} ({})", LOG, path, message.getString());
                System.exit(0);
            });
        }
    }

    private static void grant(Minecraft mc) {
        if (mc.getSingleplayerServer() == null || mc.player == null) {
            McComputerMod.LOGGER.info("{} not in a singleplayer world, nothing to grant", LOG);
            return;
        }
        List<AdvancementHolder> ours = mc.getSingleplayerServer().getAdvancements().getAllAdvancements().stream()
                .filter(holder -> holder.id().getNamespace().equals("mccomputer"))
                .sorted(Comparator.comparing(holder -> holder.id().toString()))
                .toList();
        McComputerMod.LOGGER.info("{} loaded {} advancements: {}", LOG, ours.size(),
                ours.stream().map(holder -> holder.id().toString()).toList());

        ServerPlayer serverPlayer = null;
        for (ServerPlayer candidate : mc.getSingleplayerServer().getPlayerList().getPlayers()) {
            if (candidate.getUUID().equals(mc.player.getUUID())) {
                serverPlayer = candidate;
            }
        }
        if (serverPlayer == null) {
            McComputerMod.LOGGER.info("{} no server player found", LOG);
            return;
        }
        for (AdvancementHolder holder : ours) {
            boolean granted = serverPlayer.getAdvancements().award(holder, "criterion");
            McComputerMod.LOGGER.info("{} award {} -> {}", LOG, holder.id(), granted);
        }

        if (!ours.isEmpty()) {
            // setSelectedTab only accepts a tab root, so open on ours instead of whatever was last used.
            AdvancementHolder root = null;
            for (AdvancementHolder holder : ours) {
                if (holder.id().getPath().equals("main/root")) {
                    root = holder;
                }
            }
            if (root != null) {
                mc.player.connection.getAdvancements().setSelectedTab(root, false);
            }
        }
        mc.execute(() -> {
            mc.setScreenAndShow(new AdvancementsScreen(mc.player.connection.getAdvancements()));
            if (!ours.isEmpty()) {
                for (AdvancementHolder holder : ours) {
                    if (holder.id().getPath().equals("main/root")) {
                        mc.player.connection.getAdvancements().setSelectedTab(holder, false);
                        mc.setScreenAndShow(new AdvancementsScreen(mc.player.connection.getAdvancements()));
                    }
                }
            }
            opened = true;
        });
    }
}
