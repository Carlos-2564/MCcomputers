package dev.mcterm.client;

import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

/**
 * Full-screen window that shows a real remote desktop (VMware VNC / any RFB server)
 * and forwards keyboard + mouse into it.
 *
 * <p>This is the debug/full-screen variant: it paints over the whole window with a black
 * background. Normal gameplay uses {@link MonitorControlScreen}, which keeps the world visible.
 * Both share the pointer/keyboard layer in {@link RemoteScreen}.
 */
public class ComputerScreen extends RemoteScreen {

    private static final int BG = 0xFF101010;

    private double scale = 1.0D;

    public ComputerScreen() {
        super(Component.literal("Computer"), ComputerFeed.defaultFeed());
    }

    @Override
    protected void init() {
        dev.mcterm.McComputerMod.LOGGER.info("[mccomputer] ComputerScreen.init {}x{}", this.width, this.height);
        this.layout();
        this.initInput();
    }

    private void layout() {
        int fbW = Math.max(1, this.view.texW());
        int fbH = Math.max(1, this.view.texH());
        int maxW = Math.max(160, this.width - 8);
        int maxH = Math.max(90, this.height - 40);

        // Fit while keeping the remote framebuffer's exact aspect ratio.
        double s = Math.min((double) maxW / fbW, (double) maxH / fbH);
        if (s < 0.05D) {
            s = 0.05D;
        }
        this.scale = s;
        this.panelW = Math.max(1, (int) Math.round(fbW * s));
        this.panelH = Math.max(1, (int) Math.round(fbH * s));
        this.panelX = (this.width - this.panelW) / 2;
        this.panelY = (this.height - this.panelH) / 2;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.syncPointer();

        graphics.fill(0, 0, this.width, this.height, BG);

        this.view.syncTexture();
        this.layout();

        if (this.view.texW() > 0 && this.view.isConnected()) {
            this.view.pump();
            graphics.blit(RenderPipelines.GUI_TEXTURED, this.view.textureId(),
                    this.panelX, this.panelY, 0.0F, 0.0F,
                    this.panelW, this.panelH,
                    this.view.texW(), this.view.texH(),
                    this.view.texW(), this.view.texH());
        }

        String hint = this.mouseLocked
                ? "mouse captured   TAB: release   ESC: close"
                : "mouse absolute   TAB: capture   ESC: close";
        graphics.text(this.font, Component.literal(hint), 8, this.height - 14, 0xFFA0A0A0);
        graphics.text(this.font,
                Component.literal(this.view.status() + "  " + this.view.texW() + "x" + this.view.texH()
                        + "  pointer " + (int) this.vx + "," + (int) this.vy
                        + "  zoom " + String.format(Locale.ROOT, "%.2f", this.scale)),
                8, 8, 0xFFE0E0E0);
    }
}
