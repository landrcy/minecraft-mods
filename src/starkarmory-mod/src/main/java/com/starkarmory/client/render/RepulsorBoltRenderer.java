package com.starkarmory.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.starkarmory.StarkArmoryMod;
import com.starkarmory.entity.RepulsorBoltEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/**
 * Renders glowing cyan-white plasma bolts for Mark 46 Repulsor Blasts & Mark 50 Crab Cannon energy shots.
 */
public class RepulsorBoltRenderer extends EntityRenderer<RepulsorBoltEntity, RepulsorBoltRenderer.BoltRenderState> {
    private static final Identifier GLOW_TEX = Identifier.fromNamespaceAndPath(
            StarkArmoryMod.MOD_ID, "textures/particle/repulsor_spark_0.png");

    public RepulsorBoltRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public BoltRenderState createRenderState() {
        return new BoltRenderState();
    }

    @Override
    public void extractRenderState(RepulsorBoltEntity entity, BoltRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.explosive = entity.isExplosive();
        Vec3 vel = entity.getDeltaMovement();
        state.yaw = (float) Math.toDegrees(Math.atan2(vel.x, vel.z));
        state.pitch = (float) Math.toDegrees(Math.atan2(vel.y, Math.sqrt(vel.x * vel.x + vel.z * vel.z)));
    }

    @Override
    public void submit(BoltRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.0f, 0.16f, 0.0f);
        poseStack.rotateDegrees(Axis.YP, state.yaw);
        poseStack.rotateDegrees(Axis.XP, -state.pitch);

        float radius = state.explosive ? 0.18f : 0.11f;
        float length = state.explosive ? 1.15f : 0.85f;

        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(GLOW_TEX), (pose, vc) -> {
            drawBoltCube(pose, vc, radius, length, state.explosive ? 88 : 64, 232, 255, 195);
            drawBoltCube(pose, vc, radius * 0.55f, length * 0.85f, 245, 255, 255, 255);
        });
        poseStack.popPose();
    }

    private static void drawBoltCube(PoseStack.Pose pose, VertexConsumer vc, float r, float l, int cr, int cg, int cb, int ca) {
        float hl = l * 0.5f;
        // 4 side planes along velocity Z axis
        float[][] side = {{-r, -r}, {r, -r}, {r, r}, {-r, r}};
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            vc.addVertex(pose, side[i][0], side[i][1], -hl).setColor(cr, cg, cb, ca).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, side[j][0], side[j][1], -hl).setColor(cr, cg, cb, ca).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, side[j][0], side[j][1], hl).setColor(cr, cg, cb, ca).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, side[i][0], side[i][1], hl).setColor(cr, cg, cb, ca).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        }
    }

    public static class BoltRenderState extends EntityRenderState {
        public boolean explosive;
        public float yaw;
        public float pitch;
    }
}
