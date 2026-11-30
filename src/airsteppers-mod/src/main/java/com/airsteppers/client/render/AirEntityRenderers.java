package com.airsteppers.client.render;

import com.airsteppers.AirSteppersMod;
import com.airsteppers.entity.ExtractedSoulEntity;
import com.airsteppers.entity.ThrownWindBlockEntity;
import com.airsteppers.entity.WindBlastEntity;
import com.airsteppers.entity.WindSliceEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Upgraded GPU-shader translucent wind renderers using RenderType.breezeWind,
 * RenderType.energySwirl, and RenderType.entityTranslucentEmissive for live flowing wind streaks.
 */
public final class AirEntityRenderers {
    public static final ResourceLocation WIND_FX_TEX = AirSteppersMod.id("textures/entity/wind_effects.png");
    public static final ResourceLocation WIND_FLOW_TEX = AirSteppersMod.id("textures/entity/wind_swirl_flow.png");

    private AirEntityRenderers() {
    }

    public static void addQuadUV(
            VertexConsumer vc,
            PoseStack.Pose pose,
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            int r, int g, int b, int a
    ) {
        Matrix4f m = pose.pose();
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v0)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a).setUv(u1, v1)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(m, x2, y2, z2).setColor(r, g, b, a).setUv(u2, v2)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(m, x3, y3, z3).setColor(r, g, b, a).setUv(u3, v3)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        // Backface for clean double-sided translucent wind ribbons
        vc.addVertex(m, x3, y3, z3).setColor(r, g, b, a).setUv(u3, v3)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, -1, 0);
        vc.addVertex(m, x2, y2, z2).setColor(r, g, b, a).setUv(u2, v2)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, -1, 0);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a).setUv(u1, v1)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, -1, 0);
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v0)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, -1, 0);
    }

    public static void addQuad(
            VertexConsumer vc,
            PoseStack.Pose pose,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            int r, int g, int b, int a
    ) {
        addQuadUV(vc, pose,
                x0, y0, z0, 0.0F, 0.0F,
                x1, y1, z1, 1.0F, 0.0F,
                x2, y2, z2, 1.0F, 1.0F,
                x3, y3, z3, 0.0F, 1.0F,
                r, g, b, a);
    }

    public static void drawGlowingBox(PoseStack poseStack, VertexConsumer vc, float hx, float hy, float hz, int r, int g, int b, int a) {
        PoseStack.Pose p = poseStack.last();
        addQuad(vc, p, -hx, -hy, hz, hx, -hy, hz, hx, hy, hz, -hx, hy, hz, r, g, b, a);
        addQuad(vc, p, hx, -hy, -hz, -hx, -hy, -hz, -hx, hy, -hz, hx, hy, -hz, r, g, b, a);
        addQuad(vc, p, -hx, -hy, -hz, -hx, -hy, hz, -hx, hy, hz, -hx, hy, -hz, r, g, b, a);
        addQuad(vc, p, hx, -hy, hz, hx, -hy, -hz, hx, hy, -hz, hx, hy, hz, r, g, b, a);
        addQuad(vc, p, -hx, hy, hz, hx, hy, hz, hx, hy, -hz, -hx, hy, -hz, r, g, b, a);
        addQuad(vc, p, -hx, -hy, -hz, hx, -hy, -hz, hx, -hy, hz, -hx, -hy, hz, r, g, b, a);
    }

    /** Smooth curved spinning wind ribbon ring with continuous UV flow for RenderType.breezeWind. */
    public static void drawSpinningRing(PoseStack poseStack, VertexConsumer vc, float radius, float thickness, int segs, int r, int g, int b, int a) {
        PoseStack.Pose p = poseStack.last();
        for (int i = 0; i < segs; i++) {
            float u0 = i / (float) segs;
            float u1 = (i + 1) / (float) segs;
            float a0 = u0 * Mth.TWO_PI;
            float a1 = u1 * Mth.TWO_PI;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            float rIn = Math.max(0.01F, radius - thickness);
            addQuadUV(vc, p,
                    c0 * rIn, 0, s0 * rIn, u0 * 2.0F, 0.0F,
                    c0 * radius, 0, s0 * radius, u0 * 2.0F, 1.0F,
                    c1 * radius, 0, s1 * radius, u1 * 2.0F, 1.0F,
                    c1 * rIn, 0, s1 * rIn, u1 * 2.0F, 0.0F,
                    r, g, b, a);
        }
    }

    public static final class WindBlastRenderer extends EntityRenderer<WindBlastEntity> {
        public WindBlastRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public void render(WindBlastEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light) {
            float t = entity.tickCount + partialTick;
            float scale = entity.isAmplified() ? 1.48F : 1.05F;
            poseStack.pushPose();
            poseStack.scale(scale, scale, scale);

            // Pass 1: Bright luminous white-cyan inner wind core
            VertexConsumer coreVc = buffer.getBuffer(RenderType.entityTranslucentEmissive(WIND_FX_TEX));
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(t * 32.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(t * 21.0F));
            drawGlowingBox(poseStack, coreVc, 0.20F, 0.20F, 0.20F, 248, 254, 255, 230);
            poseStack.popPose();

            // Pass 2: Live scrolling Breeze wind rings swirling around the blast
            VertexConsumer windVc = buffer.getBuffer(RenderType.breezeWind(WIND_FLOW_TEX, (t * 0.09F) % 1.0F, (-t * 0.14F) % 1.0F));
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(-t * 40.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(32.0F));
            drawSpinningRing(poseStack, windVc, 0.48F, 0.18F, 14, 225, 250, 255, 225);
            poseStack.mulPose(Axis.XP.rotationDegrees(86.0F));
            drawSpinningRing(poseStack, windVc, 0.40F, 0.14F, 12, 165, 244, 255, 200);
            poseStack.popPose();

            poseStack.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(WindBlastEntity entity) {
            return WIND_FLOW_TEX;
        }
    }

    public static final class WindSliceRenderer extends EntityRenderer<WindSliceEntity> {
        public WindSliceRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public void render(WindSliceEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light) {
            float t = entity.tickCount + partialTick;
            Vec3 vel = entity.getDeltaMovement();
            float moveYaw = (float) (Mth.atan2(vel.x, vel.z) * Mth.RAD_TO_DEG);
            float horiz = (float) Math.sqrt(vel.x * vel.x + vel.z * vel.z);
            float movePitch = (float) (-Mth.atan2(vel.y, horiz) * Mth.RAD_TO_DEG);

            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(moveYaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(movePitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(entity.getRollAngle()));

            float halfWidth = entity.isAmplified() ? 3.10F : 2.05F;
            float depth = entity.isAmplified() ? 1.55F : 1.05F;
            float thickness = entity.isAmplified() ? 0.28F : 0.19F;

            PoseStack.Pose pose = poseStack.last();
            int segs = 22;

            // Pass 1: Sharp luminous white core blade
            VertexConsumer coreVc = buffer.getBuffer(RenderType.entityTranslucentEmissive(WIND_FX_TEX));
            for (int i = 0; i < segs; i++) {
                float f0 = i / (float) segs;
                float f1 = (i + 1) / (float) segs;
                float u0 = f0 * 2.0F - 1.0F;
                float u1 = f1 * 2.0F - 1.0F;
                float taper0 = Math.max(0.02F, 1.0F - u0 * u0);
                float taper1 = Math.max(0.02F, 1.0F - u1 * u1);

                float x0 = u0 * halfWidth;
                float x1 = u1 * halfWidth;
                float zLead0 = taper0 * depth;
                float zLead1 = taper1 * depth;
                float zMid0 = zLead0 - (0.30F + taper0 * 0.45F);
                float zMid1 = zLead1 - (0.30F + taper1 * 0.45F);

                addQuadUV(coreVc, pose,
                        x0, thickness * 0.45F * taper0, zLead0, f0, 0.0F,
                        x1, thickness * 0.45F * taper1, zLead1, f1, 0.0F,
                        x1, 0.0F, zMid1, f1, 1.0F,
                        x0, 0.0F, zMid0, f0, 1.0F,
                        248, 255, 255, 240);
                addQuadUV(coreVc, pose,
                        x0, -thickness * 0.45F * taper0, zLead0, f0, 0.0F,
                        x1, -thickness * 0.45F * taper1, zLead1, f1, 0.0F,
                        x1, 0.0F, zMid1, f1, 1.0F,
                        x0, 0.0F, zMid0, f0, 1.0F,
                        185, 246, 255, 210);
            }

            // Pass 2: Wide scrolling RenderType.breezeWind shimmering crescent wake!
            VertexConsumer flowVc = buffer.getBuffer(RenderType.breezeWind(WIND_FLOW_TEX, (t * 0.06F) % 1.0F, (-t * 0.18F) % 1.0F));
            for (int i = 0; i < segs; i++) {
                float f0 = i / (float) segs;
                float f1 = (i + 1) / (float) segs;
                float u0 = f0 * 2.0F - 1.0F;
                float u1 = f1 * 2.0F - 1.0F;
                float taper0 = Math.max(0.02F, 1.0F - u0 * u0);
                float taper1 = Math.max(0.02F, 1.0F - u1 * u1);

                float x0 = u0 * halfWidth;
                float x1 = u1 * halfWidth;
                float zLead0 = taper0 * depth;
                float zLead1 = taper1 * depth;
                float zTail0 = zLead0 - (0.75F + taper0 * 1.15F);
                float zTail1 = zLead1 - (0.75F + taper1 * 1.15F);

                addQuadUV(flowVc, pose,
                        x0, thickness * 0.85F * taper0, zLead0 + 0.08F, f0 * 2.0F, 0.0F,
                        x1, thickness * 0.85F * taper1, zLead1 + 0.08F, f1 * 2.0F, 0.0F,
                        x1, 0.0F, zTail1, f1 * 2.0F, 1.0F,
                        x0, 0.0F, zTail0, f0 * 2.0F, 1.0F,
                        205, 248, 255, 215);
                addQuadUV(flowVc, pose,
                        x0, -thickness * 0.85F * taper0, zLead0 + 0.08F, f0 * 2.0F, 0.0F,
                        x1, -thickness * 0.85F * taper1, zLead1 + 0.08F, f1 * 2.0F, 0.0F,
                        x1, 0.0F, zTail1, f1 * 2.0F, 1.0F,
                        x0, 0.0F, zTail0, f0 * 2.0F, 1.0F,
                        145, 240, 255, 195);
            }

            poseStack.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(WindSliceEntity entity) {
            return WIND_FLOW_TEX;
        }
    }

    public static final class ThrownWindBlockRenderer extends EntityRenderer<ThrownWindBlockEntity> {
        private final BlockRenderDispatcher blockRenderer;

        public ThrownWindBlockRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            this.blockRenderer = ctx.getBlockRenderDispatcher();
        }

        @Override
        public void render(ThrownWindBlockEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light) {
            float t = entity.tickCount + partialTick;
            poseStack.pushPose();
            poseStack.translate(0.0, 0.5, 0.0);
            poseStack.mulPose(Axis.YP.rotationDegrees(t * 14.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(t * 11.0F));
            poseStack.translate(-0.5, -0.5, -0.5);
            this.blockRenderer.renderSingleBlock(entity.getBlockState(), poseStack, buffer, light, OverlayTexture.NO_OVERLAY);
            poseStack.popPose();

            // Live scrolling Breeze wind currents gripping the hurled block
            poseStack.pushPose();
            poseStack.translate(0.0, 0.5, 0.0);
            poseStack.mulPose(Axis.YP.rotationDegrees(-t * 28.0F));
            VertexConsumer vc = buffer.getBuffer(RenderType.breezeWind(WIND_FLOW_TEX, (t * 0.08F) % 1.0F, (-t * 0.10F) % 1.0F));
            drawSpinningRing(poseStack, vc, 0.92F, 0.24F, 14, 228, 252, 255, 210);
            poseStack.mulPose(Axis.XP.rotationDegrees(62.0F));
            drawSpinningRing(poseStack, vc, 0.86F, 0.20F, 14, 155, 244, 255, 185);
            poseStack.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(ThrownWindBlockEntity entity) {
            return WIND_FLOW_TEX;
        }
    }

    public static final class ExtractedSoulRenderer extends EntityRenderer<ExtractedSoulEntity> {
        public ExtractedSoulRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public void render(ExtractedSoulEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light) {
            float t = entity.tickCount + partialTick;
            float pulse = 1.0F + Mth.sin(t * 0.45F) * 0.14F;
            poseStack.pushPose();
            poseStack.translate(0.0, 0.25, 0.0);
            poseStack.scale(pulse, pulse, pulse);

            // Luminous ghostly Soul core
            VertexConsumer coreVc = buffer.getBuffer(RenderType.entityTranslucentEmissive(WIND_FX_TEX));
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(t * 22.0F));
            drawGlowingBox(poseStack, coreVc, 0.16F, 0.22F, 0.16F, 215, 254, 255, 245);
            drawGlowingBox(poseStack, coreVc, 0.26F, 0.30F, 0.26F, 105, 238, 255, 135);
            poseStack.popPose();

            // Scrolling ethereal spirit wisps orbiting the Soul
            VertexConsumer swirlVc = buffer.getBuffer(RenderType.breezeWind(WIND_FLOW_TEX, (t * 0.07F) % 1.0F, (-t * 0.12F) % 1.0F));
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(-t * 36.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(26.0F));
            drawSpinningRing(poseStack, swirlVc, 0.46F, 0.14F, 14, 135, 248, 255, 220);
            poseStack.popPose();

            poseStack.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(ExtractedSoulEntity entity) {
            return WIND_FLOW_TEX;
        }
    }
}
