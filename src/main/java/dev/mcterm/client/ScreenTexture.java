package dev.mcterm.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.renderer.texture.AbstractTexture;

/**
 * Dynamic texture holding the remote framebuffer, with a box-filtered mip chain.
 *
 * <p>A 1700x900 desktop painted on a one-block face is minified by a factor of ~100. Without
 * mipmaps that is a pure point sample of one texel per pixel: text dissolves into noise and the
 * picture crawls while the camera moves. Uploading a proper mip chain and letting the sampler
 * filter between levels is what makes the small face readable and stable.
 */
public class ScreenTexture extends AbstractTexture {
    /** 1 (base) + ... : 8 levels is plenty for a 2x2 monitor wall seen from a few blocks away. */
    private static final int MAX_LEVELS = 8;
    /**
     * Mip chain is opt-in: {@code -Dmccomputer.mipmaps=true}. With it off the face is a single
     * level texture, which is what we ship until the multi-level upload is verified again -- a
     * broken mip chain samples as pure black, and a visible-but-shimmery face beats a black one.
     */
    private static final boolean MIPMAPS = Boolean.getBoolean("mccomputer.mipmaps")
            && !Boolean.getBoolean("mccomputer.nomip");

    private final NativeImage base;
    private final NativeImage[] mips; // mips[0] is null, mips[1..levels-1] are half-size copies
    private int levels;
    private final String label;
    private boolean mipmapped;

    public ScreenTexture(String label, int width, int height) {
        this.label = label;
        this.base = new NativeImage(NativeImage.Format.RGBA, width, height, true);
        int count = 1;
        if (MIPMAPS) {
            int w = width;
            int h = height;
            while (count < MAX_LEVELS && (w > 1 || h > 1)) {
                w = Math.max(1, w >> 1);
                h = Math.max(1, h >> 1);
                count++;
            }
        }
        this.levels = count;
        this.mips = new NativeImage[count];
        for (int i = 1; i < count; i++) {
            this.mips[i] = new NativeImage(NativeImage.Format.RGBA, Math.max(1, width >> i), Math.max(1, height >> i), true);
        }
        GpuDevice device = RenderSystem.getDevice();
        boolean mipmapped = false;
        try {
            this.texture = device.createTexture(label, 5, GpuFormat.RGBA8_UNORM, width, height, 1, count);
            this.textureView = device.createTextureView(this.texture, 0, count);
            this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR, count > 1);
            mipmapped = count > 1;
        } catch (Throwable t) {
            // GPU may refuse a mipmapped dynamic texture; fall back to a plain single level.
            dev.mcterm.McComputerMod.LOGGER.warn("[mccomputer] mipmapped screen texture failed, falling back", t);
        }
        if (this.texture == null) {
            this.texture = device.createTexture(label, 5, GpuFormat.RGBA8_UNORM, width, height, 1, 1);
            this.textureView = device.createTextureView(this.texture);
            this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            mipmapped = false;
        }
        this.mipmapped = mipmapped;
        dev.mcterm.McComputerMod.LOGGER.info("[mccomputer] screen texture {}x{} levels={} mipmapped={}", width, height, this.levels, mipmapped);
    }

    public NativeImage getPixels() {
        return this.base;
    }

    public int levels() {
        return this.levels;
    }

    /** Uploads the base level only (cheap). */
    public void upload() {
        if (this.texture != null) {
            RenderSystem.getDevice().createCommandEncoder().writeToTexture(this.texture, this.base);
        }
    }

    /** Rebuilds the mip chain from the base level and uploads every level. */
    public void uploadWithMips() {
        if (this.texture == null) {
            return;
        }
        if (!this.mipmapped) {
            upload();
            return;
        }
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.writeToTexture(this.texture, this.base);
        NativeImage source = this.base;
        for (int level = 1; level < this.levels && level < this.mips.length; level++) {
            NativeImage target = this.mips[level];
            downsample(source, target);
            encoder.writeToTexture(this.texture, target, level, 0, 0, 0);
            source = target;
        }
    }

    /** Box filter of {@code src} into the smaller {@code dst}. */
    private static void downsample(NativeImage src, NativeImage dst) {
        int sw = src.getWidth();
        int sh = src.getHeight();
        int dw = dst.getWidth();
        int dh = dst.getHeight();
        for (int y = 0; y < dh; y++) {
            int sy0 = y * sh / dh;
            int sy1 = Math.max(sy0 + 1, (y + 1) * sh / dh);
            for (int x = 0; x < dw; x++) {
                int sx0 = x * sw / dw;
                int sx1 = Math.max(sx0 + 1, (x + 1) * sw / dw);
                int a = 0;
                int r = 0;
                int g = 0;
                int b = 0;
                int n = 0;
                for (int sy = sy0; sy < sy1; sy++) {
                    for (int sx = sx0; sx < sx1; sx++) {
                        int p = src.getPixel(sx, sy); // ABGR
                        a += (p >>> 24) & 0xFF;
                        b += (p >>> 16) & 0xFF;
                        g += (p >>> 8) & 0xFF;
                        r += p & 0xFF;
                        n++;
                    }
                }
                dst.setPixel(x, y, ((a / n) << 24) | ((b / n) << 16) | ((g / n) << 8) | (r / n));
            }
        }
    }

    @Override
    public void close() {
        for (int i = 1; i < this.mips.length; i++) {
            if (this.mips[i] != null) {
                this.mips[i].close();
            }
        }
        this.base.close();
        super.close();
    }
}
