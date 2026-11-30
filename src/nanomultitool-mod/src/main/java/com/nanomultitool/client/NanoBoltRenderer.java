package com.nanomultitool.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.nanomultitool.entity.NanoBoltEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class NanoBoltRenderer extends EntityRenderer<NanoBoltEntity> {
    public NanoBoltRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(NanoBoltEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light) {
        Vec3 vel = entity.getDeltaMovement();
        float moveYaw = (float) (Mth.atan2(vel.x, vel.z) * Mth.RAD_TO_DEG);
        float horiz = (float) Math.sqrt(vel.x * vel.x + vel.z * vel.z);
        float movePitch = (float) (-Mth.atan2(vel.y, horiz) * Mth.RAD_TO_DEG);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(moveYaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(movePitch));

        float r = entity.isMega() ? 0.085F : 0.052F;
        float len = entity.isMega() ? 0.72F : 0.45F;

        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(com.nanomultitool.NanoMultiToolMod.id("textures/entity/nano_crimson.png")));
        PoseStack.Pose p = poseStack.last();
        Matrix4f m = p.pose();
        // Crossed glowing crimson laser bolt blades
        for (int pass = 0; pass < 2; pass++) {
            float rx = pass == 0 ? r : 0.0F;
            float ry = pass == 0 ? 0.0F : r;
            vc.addVertex(m, -rx, -ry, -len).setColor(255, 28, 42, 240).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(p, 0, 1, 0);
            vc.addVertex(m, rx, ry, -len).setColor(255, 28, 42, 240).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(p, 0, 1, 0);
            vc.addVertex(m, rx, ry, len).setColor(255, 165, 165, 255).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(p, 0, 1, 0);
            vc.addVertex(m, -rx, -ry, len).setColor(255, 165, 165, 255).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(p, 0, 1, 0);
        }

        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(NanoBoltEntity entity) {
        return com.nanomultitool.NanoMultiToolMod.id("textures/entity/nano_crimson.png");
    }
}
