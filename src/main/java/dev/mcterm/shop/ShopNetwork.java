package dev.mcterm.shop;

import dev.mcterm.McComputer;
import dev.mcterm.entity.DeliveryDrone;
import dev.mcterm.item.TabletItem;
import dev.mcterm.registry.McRegistry;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Client to server "buy this offer" packet.
 *
 * <p>The shop screen lives entirely on the client, so the purchase itself has to be validated on the
 * server: it re-checks that the player still holds the tablet, has enough dollars, then pays up and
 * hands the part over.
 */
public final class ShopNetwork {
    public record BuyPayload(int index) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<BuyPayload> TYPE =
                new CustomPacketPayload.Type<>(McComputer.id("shop_buy"));

        public static final StreamCodec<RegistryFriendlyByteBuf, BuyPayload> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, BuyPayload::index, BuyPayload::new);

        @Override
        public CustomPacketPayload.Type<BuyPayload> type() {
            return TYPE;
        }
    }

    private ShopNetwork() {
    }

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(BuyPayload.TYPE, BuyPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(BuyPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            int index = payload.index();
            context.server().execute(() -> buy(player, index));
        });
        McComputer.LOGGER.info("[mccomputer] shop networking registered");
    }

    /** Dollars the inventory holds; also used by the screen to show the balance. */
    public static int countDollars(Inventory inventory) {
        int total = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(McRegistry.DOLLAR)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static void spendDollars(Inventory inventory, int amount) {
        int left = amount;
        for (int slot = 0; slot < inventory.getContainerSize() && left > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.is(McRegistry.DOLLAR)) {
                continue;
            }
            int take = Math.min(left, stack.getCount());
            stack.shrink(take);
            left -= take;
        }
        inventory.setChanged();
    }

    private static boolean holdsTablet(ServerPlayer player) {
        return player.getItemInHand(InteractionHand.MAIN_HAND).getItem() instanceof TabletItem
                || player.getItemInHand(InteractionHand.OFF_HAND).getItem() instanceof TabletItem;
    }

    private static void buy(ServerPlayer player, int index) {
        ShopCatalog.Offer offer = ShopCatalog.offer(index);
        if (offer == null) {
            McComputer.LOGGER.warn("[mccomputer] {} sent an unknown shop index {}",
                    player.getName().getString(), index);
            return;
        }
        if (!holdsTablet(player)) {
            // never fail silently: the player just clicked a button and deserves to know why nothing happened
            player.sendSystemMessage(Component.translatable("message.mccomputer.need_tablet"));
            McComputer.LOGGER.info("[mccomputer] {} tried to order {} without the tablet in hand",
                    player.getName().getString(), offer.item());
            return;
        }
        Inventory inventory = player.getInventory();
        int dollars = countDollars(inventory);
        if (dollars < offer.price()) {
            player.sendSystemMessage(Component.translatable("message.mccomputer.not_enough",
                    offer.price(), dollars));
            return;
        }

        spendDollars(inventory, offer.price());
        player.containerMenu.broadcastChanges();
        // Nothing lands in the inventory yet: a drone carries it in from the horizon.
        ItemStack cargo = offer.createStack();
        DeliveryDrone.dispatch(player, cargo);
        McComputer.LOGGER.info("[mccomputer] {} ordered {} for {} dollars (drone dispatched)",
                player.getName().getString(), offer.item(), offer.price());
        dev.mcterm.progress.MccAdvancements.award(player, dev.mcterm.progress.MccAdvancements.ORDER);
    }
}
