package dev.mcterm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.mcterm.block.MonitorBlock;
import dev.mcterm.block.MonitorBlockEntity;
import dev.mcterm.client.ComputerFeed;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Paints the live framebuffer of the remote desktop onto the front panel of a monitor block.
 *
 * <p>A block joins the biggest rectangle of monitors that matches its facing, so a row of two
 * blocks is one wide screen, a 2x2 square is one big screen and so on (up to {@value #MAX_W} wide
 * and {@value #MAX_H} tall). The picture is stretched over that rectangle without any frame inset and
 * every block only draws the piece that falls inside its own face, which needs no master/slave
 * bookkeeping. The neck and the foot of a free standing monitor are part of the block model, not
 * something this renderer draws.
 */
public class MonitorRenderer implements BlockEntityRenderer<MonitorBlockEntity, MonitorRenderState> {
    /** Widest monitor wall that is treated as one screen. */
    public static final int MAX_W = 4;

    /** Live limit for one group: an advanced GPU unlocks a wider/taller wall. */
    public static int LIMIT_W = MAX_W;

    /** Tallest monitor wall that is treated as one screen. */
    public static int LIMIT_H = 3;

    private static final int FULL_BRIGHT = 15728880;
    /** The panel is 3 px deep, so its front face sits 1/16 out in front of the block centre. */
    public static final float PANEL_DEPTH = 1.0F / 16.0F;
    /** How far the picture floats in front of the panel so it wins the depth test against the model. */
    public static final float EPS = 0.0025F;
    /**
     * The picture is stretched over the whole panel, so it strictly covers the block face instead of
     * leaving black bars above and below it. {@code -Dmccomputer.letterbox=true} restores the old
     * aspect-keeping behaviour for anyone who prefers an undistorted desktop.
     */
    private static final boolean STRETCH = !Boolean.getBoolean("mccomputer.letterbox");
    /** How far a picture piece reaches past a shared edge inside a group, to seal raster cracks. */
    private static final float SEAM_OVERLAP = 0.015F;
    /** The block model puts a neck and a foot below the panel, so the screen starts above them. */
    public static final float PANEL_Y0 = 2.0F / 16.0F;
    public static final float PANEL_Y1 = 1.0F;
    /** The block texture is used as a flat dark colour for the chassis behind a group picture. */
    public static final Identifier FRAME_TEXTURE =
            Identifier.fromNamespaceAndPath(dev.mcterm.McComputerMod.MOD_ID, "textures/block/monitor.png");
    /** Shown on monitors that are unbound, or whose computer is broken / not assembled yet. */
    public static final Identifier NO_SIGNAL_TEXTURE =
            Identifier.fromNamespaceAndPath(dev.mcterm.McComputerMod.MOD_ID, "textures/block/monitor_nosignal.png");
    /** Shown when the computer is assembled but the desk has no power. */
    public static final Identifier NO_POWER_TEXTURE =
            Identifier.fromNamespaceAndPath(dev.mcterm.McComputerMod.MOD_ID, "textures/block/monitor_nopower.png");

    /** Rectangle of monitors this block belongs to, plus this block's place in it. */
    public record Group(int cols, int rows, int col, int row) {
        public boolean freeStanding() {
            return this.cols == 1 && this.rows == 1;
        }
    }

    /** Where the picture sits inside a group rectangle, in group coordinates (blocks). */
    public record Layout(float imgW, float imgH, float offX, float offY) {
    }

    public MonitorRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public MonitorRenderState createRenderState() {
        return new MonitorRenderState();
    }

    @Override
    public void extractRenderState(MonitorBlockEntity blockEntity, MonitorRenderState state, float partialTicks,
                                   Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        BlockState blockState = blockEntity.getBlockState();
        state.facing = blockState.hasProperty(MonitorBlock.FACING)
                ? blockState.getValue(MonitorBlock.FACING)
                : Direction.NORTH;
        state.signal = blockEntity.signal();
        state.computerName = blockEntity.computerName();

        Level level = blockEntity.getLevel();
        BlockPos pos = blockEntity.getBlockPos();
        Group group = groupOf(level, pos, state.facing);
        state.standVisible = group.freeStanding();

        // Only a monitor linked to an assembled computer gets a stream; everything else shows the
        // no-signal pattern, which is what makes the assembly step matter.
        ComputerFeed feed = null;
        if (state.signal == MonitorBlockEntity.SIGNAL_LIVE) {
            feed = ComputerFeed.defaultFeed();
            feed.markUsed();
            feed.ensureConnected();
            feed.syncTexture();
            feed.pump();
        }
        state.connected = feed != null && feed.isConnected() && feed.texW() > 0 && feed.texH() > 0;
        if (state.connected) {
            state.texture = feed.textureId();
            fitWindow(state, group, layoutOf(group.cols(), group.rows(), feed.texW(), feed.texH()));
        } else {
            state.texture = state.signal == MonitorBlockEntity.SIGNAL_UNPOWERED ? NO_POWER_TEXTURE : NO_SIGNAL_TEXTURE;
            // A 16:9 test pattern letterboxes exactly like a real desktop would.
            fitWindow(state, group, layoutOf(group.cols(), group.rows(), 16, 9));
        }
    }

    // --------------------------------------------------------------- grouping

    /**
     * Works out which monitor rectangle this block belongs to.
     *
     * <p>Every block of one blob must derive the same rectangle, otherwise neighbouring blocks
     * draw different windows of the picture (that is the "two screens on the left, a gap on the
     * right" bug). So instead of searching rectangles around this block, walk to the blob's
     * north-west corner first and grow from there -- same anchor for every block.
     */
    /**
     * Group of the monitor at {@code pos}: the server already computed it and pushed it with the
     * block entity, so the renderer usually just reads the numbers. {@link #findGroup} stays as a
     * fallback for the single frame between chunk load and the first synced block entity.
     */
    private static Group groupOf(Level level, BlockPos pos, Direction facing) {
        if (level != null && level.getBlockEntity(pos) instanceof MonitorBlockEntity be && be.groupCols() > 0) {
            return new Group(be.groupCols(), be.groupRows(), be.groupCol(), be.groupRow());
        }
        return level != null ? findGroup(level, pos, facing) : new Group(1, 1, 0, 0);
    }

    public static Group findGroup(Level level, BlockPos pos, Direction facing) {
        Direction right = facing.getCounterClockWise();

        BlockPos anchor = pos;
        for (int guard = 0; guard < LIMIT_W + LIMIT_H; guard++) {
            BlockPos west = anchor.relative(right, -1);
            if (isMonitor(level, west, facing)) {
                anchor = west;
                continue;
            }
            BlockPos above = anchor.above(1);
            if (isMonitor(level, above, facing)) {
                anchor = above;
                continue;
            }
            break;
        }

        // Bounding box of the blob, measured from the anchor. Using a box (instead of insisting on
        // a full rectangle) keeps every block of the same blob -- L and T shapes included -- in one
        // screen, so they never draw two different windows of the picture.
        int cols = 0;
        for (int col = 0; col < LIMIT_W; col++) {
            boolean any = false;
            for (int row = 0; row < LIMIT_H; row++) {
                any |= isMonitor(level, anchor.relative(right, col).below(row), facing);
            }
            if (!any) {
                break;
            }
            cols = col + 1;
        }
        int rows = 0;
        for (int row = 0; row < LIMIT_H; row++) {
            boolean any = false;
            for (int col = 0; col < cols; col++) {
                any |= isMonitor(level, anchor.relative(right, col).below(row), facing);
            }
            if (!any) {
                break;
            }
            rows = row + 1;
        }

        // Where does this block sit inside the box? Ask the box instead of walking back from
        // {@code pos}: a block whose anchor is up-and-to-the-side cannot be found by a pure
        // westwards walk, and used to fall out of its own group.
        int col = -1;
        int above = -1;
        for (int c = 0; c < cols && col < 0; c++) {
            for (int r = 0; r < rows; r++) {
                if (anchor.relative(right, c).below(r).equals(pos)) {
                    col = c;
                    above = r;
                    break;
                }
            }
        }
        int row = rows - 1 - above;
        if (col < 0 || above < 0 || row < 0) {
            return new Group(1, 1, 0, 0);
        }
        return new Group(cols, rows, col, row);
    }

    private static boolean isMonitor(Level level, BlockPos pos, Direction facing) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof MonitorBlock && state.getValue(MonitorBlock.FACING) == facing;
    }

    /**
     * Where the picture sits inside the group, in group coordinates. A lone monitor only covers the
     * panel band of its model (the neck and the foot live below it), a group covers its whole
     * rectangle so the wall stays seamless. The picture has no frame inset: it covers its area
     * completely, which is what "閾烘弧" means on screen.
     */
    public static Layout layoutOf(int cols, int rows, int texW, int texH) {
        boolean single = cols == 1 && rows == 1;
        float left = 0.0F;
        float right = cols;
        float bottom = single ? PANEL_Y0 : 0.0F;
        float top = single ? PANEL_Y1 : rows;
        float availW = Math.max(1.0E-3F, right - left);
        float availH = Math.max(1.0E-3F, top - bottom);
        if (STRETCH) {
            return new Layout(availW, availH, left, bottom);
        }
        float aspect = texW / (float) texH;
        float imgW;
        float imgH;
        if (aspect > availW / availH) {
            imgW = availW;
            imgH = availW / aspect;
        } else {
            imgH = availH;
            imgW = availH * aspect;
        }
        return new Layout(imgW, imgH,
                left + (availW - imgW) * 0.5F,
                bottom + (availH - imgH) * 0.5F);
    }

    /**
     * World position of the lower left corner of the picture, on the panel's front plane.
     * Used by {@link MonitorControlScreen} to map the mouse onto the remote framebuffer.
     */
    public static Vec3 pictureOrigin(BlockPos anchorPos, Direction facing, Group group, Layout layout) {
        Direction right = facing.getCounterClockWise();
        double cx = anchorPos.getX() + 0.5D;
        double cy = anchorPos.getY() + 0.5D;
        double cz = anchorPos.getZ() + 0.5D;
        double out = PANEL_DEPTH + EPS;
        double gx = cx - right.getStepX() * 0.5D;
        double gy = cy - (group.rows() - 0.5D);
        double gz = cz - right.getStepZ() * 0.5D;
        return new Vec3(
                gx + right.getStepX() * layout.offX() + facing.getStepX() * out,
                gy + layout.offY(),
                gz + right.getStepZ() * layout.offX() + facing.getStepZ() * out);
    }

    /** Anchor (top left) block of a group that contains {@code pos}. */
    public static BlockPos anchorOf(BlockPos pos, Direction facing, Group group) {
        return pos.relative(facing.getCounterClockWise(), -group.col()).above(group.rows() - 1 - group.row());
    }

    private static void fitWindow(MonitorRenderState state, Group group, Layout layout) {
        float[] piece = slice(group.cols(), group.rows(), group.col(), group.row(), layout);
        if (piece == null) {
            state.a0 = 0.0F;
            state.a1 = 0.0F;
            state.b0 = 0.0F;
            state.b1 = 0.0F;
            return;
        }
        state.a0 = piece[0];
        state.a1 = piece[1];
        state.b0 = piece[2];
        state.b1 = piece[3];
        state.u0 = piece[4];
        state.u1 = piece[5];
        state.v0 = piece[6];
        state.v1 = piece[7];
    }

    /**
     * Visible piece of the picture inside one block of a {@code cols x rows} group, returned as
     * {@code {a0, a1, b0, b1, u0, u1, v0, v1}} in this block's own face coordinates, or {@code null}
     * when the block would draw nothing at all.
     *
     * <p>Shared with the 3x3 big monitor, which is the same problem with a fixed group size: every
     * block draws exactly its slice of one picture, never its own copy of the whole picture.
     */
    public static float @Nullable [] slice(int cols, int rows, int col, int row, Layout layout) {
        float offsetX = layout.offX();
        float offsetY = layout.offY();
        float imgW = layout.imgW();
        float imgH = layout.imgH();

        // The block face is the picture: no frame inset at all, so the picture reaches the very edge
        // of every block and the whole group reads as one edge-to-edge screen.
        float cellX0 = col;
        float cellX1 = col + 1;
        float cellY0 = row;
        float cellY1 = row + 1;
        // Neighbouring block quads share an edge; rasterisation can leave a one pixel crack there
        // that shows the dark block model through the picture, so each piece reaches slightly past
        // the shared edge. Inside the group only, never into the frame.
        float x0 = Math.max(offsetX, cellX0 - (col > 0 ? SEAM_OVERLAP : 0.0F));
        float x1 = Math.min(offsetX + imgW, cellX1 + (col < cols - 1 ? SEAM_OVERLAP : 0.0F));
        float y0 = Math.max(offsetY, cellY0 - (row > 0 ? SEAM_OVERLAP : 0.0F));
        float y1 = Math.min(offsetY + imgH, cellY1 + (row < rows - 1 ? SEAM_OVERLAP : 0.0F));
        if (x1 - x0 <= 1.0E-4F || y1 - y0 <= 1.0E-4F) {
            return null;
        }
        float top = offsetY + imgH;
        return new float[]{
                x0 - col, x1 - col,
                y0 - row, y1 - row,
                (x0 - offsetX) / imgW, (x1 - offsetX) / imgW,
                (top - y1) / imgH, (top - y0) / imgH};
    }

    // --------------------------------------------------------------- drawing

    private static final java.util.concurrent.atomic.AtomicLong DEBUG_SUBMIT = new java.util.concurrent.atomic.AtomicLong();

    @Override
    public void submit(MonitorRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        long n = DEBUG_SUBMIT.incrementAndGet();
        if (n % 6000 == 1) {
            dev.mcterm.McComputerMod.LOGGER.info(
                    "[mccomputer] monitor submit #{} signal={} pc={} live={} tex={} facing={} stand={} face=[{},{}]x[{},{}]",
                    n, state.signal, state.computerName, state.connected, state.texture, state.facing,
                    state.standVisible, state.a0, state.a1, state.b0, state.b1);
        }
        Direction facing = state.facing;
        Direction right = facing.getCounterClockWise();
        // Panel front plane, nudged out just enough to win the depth test against the block model.
        float offX = facing.getStepX() * (PANEL_DEPTH + EPS);
        float offZ = facing.getStepZ() * (PANEL_DEPTH + EPS);
        float rx = right.getStepX();
        float rz = right.getStepZ();
        float nx = facing.getStepX();
        float nz = facing.getStepZ();

        if (!state.standVisible) {
            // The model of a group member is the bare panel, but the picture of a group spans the
            // whole rectangle: fill the part of the face the panel does not cover with the same dark
            // chassis so the wall reads as one continuous monitor.
            RenderType chassisType = RenderTypes.entityCutout(FRAME_TEXTURE);
            float chassisOffX = facing.getStepX() * (PANEL_DEPTH + EPS * 0.5F);
            float chassisOffZ = facing.getStepZ() * (PANEL_DEPTH + EPS * 0.5F);
            collector.submitCustomGeometry(poseStack, chassisType, (pose, buffer) ->
                    flatQuad(buffer, pose, 0.0F, 1.0F, 0.0F, 1.0F,
                            chassisOffX, chassisOffZ, rx, rz, nx, nz));
        }
        if (state.texture == null || state.empty()) {
            return;
        }
        // Cutout (not translucent): an opaque, unlit face that never depends on the
        // improved-transparency sorting path, and discards nothing because pump() forces alpha 255.
        RenderType type = RenderTypes.entityCutout(state.texture);
        collector.submitCustomGeometry(poseStack, type, (pose, buffer) -> {
            float x00 = 0.5F + offX + rx * (state.a0 - 0.5F);
            float z00 = 0.5F + offZ + rz * (state.a0 - 0.5F);
            float x10 = 0.5F + offX + rx * (state.a1 - 0.5F);
            float z10 = 0.5F + offZ + rz * (state.a1 - 0.5F);
            vertex(buffer, pose, x00, state.b0, z00, state.u0, state.v1, nx, nz);
            vertex(buffer, pose, x10, state.b0, z10, state.u1, state.v1, nx, nz);
            vertex(buffer, pose, x10, state.b1, z10, state.u1, state.v0, nx, nz);
            vertex(buffer, pose, x00, state.b1, z00, state.u0, state.v0, nx, nz);
        });
    }

    /** Flat quad in the panel plane, used for the chassis behind a group picture. */
    private static void flatQuad(VertexConsumer buffer, PoseStack.Pose pose,
                                  float a0, float a1, float b0, float b1,
                                  float offX, float offZ, float rx, float rz, float nx, float nz) {
        float u = 0.03F;
        float v = 0.97F;
        float x0 = 0.5F + offX + rx * a0;
        float z0 = 0.5F + offZ + rz * a0;
        float x1 = 0.5F + offX + rx * a1;
        float z1 = 0.5F + offZ + rz * a1;
        vertex(buffer, pose, x0, b0, z0, u, v, nx, nz);
        vertex(buffer, pose, x1, b0, z1, u, v, nx, nz);
        vertex(buffer, pose, x1, b1, z1, u, v, nx, nz);
        vertex(buffer, pose, x0, b1, z0, u, v, nx, nz);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose,
                               float x, float y, float z, float u, float v,
                               float nx, float nz) {
        buffer.addVertex(pose, x, y, z)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(FULL_BRIGHT)
                .setNormal(pose, nx, 0.0F, nz);
    }
}
