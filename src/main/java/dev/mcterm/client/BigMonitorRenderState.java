package dev.mcterm.client;

import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;

/** Per-frame data for one cell of the 3x3 big monitor. */
public class BigMonitorRenderState extends net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState {
    public boolean connected;
    /** {@code MonitorBlockEntity.SIGNAL_*} copied from the block entity. */
    public int signal;
    public String computerName = "";
    public net.minecraft.resources.@org.jspecify.annotations.Nullable Identifier texture;
    public Direction facing = Direction.NORTH;
    /** Place of this cell inside the 3x3 grid (0,0 is the lower left cell). */
    public int col;
    public int row;
    public int cols = 3;
    public int rows = 3;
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
