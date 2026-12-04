package dev.mcterm.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import dev.mcterm.rfb.RfbClient;
import java.nio.FloatBuffer;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.BufferUtils;
import org.lwjgl.sdl.SDLMouse;

/**
 * Shared input layer for every screen that drives a remote desktop.
 *
 * <p>Input model (same for all subclasses, so the world panel and the full screen window never
 * drift apart):
 *
 * <ol>
 *   <li>{@link InputConstants#grabMouse} puts the game window into SDL relative-mouse mode. The OS
 *       cursor stops travelling, but the window keeps receiving motion - exactly what a remote
 *       console needs.</li>
 *   <li>Every frame {@code SDL_GetRelativeMouseState} is polled for dx/dy; the delta is scaled by
 *       {@code -Dmccomputer.sensitivity} and accumulated into a virtual desktop cursor, which is
 *       clamped to the framebuffer.</li>
 *   <li>The button mask is polled from {@code SDL_GetMouseState} instead of trusting
 *       MouseButtonEvent#button(), whose numbering changed between Minecraft versions. SDL's
 *       bits (1 = left, 2 = middle, 4 = right) already match the RFB pointer mask.</li>
 *   <li>TAB releases/captures the mouse, ESC closes and force-releases every key that was sent,
 *       so closing a screen never leaves Ctrl stuck down inside the VM.</li>
 * </ol>
 *
 * <p>MouseHandler#grabMouse() is deliberately not used: it closes the current Screen.
 */
public abstract class RemoteScreen extends Screen {

    /**
     * Set only while we call {@link InputConstants#grabMouse} ourselves, so the MouseHandler mixin
     * skips vanilla's "grab = close the screen" behaviour.
     */
    public static volatile boolean keepScreenOnGrab;

    /** Relative motion is in device pixels; 1.0 tracks the mouse 1:1 in framebuffer texels. */
    protected static final double SENSITIVITY = Double.parseDouble(System.getProperty("mccomputer.sensitivity", "1.0"));

    protected final ComputerFeed view;

    /** Desktop panel in gui pixels, laid out by the subclass every frame. */
    protected int panelX;
    protected int panelY;
    protected int panelW;
    protected int panelH;

    /** Virtual pointer inside the remote framebuffer, in texels. */
    protected double vx;
    protected double vy;
    protected int buttonMask;
    protected boolean mouseLocked;
    protected boolean shiftDown;

    /** Keysym of every key we forwarded as pressed, so closing can force a key-up. */
    private final Set<Integer> heldKeysyms = new HashSet<>();

    private final FloatBuffer relX = BufferUtils.createFloatBuffer(1);
    private final FloatBuffer relY = BufferUtils.createFloatBuffer(1);
    private final FloatBuffer absX = BufferUtils.createFloatBuffer(1);
    private final FloatBuffer absY = BufferUtils.createFloatBuffer(1);

    protected RemoteScreen(Component title, ComputerFeed view) {
        super(title);
        this.view = view;
    }

    /** Resets the pointer and captures the mouse. Call from {@code init()}. */
    protected void initInput() {
        this.view.ensureConnected();
        this.view.syncTexture();
        this.vx = Math.max(1, this.view.texW()) / 2.0D;
        this.vy = Math.max(1, this.view.texH()) / 2.0D;
        this.buttonMask = 0;
        this.heldKeysyms.clear();
        this.setMouseLocked(true);
    }

    @Override
    public boolean isPauseScreen() {
        // The world (and every streaming monitor in it) has to keep running.
        return false;
    }

    // ------------------------------------------------------------ pointer lock

    protected void setMouseLocked(boolean locked) {
        if (this.minecraft == null) {
            return;
        }
        Window window = this.minecraft.getWindow();
        if (window == null) {
            return;
        }
        double cx = window.getScreenWidth() / 2.0D;
        double cy = window.getScreenHeight() / 2.0D;
        keepScreenOnGrab = true;
        try {
            if (locked) {
                InputConstants.grabMouse(window, cx, cy);
            } else {
                InputConstants.releaseMouse(window, cx, cy);
            }
        } finally {
            keepScreenOnGrab = false;
        }
        this.mouseLocked = locked;
        // Deltas the OS queued while nobody was reading them are stale.
        this.relX.clear();
        this.relY.clear();
        SDLMouse.SDL_GetRelativeMouseState(this.relX, this.relY);
        dev.mcterm.McComputerMod.LOGGER.info("[mccomputer] {} mouse locked={}", this.getClass().getSimpleName(), locked);
    }

    protected void toggleMouseLock() {
        this.setMouseLocked(!this.mouseLocked);
    }

    /** True while the window is in SDL relative-mouse mode. Logged by the self tests. */
    public boolean isMouseLocked() {
        return this.mouseLocked;
    }

    // ----------------------------------------------------------------- polling

    /**
     * Reads the real SDL state once and forwards whatever changed. Called once per frame and again
     * from the button callbacks so a click is never a frame late.
     */
    protected void syncPointer() {
        int texW = Math.max(1, this.view.texW());
        int texH = Math.max(1, this.view.texH());
        boolean moved = false;

        if (this.mouseLocked) {
            this.relX.clear();
            this.relY.clear();
            SDLMouse.SDL_GetRelativeMouseState(this.relX, this.relY);
            double dx = this.relX.get(0) * SENSITIVITY;
            double dy = this.relY.get(0) * SENSITIVITY;
            if (dx != 0.0D || dy != 0.0D) {
                this.vx += dx;
                this.vy += dy;
                this.clampCursor(texW, texH);
                moved = true;
            }
        }

        this.absX.clear();
        this.absY.clear();
        int raw = SDLMouse.SDL_GetMouseState(this.absX, this.absY);
        int mask = (raw & 1) | (raw & 2) | (raw & 4);
        boolean changed = mask != this.buttonMask;
        this.buttonMask = mask;

        if (!this.view.isConnected()) {
            this.view.ensureConnected();
            return;
        }
        if (moved || changed) {
            this.view.client().pointer(this.buttonMask, (int) this.vx, (int) this.vy);
        }
    }

    /** Absolute mode: map the game cursor onto the desktop panel. */
    protected void positionFromScreen(double x, double y) {
        int texW = Math.max(1, this.view.texW());
        int texH = Math.max(1, this.view.texH());
        if (this.panelW <= 0 || this.panelH <= 0) {
            return;
        }
        double u = (x - this.panelX) / (double) this.panelW;
        double v = (y - this.panelY) / (double) this.panelH;
        u = Math.max(0.0D, Math.min(1.0D, u));
        v = Math.max(0.0D, Math.min(1.0D, v));
        this.vx = u * (texW - 1);
        this.vy = v * (texH - 1);
        this.clampCursor(texW, texH);
    }

    protected void clampCursor(int texW, int texH) {
        double maxX = Math.max(0, texW - 1);
        double maxY = Math.max(0, texH - 1);
        if (this.vx < 0) {
            this.vx = 0;
        }
        if (this.vy < 0) {
            this.vy = 0;
        }
        if (this.vx > maxX) {
            this.vx = maxX;
        }
        if (this.vy > maxY) {
            this.vy = maxY;
        }
    }

    // ------------------------------------------------------------- mouse input

    @Override
    public void mouseMoved(double x, double y) {
        if (this.mouseLocked) {
            // Absolute coordinates are frozen by relative mode; motion is polled from SDL.
            return;
        }
        this.positionFromScreen(x, y);
        this.syncPointer();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!this.mouseLocked) {
            this.positionFromScreen(event.x(), event.y());
        }
        // Poll first (authoritative), then make sure this very click is in the mask even if the
        // button was already released again by the time we looked.
        this.syncPointer();
        this.buttonMask |= maskOf(event.button());
        this.flushPointer();
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (!this.mouseLocked) {
            this.positionFromScreen(event.x(), event.y());
        }
        this.syncPointer();
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.syncPointer();
        return true;
    }

    /** Maps MouseButtonEvent#button() (1 = left, 2 = middle, 3 = right on 26.3) to an RFB mask. */
    private static int maskOf(int button) {
        return switch (button) {
            case 0, 1 -> 1;
            case 2 -> 2;
            case 3 -> 4;
            default -> 0;
        };
    }

    private void flushPointer() {
        if (this.view.isConnected()) {
            this.view.client().pointer(this.buttonMask, (int) this.vx, (int) this.vy);
        }
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (!this.view.isConnected() || scrollY == 0.0D) {
            return true;
        }
        if (!this.mouseLocked) {
            this.positionFromScreen(x, y);
        }
        int px = (int) this.vx;
        int py = (int) this.vy;
        int wheel = scrollY > 0.0D ? 8 : 16; // RFB button 4 = up, 5 = down
        RfbClient client = this.view.client();
        client.pointer(wheel | this.buttonMask, px, py);
        client.pointer(this.buttonMask, px, py);
        return true;
    }

    // ---------------------------------------------------------- keyboard input

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (Keysyms.isTab(key)) {
            this.toggleMouseLock();
            return true;
        }
        if (event.isEscape()) {
            this.releaseAll();
            this.onClose();
            return true;
        }
        boolean shift = event.hasShiftDown() || this.shiftDown;
        if (Keysyms.isShift(key)) {
            this.shiftDown = true;
        }
        int keysym = Keysyms.forScancode(key, shift);
        if (keysym > 0 && this.view.isConnected()) {
            this.view.client().key(keysym, true);
            this.heldKeysyms.add(keysym);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        int key = event.key();
        boolean shift = event.hasShiftDown() || this.shiftDown;
        int keysym = Keysyms.forScancode(key, shift);
        if (Keysyms.isShift(key)) {
            this.shiftDown = false;
        }
        if (keysym > 0 && this.view.isConnected()) {
            this.view.client().key(keysym, false);
            this.heldKeysyms.remove(keysym);
            return true;
        }
        return super.keyReleased(event);
    }

    /** A closed screen must not leave modifier keys stuck down inside the VM. */
    protected void releaseAll() {
        if (this.view.isConnected()) {
            for (int keysym : this.heldKeysyms) {
                this.view.client().key(keysym, false);
            }
            this.view.client().pointer(0, (int) this.vx, (int) this.vy);
        }
        this.heldKeysyms.clear();
        this.buttonMask = 0;
    }

    @Override
    public void onClose() {
        this.releaseAll();
        this.setMouseLocked(false);
        super.onClose();
    }

    @Override
    public void removed() {
        dev.mcterm.McComputerMod.LOGGER.info("[mccomputer] {}.removed", this.getClass().getSimpleName());
        this.releaseAll();
        this.setMouseLocked(false);
        this.shiftDown = false;
        super.removed();
    }
}
