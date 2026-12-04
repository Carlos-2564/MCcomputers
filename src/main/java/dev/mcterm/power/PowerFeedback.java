package dev.mcterm.power;

import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Small helper for the "above the hotbar" feedback the power blocks use. */
public final class PowerFeedback {
    private PowerFeedback() {
    }

    public static void actionBar(Player player, Component text) {
        if (player instanceof ServerPlayer server) {
            server.connection.send(new ClientboundSetActionBarTextPacket(text));
        }
    }
}
