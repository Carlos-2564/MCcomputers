package dev.mcterm.client;

import dev.mcterm.block.PcCaseBlockEntity;
import dev.mcterm.menu.PcCaseMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Assembly GUI of a PC case: five part sockets, a state line and the player inventory.
 *
 * <p>The whole frame is painted with plain fills instead of a texture. A hand drawn panel cannot
 * drift out of alignment with the slots, and it needs no 256x256 GUI atlas entry.</p>
 */
public class PcCaseScreen extends AbstractContainerScreen<PcCaseMenu> {
    private static final int WIDTH = 176;
    private static final int HEIGHT = 166;
    private static final Component[] LABELS = {
            Component.literal("CPU"),
            Component.literal("RAM"),
            Component.literal("GPU"),
            Component.literal("MB"),
            Component.literal("HDD"),
    };

    private static final int BORDER = 0xFF121316;
    private static final int BEVEL = 0xFF565A62;
    private static final int PANEL = 0xFF43454A;
    private static final int SEPARATOR = 0xFF222327;
    private static final int SOCKET = 0xFF16171B;
    private static final int SOCKET_DARK = 0xFF0A0A0C;
    private static final int SOCKET_LIGHT = 0xFF444850;

    private static final int LABEL_Y = 16;
    private static final int STATUS_Y = 50;
    private static final int LABEL_COLOR = 0xFF9AA3AD;
    private static final int TITLE_COLOR = 0xFFE9EDF2;
    private static final int STATUS_COLOR = 0xFFB9C2CC;
    private static final int STATUS_DONE_COLOR = 0xFF6FD86F;

    public PcCaseScreen(PcCaseMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
        this.titleLabelX = 8;
        this.titleLabelY = 4;
        this.inventoryLabelX = PcCaseMenu.INV_X;
        this.inventoryLabelY = 73;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        int x = this.leftPos;
        int y = this.topPos;

        box(graphics, x, y, WIDTH, HEIGHT, BORDER);
        box(graphics, x + 1, y + 1, WIDTH - 2, HEIGHT - 2, BEVEL);
        box(graphics, x + 2, y + 2, WIDTH - 4, HEIGHT - 4, PANEL);
        box(graphics, x + 3, y + 14, WIDTH - 6, 1, SEPARATOR);
        box(graphics, x + 3, y + 76, WIDTH - 6, 1, SEPARATOR);

        for (int i = 0; i < PcCaseBlockEntity.SLOTS; i++) {
            socket(graphics, x + PcCaseMenu.SLOT_X - 1 + i * PcCaseMenu.SLOT_STEP,
                    y + PcCaseMenu.SLOT_Y - 1);
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                socket(graphics, x + PcCaseMenu.INV_X - 1 + col * 18, y + PcCaseMenu.INV_Y - 1 + row * 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            socket(graphics, x + PcCaseMenu.INV_X - 1 + col * 18, y + 141);
        }
    }

    private static void box(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color) {
        graphics.fill(x, y, x + width, y + height, color);
    }

    /** One 18x18 recessed socket, sized so a 16x16 item sits centred in it. */
    private static void socket(GuiGraphicsExtractor graphics, int x, int y) {
        box(graphics, x, y, 18, 18, SOCKET_DARK);
        box(graphics, x + 1, y + 1, 16, 16, SOCKET);
        box(graphics, x + 1, y + 17, 16, 1, SOCKET_LIGHT);
        box(graphics, x + 17, y + 1, 1, 16, SOCKET_LIGHT);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // Drawn by hand instead of super: the vanilla label colours are nearly invisible on this
        // dark panel.
        graphics.text(this.font, this.title, this.titleLabelX, this.titleLabelY, TITLE_COLOR, false);
        graphics.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY,
                LABEL_COLOR, false);

        // One short label over every part socket, cheap and language neutral.
        for (int i = 0; i < PcCaseBlockEntity.SLOTS && i < LABELS.length; i++) {
            int x = PcCaseMenu.SLOT_X + i * PcCaseMenu.SLOT_STEP + 1;
            graphics.text(this.font, LABELS[i], x, LABEL_Y, LABEL_COLOR, false);
        }

        int filled = this.menu.filledCount();
        boolean assembled = this.menu.assembled();
        Component status = assembled
                ? Component.translatable("gui.mccomputer.assembled")
                : Component.translatable("gui.mccomputer.parts", filled, PcCaseBlockEntity.SLOTS);
        graphics.text(this.font, status, 8, STATUS_Y, assembled ? STATUS_DONE_COLOR : STATUS_COLOR, false);
    }
}
