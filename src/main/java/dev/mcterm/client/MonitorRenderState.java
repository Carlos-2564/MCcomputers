package dev.mcterm.client;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;

/** Per-frame data the monitor renderer needs; filled on the render thread. */
public class MonitorRenderState extends BlockEntityRenderState {
    public boolean connected;
    /** {@code MonitorBlockEntity.SIGNAL_*} copied from the block entity. */
    public int signal;
    public String computerName = "";
    public net.minecraft.resources.@org.jspecify.annotations.Nullable Identifier texture;
    public Direction facing = Direction.NORTH;
    /** True for a lone monitor, which gets a neck and a foot so it looks free standing. */
    public boolean standVisible;
    /** Visible sub-rectangle of the block face, in face space (0..1), origin bottom-left. */
    public float a0;
    public float a1 = 1.0F;
    public float b0;
    public float b1 = 1.0F;
    /** Matching window into the remote framebuffer, origin top-left. */
    public float u0;
    public float u1 = 1.0F;
    public float v0;
    public float v1 = 1.0F;

    public boolean empty() {
        return this.a1 - this.a0 <= 1.0E-4F || this.b1 - this.b0 <= 1.0E-4F;
    }
}
