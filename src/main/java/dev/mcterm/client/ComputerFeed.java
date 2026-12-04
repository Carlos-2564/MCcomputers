package dev.mcterm.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.mcterm.McComputerMod;
import dev.mcterm.rfb.RfbClient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * One live remote desktop: an RFB connection plus the dynamic texture that mirrors it.
 *
 * <p>Feeds are keyed by the remote endpoint, so two monitors bound to the same computer share a
 * single connection (a VNC server only accepts one client anyway) while computers pointing at
 * different machines get their own stream. A feed is dropped once nothing has used it for a while,
 * which releases both the socket and the texture.
 */
public final class ComputerFeed {
    private static final Map<String, ComputerFeed> FEEDS = new HashMap<>();
    private static final String DEFAULT_HOST = System.getProperty("mccomputer.host", "127.0.0.1");
    private static final int DEFAULT_PORT = Integer.getInteger("mccomputer.port", 5910);
    private static final long IDLE_MILLIS = 20_000L;

    public static String defaultHost() {
        return DEFAULT_HOST;
    }

    public static int defaultPort() {
        return DEFAULT_PORT;
    }

    /** The feed the full-screen debug view and the self test talk to. */
    public static synchronized ComputerFeed defaultFeed() {
        return get(DEFAULT_HOST, DEFAULT_PORT);
    }

    public static synchronized ComputerFeed get(String host, int port) {
        String key = host + ":" + port;
        return FEEDS.computeIfAbsent(key, k -> new ComputerFeed(host, port, key));
    }

    /** Pumps every feed; called once per client tick so monitors never upload on the render path. */
    public static void tickAll() {
        for (ComputerFeed feed : snapshot()) {
            // Deliberately no pump() here: the texture upload has to happen while the game is
            // rendering, otherwise the written pixels never reach the GPU texture (the block faces
            // then stay black even though frames keep arriving). Pumping is done by the renderer.
            feed.releaseIfIdle();
        }
    }

    public static void reset() {
        for (ComputerFeed feed : snapshot()) {
            feed.close();
        }
        synchronized (ComputerFeed.class) {
            FEEDS.clear();
        }
    }

    private static List<ComputerFeed> snapshot() {
        synchronized (ComputerFeed.class) {
            return new ArrayList<>(FEEDS.values());
        }
    }

    private ComputerFeed(String host, int port, String key) {
        this.endpoint = host + ":" + port;
        this.client = new RfbClient(host, port, "");
        this.textureId = Identifier.fromNamespaceAndPath(McComputerMod.MOD_ID, "screen/" + safePath(key));
    }

    private final String endpoint;
    private final RfbClient client;
    private final Identifier textureId;

    private volatile boolean connecting;
    private volatile String status = "not connected";
    private ScreenTexture texture;
    private NativeImage image;
    private int texW;
    private int texH;
    private int srcW;
    private int srcH;
    private long lastUploadNanos;
    private long lastUploadFrame = -1;
    private long uploadCount;
    private int[] frameBuf = new int[0];
    private long lastUsedNanos = System.nanoTime();

    /**
     * Minimum gap between two texture uploads: 33 ms, i.e. 30 fps.
     *
     * <p>Deliberately the same for every computer. The advanced parts only save fuel (see
     * {@link dev.mcterm.block.PcCaseBlockEntity#loadFactor()}); they do not buy frame rate,
     * resolution or a longer session, so the picture of two machines never differs.
     */
    private static final long FRAME_INTERVAL_NANOS = 33_000_000L;

    /** Longest side the dynamic texture may have. */
    private static final int MAX_TEXTURE_EDGE = 4096;

    /** How long the session is kept after the computer stops being rendered. */
    private static final long IDLE_GRACE_NANOS = 60_000_000_000L;

    /** Minimum gap between two connection attempts, so a missing VM cannot spin the render thread. */
    private static final long RETRY_DELAY_NANOS = 2_000_000_000L;
    private long lastAttemptNanos;
    private long failureCount;

    public String endpoint() {
        return this.endpoint;
    }

    public Identifier textureId() {
        return this.textureId;
    }

    public RfbClient client() {
        return this.client;
    }

    public String status() {
        return this.status;
    }

    public int texW() {
        return this.texW;
    }

    public int texH() {
        return this.texH;
    }

    public long uploadCount() {
        return this.uploadCount;
    }

    public boolean isConnected() {
        return !this.connecting && "connected".equals(this.status);
    }

    /** Marks the feed as still in use, so idle cleanup leaves it alone. */
    public void markUsed() {
        this.lastUsedNanos = System.nanoTime();
    }

    /** Lazily connects on a background thread (idempotent, and at most one attempt per retry delay). */
    public void ensureConnected() {
        if (this.connecting || this.isConnected()) {
            return;
        }
        long now = System.nanoTime();
        if (now - this.lastAttemptNanos < RETRY_DELAY_NANOS) {
            return;
        }
        this.lastAttemptNanos = now;
        this.connecting = true;
        this.status = "connecting to " + this.endpoint;
        Thread t = new Thread(() -> {
            try {
                this.client.connect(15000);
                this.status = "connected";
                this.failureCount = 0;
                McComputerMod.LOGGER.info("[mccomputer] {} connected", this.endpoint);
            } catch (Exception e) {
                this.status = "connect failed: " + e.getMessage();
                this.failureCount++;
                // A missing VM is the normal case, so only the first few failures keep their stack
                // trace; after that a one-liner every 20 attempts is enough to see it is still off.
                if (this.failureCount <= 3) {
                    McComputerMod.LOGGER.warn("[mccomputer] {} connect failed (attempt {})", this.endpoint,
                            this.failureCount, e);
                } else if (this.failureCount % 20 == 0) {
                    McComputerMod.LOGGER.warn("[mccomputer] {} connect still failing ({} attempts): {}",
                            this.endpoint, this.failureCount, e.toString());
                }
            } finally {
                this.connecting = false;
            }
        }, "mccomputer-connect-" + this.endpoint);
        t.setDaemon(true);
        t.start();
    }

    /** Render thread only: makes sure the texture matches the remote framebuffer exactly. */
    public boolean syncTexture() {
        if (!this.isConnected()) {
            return this.texture != null;
        }
        int fbW = this.client.width();
        int fbH = this.client.height();
        if (fbW <= 0 || fbH <= 0) {
            return this.texture != null;
        }
        int tw = Math.min(fbW, MAX_TEXTURE_EDGE);
        int th = Math.max(1, (int) Math.round((double) fbH * tw / fbW));
        if (this.texture != null && this.texW == tw && this.texH == th) {
            this.srcW = fbW;
            this.srcH = fbH;
            return true;
        }
        ScreenTexture tex = new ScreenTexture("mccomputer-screen-" + this.texW + "x" + this.texH, tw, th);
        if (this.texture != null) {
            this.texture.close();
        }
        this.image = tex.getPixels();
        this.texture = tex;
        this.srcW = fbW;
        this.srcH = fbH;
        this.texW = tw;
        this.texH = th;
        // A freshly created texture is zero-filled (fully transparent) — force the next pump
        // to upload even if no new remote frame arrived in the meantime.
        this.lastUploadFrame = -1;
        this.lastUploadNanos = 0L;
        Minecraft.getInstance().getTextureManager().register(this.textureId, tex);
        McComputerMod.LOGGER.info("[mccomputer] {} texture {}x{}", this.endpoint, fbW, fbH);
        return true;
    }

    /** Copies the latest remote frame into the texture (throttled). Safe to call every frame. */
    public void pump() {
        if (this.texture == null || !this.isConnected() || this.image == null) {
            return;
        }
        int fbW = this.client.width();
        int fbH = this.client.height();
        if (fbW <= 0 || fbH <= 0 || this.texture == null) {
            return;
        }
        if (this.srcW <= 0 || this.srcH <= 0) {
            this.srcW = fbW;
            this.srcH = fbH;
        }
        if (fbW != this.srcW || fbH != this.srcH) {
            return;
        }
        long now = System.nanoTime();
        if (now - this.lastUploadNanos < FRAME_INTERVAL_NANOS) {
            return;
        }
        long frames = this.client.frameCount();
        if (frames == this.lastUploadFrame) {
            return;
        }
        int need = fbW * fbH;
        if (this.frameBuf.length < need) {
            this.frameBuf = new int[need];
        }
        if (!this.client.copyInto(this.frameBuf)) {
            return;
        }
        this.lastUploadNanos = now;
        this.lastUploadFrame = frames;
        int tw = this.texW;
        int th = this.texH;
        int sw = this.srcW;
        int sh = this.srcH;
        for (int y = 0; y < th; y++) {
            int sy = (int) ((long) y * sh / th);
            int row = sy * sw;
            for (int x = 0; x < tw; x++) {
                int sx = (int) ((long) x * sw / tw);
                int p = this.frameBuf[row + sx];
                int r = (p >> 16) & 0xFF;
                int g = (p >> 8) & 0xFF;
                int b = p & 0xFF;
                // NativeImage stores ABGR in an int; force alpha so the face is never transparent
                this.image.setPixelABGR(x, y, 0xFF000000 | (b << 16) | (g << 8) | r);
            }
        }
        // Regenerates the mip chain too: the face is minified ~100x in world space.
        this.texture.uploadWithMips();
        this.uploadCount++;
    }

    /** Diagnostics: writes the CPU-side frame the texture was built from. */
    public boolean dumpFrame(java.nio.file.Path path) {
        if (this.image == null || this.image.isClosed()) {
            return false;
        }
        try {
            this.image.writeToFile(path);
            return true;
        } catch (Exception e) {
            McComputerMod.LOGGER.warn("[mccomputer] could not dump frame", e);
            return false;
        }
    }

    private void releaseIfIdle() {
        if (System.nanoTime() - this.lastUsedNanos < IDLE_GRACE_NANOS) {
            return;
        }
        McComputerMod.LOGGER.info("[mccomputer] {} idle, dropping the stream", this.endpoint);
        this.close();
        synchronized (ComputerFeed.class) {
            FEEDS.remove(this.endpoint);
        }
    }

    public void close() {
        this.client.close();
        this.status = "closed";
        if (this.texture != null) {
            Minecraft.getInstance().getTextureManager().release(this.textureId);
            this.texture.close();
            this.texture = null;
            this.image = null;
        }
    }

    /** Identifier paths only allow a small alphabet, so the endpoint is squeezed into it. */
    private static String safePath(String key) {
        StringBuilder out = new StringBuilder(key.length());
        for (char c : key.toLowerCase(Locale.ROOT).toCharArray()) {
            out.append((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '.' || c == '/'
                    ? c : '_');
        }
        return out.toString();
    }
}
