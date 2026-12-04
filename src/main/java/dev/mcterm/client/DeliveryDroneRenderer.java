package dev.mcterm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.mcterm.McComputerMod;
import dev.mcterm.entity.DeliveryDrone;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Draws the delivery drone as a small quad-copter: chassis, four arms with spinning rotors and the
 * ordered part dangling underneath in a crate.
 *
 * <p>Everything is submitted through custom geometry with {@link RenderTypes#entityCutout} (which does
 * not cull), so the boxes stay visible from any angle.
 */
public class DeliveryDroneRenderer extends EntityRenderer<DeliveryDrone, DeliveryDroneRenderer.DroneRenderState> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(McComputerMod.MOD_ID, "textures/entity/delivery_drone.png");
    private static final RenderType RENDER_TYPE = RenderTypes.entityCutout(TEXTURE);

    // the atlas is 32x32; these are the regions inside it
    private static final float BODY_U0 = 0.0F;
    private static final float BODY_V0 = 0.0F;
    private static final float BODY_U1 = 0.5F;
    private static final float BODY_V1 = 0.5F;
    private static final float CRATE_U0 = 0.5F;
    private static final float CRATE_V0 = 0.0F;
    private static final float CRATE_U1 = 1.0F;
    private static final float CRATE_V1 = 0.5F;
    private static final float ROTOR_U0 = 0.0F;
    private static final float ROTOR_V0 = 0.5F;
    private static final float ROTOR_U1 = 0.5F;
    private static final float ROTOR_V1 = 1.0F;
    private static final float ARM_U0 = 0.5F;
    private static final float ARM_V0 = 0.5F;
    private static final float ARM_U1 = 1.0F;
    private static final float ARM_V1 = 1.0F;

    public DeliveryDroneRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.5F;
        this.shadowStrength = 0.4F;
    }

    @Override
    public DroneRenderState createRenderState() {
        return new DroneRenderState();
    }

    @Override
    public void extractRenderState(DeliveryDrone entity, DroneRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.yaw = Mth.lerp(partialTicks, entity.yRotO, entity.getYRot());
        state.rotorAngle = (state.ageInTicks * 55.0F) % 360.0F;
        state.phase = entity.phase();
    }

    @Override
    public void submit(DroneRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
                       CameraRenderState camera) {
        poseStack.pushPose();
        if (state.phase == 1) {
            // holding station in front of the player: a slow bob and sway make it read as hovering
            poseStack.translate(Mth.cos(state.ageInTicks * 0.32F) * 0.03F,
                    Mth.sin(state.ageInTicks * 0.45F) * 0.05F, 0.0F);
        }
        poseStack.rotateDegrees(Axis.YP, 180.0F - state.yaw);
        int light = state.lightCoords;

        collector.submitCustomGeometry(poseStack, RENDER_TYPE, (pose, buffer) -> {
            // chassis
            box(buffer, pose, light, -0.17F, -0.05F, -0.17F, 0.17F, 0.13F, 0.17F, BODY_U0, BODY_V0, BODY_U1, BODY_V1);

            // arms, one per corner
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sz = -1; sz <= 1; sz += 2) {
                    box(buffer, pose, light,
                            sx > 0 ? 0.10F : -0.38F, 0.02F, sz * 0.06F - 0.035F,
                            sx > 0 ? 0.38F : -0.10F, 0.08F, sz * 0.06F + 0.035F,
                            ARM_U0, ARM_V0, ARM_U1, ARM_V1);
                    box(buffer, pose, light,
                            sx * 0.06F - 0.035F, 0.02F, sz > 0 ? 0.10F : -0.38F,
                            sx * 0.06F + 0.035F, 0.08F, sz > 0 ? 0.38F : -0.10F,
                            ARM_U0, ARM_V0, ARM_U1, ARM_V1);
                }
            }

            // the crate with the ordered part, hanging under the chassis
            box(buffer, pose, light, -0.13F, -0.30F, -0.13F, 0.13F, -0.07F, 0.13F,
                    CRATE_U0, CRATE_V0, CRATE_U1, CRATE_V1);
        });

        // rotors spin, so they get their own pose each
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                poseStack.pushPose();
                poseStack.translate(sx * 0.30F, 0.12F, sz * 0.30F);
                poseStack.rotateDegrees(Axis.YP, state.rotorAngle * sx * sz);
                collector.submitCustomGeometry(poseStack, RENDER_TYPE,
                        (pose, buffer) -> rotor(buffer, pose, light));
                poseStack.popPose();
            }
        }

        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    /** A flat quad for the spinning rotor blades. */
    private static void rotor(VertexConsumer buffer, PoseStack.Pose pose, int light) {
        float half = 0.19F;
        vertex(buffer, pose, light, -half, 0.0F, -half, ROTOR_U0, ROTOR_V0, 0.0F, 1.0F, 0.0F);
        vertex(buffer, pose, light, -half, 0.0F, half, ROTOR_U0, ROTOR_V1, 0.0F, 1.0F, 0.0F);
        vertex(buffer, pose, light, half, 0.0F, half, ROTOR_U1, ROTOR_V1, 0.0F, 1.0F, 0.0F);
        vertex(buffer, pose, light, half, 0.0F, -half, ROTOR_U1, ROTOR_V0, 0.0F, 1.0F, 0.0F);
    }

    private static void box(VertexConsumer buffer, PoseStack.Pose pose, int light,
                           float x0, float y0, float z0, float x1, float y1, float z1,
                           float u0, float v0, float u1, float v1) {
        // up
        quad(buffer, pose, light, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, u0, v0, u1, v1, 0, 1, 0);
        // down
        quad(buffer, pose, light, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, u0, v0, u1, v1, 0, -1, 0);
        // north
        quad(buffer, pose, light, x0, y1, z0, x1, y1, z0, x1, y0, z0, x0, y0, z0, u0, v0, u1, v1, 0, 0, -1);
        // south
        quad(buffer, pose, light, x1, y1, z1, x0, y1, z1, x0, y0, z1, x1, y0, z1, u0, v0, u1, v1, 0, 0, 1);
        // west
        quad(buffer, pose, light, x0, y1, z1, x0, y1, z0, x0, y0, z0, x0, y0, z1, u0, v0, u1, v1, -1, 0, 0);
        // east
        quad(buffer, pose, light, x1, y1, z0, x1, y1, z1, x1, y0, z1, x1, y0, z0, u0, v0, u1, v1, 1, 0, 0);
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose pose, int light,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float u0, float v0, float u1, float v1,
                             float nx, float ny, float nz) {
        vertex(buffer, pose, light, ax, ay, az, u0, v1, nx, ny, nz);
        vertex(buffer, pose, light, bx, by, bz, u1, v1, nx, ny, nz);
        vertex(buffer, pose, light, cx, cy, cz, u1, v0, nx, ny, nz);
        vertex(buffer, pose, light, dx, dy, dz, u0, v0, nx, ny, nz);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, int light,
                               float x, float y, float z, float u, float v,
                               float nx, float ny, float nz) {
        buffer.addVertex(pose, x, y, z)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, nx, ny, nz);
    }

    /** The yaw, the rotor phase and whether the drone is holding station are all the renderer needs. */
    public static class DroneRenderState extends EntityRenderState {
        public float yaw;
        public float rotorAngle;
        public int phase;
    }
}
