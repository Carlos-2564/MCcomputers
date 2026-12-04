package dev.mcterm.client;

import dev.mcterm.McComputerMod;
import dev.mcterm.shop.ShopCatalog;
import dev.mcterm.shop.ShopNetwork;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * The ordering tablet screen: two shelves of parts with a dollar price next to each.
 *
 * <p>Clicking an offer sends {@link ShopNetwork.BuyPayload} to the server, which validates the
 * purchase and drops the part straight into the inventory.
 */
public class TabletScreen extends Screen {
    private static final int WIDTH = 236;
    private static final int HEIGHT = 176;
    private static final int COLUMN_WIDTH = 104;
    private static final int[] COLUMN_X = {8, 124};
    private static final int ROW_Y = 34;
    private static final int ROW_HEIGHT = 20;
    private static final int ROW_STEP = 22;

    private static final int PANEL = 0xF015181C;
    private static final int BORDER = 0xFF383E46;
    private static final int HEADER = 0xFFE9EDF2;
    private static final int NAME = 0xFFC9CED6;
    private static final int PRICE_OK = 0xFFFFD75E;
    private static final int PRICE_NO = 0xFFA4554F;
    private static final int ROW_BG = 0xFF1B1F24;
    private static final int ROW_HOVER = 0xFF2B3238;
    private static final int SLOT_BG = 0xFF0E1013;
    private static final int HINT = 0xFF8C939B;
    private static final int FEEDBACK_OK = 0xFF7BD87B;
    private static final int FEEDBACK_NO = 0xFFE06C5E;

    private int leftPos;
    private int topPos;
    private Component feedback;
    private int feedbackColor;
    private long feedbackUntil;
    /** 26.3 numbers mouse buttons as 1 = left, 2 = middle, 3 = right (see {@code MouseHandler.onButton}). */
    private static final int BUTTON_LEFT = 1;

    private boolean pressedOffer;

    public TabletScreen() {
        super(Component.translatable("screen.mccomputer.shop"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        graphics.fill(0, 0, this.width, this.height, 0x70000000);
        graphics.fill(leftPos - 1, topPos - 1, leftPos + WIDTH + 1, topPos + HEIGHT + 1, BORDER);
        graphics.fill(leftPos, topPos, leftPos + WIDTH, topPos + HEIGHT, PANEL);
        graphics.fill(leftPos + 4, topPos + 17, leftPos + WIDTH - 4, topPos + 18, BORDER);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        leftPos = (this.width - WIDTH) / 2;
        topPos = (this.height - HEIGHT) / 2;

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        int balance = balance();
        graphics.text(this.font, this.title, leftPos + 8, topPos + 5, HEADER, false);
        Component money = Component.translatable("screen.mccomputer.shop_balance", balance);
        graphics.text(this.font, money,
                leftPos + WIDTH - 8 - this.font.width(money), topPos + 5, PRICE_OK, false);
        graphics.text(this.font, Component.translatable("screen.mccomputer.shop_basic"),
                leftPos + COLUMN_X[0], topPos + 22, HEADER, false);
        graphics.text(this.font, Component.translatable("screen.mccomputer.shop_advanced"),
                leftPos + COLUMN_X[1], topPos + 22, HEADER, false);

        for (int i = 0; i < ShopCatalog.OFFERS.size(); i++) {
            ShopCatalog.Offer offer = ShopCatalog.OFFERS.get(i);
            int x = offerX(i);
            int y = offerY(i);
            boolean hovered = mouseX >= x && mouseX < x + COLUMN_WIDTH
                    && mouseY >= y && mouseY < y + ROW_HEIGHT;
            boolean affordable = balance >= offer.price();

            graphics.fill(x, y, x + COLUMN_WIDTH, y + ROW_HEIGHT, hovered ? ROW_HOVER : ROW_BG);
            graphics.fill(x, y, x + COLUMN_WIDTH, y + 1, BORDER);
            graphics.fill(x + 2, y + 2, x + 18, y + 18, SLOT_BG);

            ItemStack stack = offer.createStack();
            graphics.item(stack, x + 2, y + 2);
            graphics.text(this.font, stack.getHoverName(), x + 22, y + 6, NAME, false);

            Component price = Component.literal(Integer.toString(offer.price()));
            graphics.text(this.font, price,
                    x + COLUMN_WIDTH - 4 - this.font.width(price), y + 6,
                    affordable ? PRICE_OK : PRICE_NO, false);
        }

        if (feedback != null && System.currentTimeMillis() < feedbackUntil) {
            graphics.text(this.font, feedback, leftPos + 8, topPos + HEIGHT - 13, feedbackColor, false);
        } else {
            graphics.text(this.font, Component.translatable("screen.mccomputer.shop_hint"),
                    leftPos + 8, topPos + HEIGHT - 13, HINT, false);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        int hit = hitTest(event.x(), event.y());
        McComputerMod.LOGGER.debug("[mccomputer] tablet click at {},{} hit={} balance={}",
                event.x(), event.y(), hit, balance());
        if (hit >= 0) {
            buy(hit);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** Clicks can also land as a release if the press was swallowed elsewhere; treat both the same. */
    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() != BUTTON_LEFT) {
            pressedOffer = false;
            return super.mouseReleased(event);
        }
        int hit = hitTest(event.x(), event.y());
        boolean strayRelease = hit >= 0 && !pressedOffer;
        pressedOffer = false;
        if (strayRelease) {
            buy(hit);
            return true;
        }
        return super.mouseReleased(event);
    }

    private void buy(int index) {
        ShopCatalog.Offer offer = ShopCatalog.offer(index);
        if (offer == null) {
            return;
        }
        pressedOffer = true;
        Minecraft minecraft = Minecraft.getInstance();
        if (balance() < offer.price()) {
            show(Component.translatable("message.mccomputer.not_enough", offer.price(), balance()),
                    FEEDBACK_NO);
            minecraft.gui.hud.setOverlayMessage(
                    Component.translatable("message.mccomputer.no_money"), false);
            return;
        }
        ClientPlayNetworking.send(new ShopNetwork.BuyPayload(index));
        show(Component.translatable("message.mccomputer.drone_ordered",
                offer.createStack().getHoverName()), FEEDBACK_OK);
    }

    private void show(Component text, int color) {
        this.feedback = text;
        this.feedbackColor = color;
        this.feedbackUntil = System.currentTimeMillis() + 3000L;
    }

    private int hitTest(double mouseX, double mouseY) {
        for (int i = 0; i < ShopCatalog.OFFERS.size(); i++) {
            int x = offerX(i);
            int y = offerY(i);
            if (mouseX >= x && mouseX < x + COLUMN_WIDTH && mouseY >= y && mouseY < y + ROW_HEIGHT) {
                return i;
            }
        }
        return -1;
    }

    /** Offers 0..4 sit in the left shelf, 5..9 in the right one. */
    private int offerX(int index) {
        int column = index < ShopCatalog.PER_SHELF ? 0 : 1;
        return panelLeft() + COLUMN_X[column];
    }

    private int offerY(int index) {
        int row = index % ShopCatalog.PER_SHELF;
        return panelTop() + ROW_Y + row * ROW_STEP;
    }

    /**
     * The panel origin is derived from the screen size every time instead of trusting the cached
     * fields, so a click can never miss just because no frame has been rendered yet.
     */
    private int panelLeft() {
        return (this.width - WIDTH) / 2;
    }

    private int panelTop() {
        return (this.height - HEIGHT) / 2;
    }

    /** Centre of an offer row in screen space; the self test uses it to click without a mouse. */
    int offerCentreX(int index) {
        return offerX(index) + COLUMN_WIDTH / 2;
    }

    int offerCentreY(int index) {
        return offerY(index) + ROW_HEIGHT / 2;
    }

    private int balance() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return 0;
        }
        Inventory inventory = minecraft.player.getInventory();
        return ShopNetwork.countDollars(inventory);
    }
}

