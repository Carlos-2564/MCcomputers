package dev.mcterm.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * An item that adds one grey bonus line under its name. Used by the shop-only advanced parts so the
 * player can see what the extra money buys before assembling the machine.
 */
public class PartItem extends Item {
    private final String bonusKey;

    public PartItem(Item.Properties properties, String bonusKey) {
        super(properties);
        this.bonusKey = bonusKey;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable(this.bonusKey).withStyle(ChatFormatting.GRAY));
    }
}