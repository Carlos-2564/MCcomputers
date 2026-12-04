package dev.mcterm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.mcterm.block.BigMonitorBlock;
import dev.mcterm.block.BigMonitorBlockEntity;
import dev.mcterm.block.MonitorBlockEntity;
import java.util.concurrent.atomic.AtomicLong;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Draws one cell of the 3x3 big monitor: every cell paints exactly its 1/9 slice of the same picture,
 * so the nine block faces read as one single screen with no master/slave bookkeeping in the renderer.
 */
public class BigMonitorRenderer implements BlockEntityRenderer<BigMonitorBlockEntity, BigMonitorRenderState> {
    private static final int FULL_BRIGHT = 15728880;
    private static final AtomicLong DEBUG_SUBMIT = new AtomicLong();

    public BigMonitorRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public BigMonitorRenderState createRenderState() {
        return new BigMonitorRenderState();
    }

    @Override
    public void extractRenderState(BigMonitorBlockEntity blockEntity, BigMonitorRenderState state, float partialTicks,
                                   Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        BlockState blockState = blockEntity.getBlockState();
        state.facing = blockState.hasProperty(BigMonitorBlock.FACING)
                ? blockState.getValue(BigMonitorBlock.FACING)
                : Direction.NORTH;
        state.signal = blockEntity.signal();
        state.computerName = blockEntity.computerName();
        state.cols = Math.max(1, blockEntity.groupCols());
        state.rows = Math.max(1, blockEntity.groupRows());
        state.col = Math.max(0, Math.min(state.cols - 1, blockEntity.groupCol()));
        state.row = Math.max(0, Math.min(state.rows - 1, blockEntity.groupRow()));

        ComputerFeed feed = null;
        if (state.signal == MonitorBlockEntity.SIGNAL_LIVE) {
            feed = ComputerFeed.defaultFeed();
            feed.markUsed();
            feed.ensureConnected();
            feed.syncTexture();
            // Only the master cell pumps: the other eight see the same texture and would only add
            // eight more upload attempts per frame.
            if (isMaster(blockEntity)) {
                feed.pump();
            }
        }
        state.connected = feed != null && feed.isConnected() && feed.texW() > 0 && feed.texH() > 0;
        int texW = 16;
        int texH = 9;
        if (state.connected) {
            state.texture = feed.textureId();
            texW = feed.texW();
            texH = feed.texH();
        } else {
            state.texture = state.signal == MonitorBlockEntity.SIGNAL_UNPOWERED
                    ? MonitorRenderer.NO_POWER_TEXTURE
                    : MonitorRenderer.NO_SIGNAL_TEXTURE;
        }
        float[] piece = MonitorRenderer.slice(state.cols, state.rows, state.col, state.row,
                MonitorRenderer.layoutOf(state.cols, state.rows, texW, texH));
        if (piece == null) {
            state.a1 = 0.0F;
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

    private static boolean isMaster(BigMonitorBlockEntity blockEntity) {
        Level level = blockEntity.getLevel();
        BlockPos pos = blockEntity.getBlockPos();
        return level != null && pos.equals(blockEntity.masterAnchor());
    }

    @Override
    public void submit(BigMonitorRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
                       CameraRenderState camera) {
        long n = DEBUG_SUBMIT.incrementAndGet();
        if (n % 6000 == 1) {
            dev.mcterm.McComputerMod.LOGGER.info(
                    "[mccomputer] big monitor submit #{} signal={} pc={} live={} tex={} cell=({},{}) of {}x{} face=[{},{}]x[{},{}]",
                    n, state.signal, state.computerName, state.connected, state.texture,
                    state.col, state.row, state.cols, state.rows, state.a0, state.a1, state.b0, state.b1);
        }
        if (state.texture == null || state.empty()) {
            return;
        }
        Direction facing = state.facing;
        Direction right = facing.getCounterClockWise();
        float offX = facing.getStepX() * (MonitorRenderer.PANEL_DEPTH + MonitorRenderer.EPS);
        float offZ = facing.getStepZ() * (MonitorRenderer.PANEL_DEPTH + MonitorRenderer.EPS);
        float rx = right.getStepX();
        float rz = right.getStepZ();
        float nx = facing.getStepX();
        float nz = facing.getStepZ();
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
