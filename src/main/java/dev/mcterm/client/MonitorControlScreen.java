package dev.mcterm.client;

import dev.mcterm.block.BigMonitorBlock;
import dev.mcterm.block.BigMonitorBlockEntity;
import dev.mcterm.block.MonitorBlock;
import dev.mcterm.block.MonitorBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Control mode for a monitor in the world.
 *
 * <p>Unlike {@link ComputerScreen} this draws no background at all: the world keeps rendering
 * behind the remote desktop, so the player still sees the room around the screen while working
 * inside the VM. Mouse and keyboard handling lives in {@link RemoteScreen}, so this screen uses
 * the same relative-mouse lock as the full-screen one.
 *
 * <p>Works for both the single-block monitor and any cell of a 3x3 large monitor: the screen
 * always talks to the master cell so the live signal is read from the block that owns the link.
 */
public class MonitorControlScreen extends RemoteScreen {
    private static final Component TITLE = Component.translatable("screen.mccomputer.monitor");
    private static final Component HINT = Component.translatable("screen.mccomputer.monitor_hint");
    private static final Component CONNECTING = Component.translatable("message.mccomputer.connecting");

    /** Fraction of the window the desktop panel is allowed to take. */
    private static final float MAX_WIDTH_FRACTION = 0.96F;
    private static final float MAX_HEIGHT_FRACTION = 0.88F;

    private static final int BEZEL_COLOR = 0xFF15171C;
    private static final int BEZEL_EDGE = 0xFF07080A;
    private static final int SCREEN_BACK = 0xFF000000;
    private static final int HINT_COLOR = 0xFFA0A0A0;

    private final BlockPos monitorPos;

    public MonitorControlScreen(BlockPos monitorPos, ComputerFeed feed) {
        super(TITLE, feed);
        this.monitorPos = monitorPos.immutable();
    }

    /** The block this screen is driving (for a 3x3 screen always the master cell). */
    public BlockPos monitorPos() {
        return this.monitorPos;
    }

    /** Opens the control screen for the monitor under the crosshair. */
    public static void openTargeted(Minecraft minecraft) {
        if (minecraft.player == null || minecraft.level == null) {
            return;
        }
        HitResult hit = minecraft.player.pick(10.0D, 1.0F, false);
        if (hit instanceof BlockHitResult blockHit) {
            openAt(minecraft, blockHit.getBlockPos());
            return;
        }
        minecraft.gui.hud.setOverlayMessage(Component.translatable("message.mccomputer.look_at_monitor"), false);
    }

    /**
     * Opens the control screen for one monitor cell, or explains why the panel stays dark.
     *
     * <p>This is the only way into a running desktop: a monitor that is not driving a live
     * computer does not hand out a screen, which is what makes wiring up power meaningful.
     */
    public static void openAt(Minecraft minecraft, BlockPos clicked) {
        if (minecraft.player == null || minecraft.level == null) {
            return;
        }
        Level level = minecraft.level;
        BlockState state = level.getBlockState(clicked);
        boolean isMonitor = state.getBlock() instanceof MonitorBlock || state.getBlock() instanceof BigMonitorBlock;
        if (!isMonitor) {
            minecraft.gui.hud.setOverlayMessage(Component.translatable("message.mccomputer.look_at_monitor"), false);
            return;
        }
        if (!(level.getBlockEntity(clicked) instanceof MonitorBlockEntity monitor)) {
            minecraft.gui.hud.setOverlayMessage(Component.translatable("message.mccomputer.look_at_monitor"), false);
            return;
        }
        // A 3x3 screen keeps its link on the master cell; look through the slave cells so every
        // one of the nine blocks behaves the same way.
        if (monitor instanceof BigMonitorBlockEntity big && !big.isMaster()) {
            BlockPos master = big.masterAnchor();
            if (!(level.getBlockEntity(master) instanceof MonitorBlockEntity masterMonitor)) {
                minecraft.gui.hud.setOverlayMessage(
                        Component.translatable("message.mccomputer.monitor_no_signal"), false);
                return;
            }
            monitor = masterMonitor;
            if (monitor.signal() != MonitorBlockEntity.SIGNAL_LIVE) {
                minecraft.gui.hud.setOverlayMessage(Component.translatable(
                        monitor.signal() == MonitorBlockEntity.SIGNAL_UNPOWERED
                                ? "message.mccomputer.monitor_no_power"
                                : "message.mccomputer.monitor_no_signal"), false);
                return;
            }
            minecraft.setScreenAndShow(new MonitorControlScreen(master, ComputerFeed.defaultFeed()));
            return;
        }
        if (monitor.signal() != MonitorBlockEntity.SIGNAL_LIVE) {
            boolean unpowered = monitor.signal() == MonitorBlockEntity.SIGNAL_UNPOWERED;
            minecraft.gui.hud.setOverlayMessage(Component.translatable(
                    unpowered ? "message.mccomputer.monitor_no_power" : "message.mccomputer.monitor_no_signal"),
                    false);
            return;
        }
        minecraft.setScreenAndShow(new MonitorControlScreen(clicked, ComputerFeed.defaultFeed()));
    }

    @Override
    protected void init() {
        this.layoutPanel();
        this.initInput();
    }

    // ---------------------------------------------------------------- drawing

    /**
     * Keep the world in plain view: no panorama, no menu blur and no menu backdrop, so the player
     * still sees the monitor sitting in the world while operating it.
     */
    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        this.syncPointer();

        Level level = this.minecraft == null ? null : this.minecraft.level;
        BlockState blockState = level != null ? level.getBlockState(this.monitorPos) : null;
        boolean stillMonitor = blockState != null
                && (blockState.getBlock() instanceof MonitorBlock || blockState.getBlock() instanceof BigMonitorBlock);
        if (!stillMonitor) {
            this.onClose();
            return;
        }

        this.layoutPanel();
        int texW = this.view.texW();
        int texH = this.view.texH();
        if (texW > 0 && texH > 0) {
            this.drawPanel(graphics, texW, texH);
        }
        this.drawHint(graphics);
    }

    /** Fits the desktop into a big centred panel, preserving the remote aspect ratio. */
    private void layoutPanel() {
        int texW = Math.max(1, this.view.texW());
        int texH = Math.max(1, this.view.texH());
        double maxW = this.width * MAX_WIDTH_FRACTION;
        double maxH = this.height * MAX_HEIGHT_FRACTION;
        double s = Math.min(maxW / texW, maxH / texH);
        this.panelW = Math.max(1, (int) Math.round(texW * s));
        this.panelH = Math.max(1, (int) Math.round(texH * s));
        this.panelX = (this.width - this.panelW) / 2;
        this.panelY = (this.height - this.panelH) / 2;
    }

    private void drawPanel(GuiGraphicsExtractor graphics, int texW, int texH) {
        int x = this.panelX;
        int y = this.panelY;
        int w = this.panelW;
        int h = this.panelH;

        // Dark bezel around the picture, so the panel reads as a monitor instead of a raw blit.
        graphics.fill(x - 6, y - 6, x + w + 6, y + h + 6, BEZEL_EDGE);
        graphics.fill(x - 5, y - 5, x + w + 5, y + h + 5, BEZEL_COLOR);
        graphics.fill(x, y, x + w, y + h, SCREEN_BACK);

        if (this.view.isConnected()) {
            // srcWidth/srcHeight must be the full texture size, otherwise blit() crops to a slice.
            graphics.blit(RenderPipelines.GUI_TEXTURED, this.view.textureId(), x, y, 0.0F, 0.0F,
                    w, h, texW, texH, texW, texH);
        } else {
            graphics.text(this.font, CONNECTING, x + (w - this.font.width(CONNECTING)) / 2,
                    y + h / 2 - 4, HINT_COLOR);
        }
    }

    private void drawHint(GuiGraphicsExtractor graphics) {
        int modeY = this.height - 12;
        int hintY = Math.min(this.panelY + this.panelH + 10, modeY - 22);
        graphics.text(this.font, HINT, (this.width - this.font.width(HINT)) / 2, hintY, HINT_COLOR);

        // The mouse mode has to be visible: otherwise "captured but nothing moves" looks broken.
        // Left and right edges keep clear of the hotbar in the middle.
        Component mode = Component.translatable(this.mouseLocked
                ? "screen.mccomputer.mouse_captured"
                : "screen.mccomputer.mouse_released");
        Component pointer = Component.translatable("screen.mccomputer.monitor_pointer",
                (int) this.vx, (int) this.vy);
        graphics.text(this.font, mode, 8, modeY, 0xFF8A8A8A);
        graphics.text(this.font, pointer, this.width - 8 - this.font.width(pointer), modeY, 0xFF8A8A8A);
    }
}
