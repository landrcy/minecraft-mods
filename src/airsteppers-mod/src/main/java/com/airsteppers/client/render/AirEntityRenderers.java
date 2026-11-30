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
 * Pure luminous WHITE & silver-mist entity renderers (zero blue tint, zero circular bulb balls!):
 * - WindBlastRenderer: Razor-sharp Spinning Air Vortex Lance / Crossed Wind Blades
 * - WindSliceRenderer: Massive Full-Destructive Pure-White Tempest Crescent Blade
 * - ThrownWindBlockRenderer: Spinning grabbed block wrapped in sleek white wind gusts
 * - ExtractedSoulRenderer: Pure ghostly luminous white Soul orb
 */
public final class AirEntityRenderers {
    public static final ResourceLocation WIND_FX_TEX = AirSteppersMod.id("textures/entity/wind_effects.png");
    public static final ResourceLocation WIND_FLOW_TEX = AirSteppersMod.id("textures/entity/wind_swirl_flow.png");

    private AirEntityRenderers() {
    }

    public static void addQuadUV(
            VertexConsumer vc, PoseStack.Pose pose,
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            int r, int g, int b, int a
    ) {
        Matrix4f m = pose.pose();
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(m, x2, y2, z2).setColor(r, g, b, a).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(m, x3, y3, z3).setColor(r, g, b, a).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(m, x3, y3, z3).setColor(r, g, b, a).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, -1, 0);
        vc.addVertex(m, x2, y2, z2).setColor(r, g, b, a).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, -1, 0);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, -1, 0);
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, -1, 0);
    }

    public static void addQuad(
            VertexConsumer vc, PoseStack.Pose pose,
            float x0, float y0, float z0, float x1, float y1, float z1,
            float x2, float y2, float z2, float x3, float y3, float z3,
            int r, int g, int b, int a
    ) {
        addQuadUV(vc, pose, x0, y0, z0, 0, 0, x1, y1, z1, 1, 0, x2, y2, z2, 1, 1, x3, y3, z3, 0, 1, r, g, b, a);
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

    /** Sleek swept tapered wind ribbon blade (replaces bulky concentric rings!). */
    public static void drawWindArcBlade(PoseStack poseStack, VertexConsumer vc, float radius, float width, float arcRad, int segs, int r, int g, int b, int a) {
        PoseStack.Pose p = poseStack.last();
        for (int i = 0; i < segs; i++) {
            float f0 = i / (float) segs;
            float f1 = (i + 1) / (float) segs;
            float a0 = (f0 - 0.5F) * arcRad;
            float a1 = (f1 - 0.5F) * arcRad;
            float t0 = Mth.sin(f0 * Mth.PI);
            float t1 = Mth.sin(f1 * Mth.PI);
            float w0 = width * t0;
            float w1 = width * t1;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            addQuadUV(vc, p,
                    c0 * (radius - w0), 0, s0 * (radius - w0), f0, 0.0F,
                    c0 * (radius + w0 * 0.4F), 0, s0 * (radius + w0 * 0.4F), f0, 1.0F,
                    c1 * (radius + w1 * 0.4F), 0, s1 * (radius + w1 * 0.4F), f1, 1.0F,
                    c1 * (radius - w1), 0, s1 * (radius - w1), f1, 0.0F,
                    r, g, b, a);
        }
    }

    /** Razor-sharp Spinning Pure-White Air Vortex Lance (NOT a circular ball!). */
    public static final class WindBlastRenderer extends EntityRenderer<WindBlastEntity> {
        public WindBlastRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public void render(WindBlastEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light) {
            float t = entity.tickCount + partialTick;
            Vec3 vel = entity.getDeltaMovement();
            float moveYaw = (float) (Mth.atan2(vel.x, vel.z) * Mth.RAD_TO_DEG);
            float horiz = (float) Math.sqrt(vel.x * vel.x + vel.z * vel.z);
            float movePitch = (float) (-Mth.atan2(vel.y, horiz) * Mth.RAD_TO_DEG);
            float scale = entity.isAmplified() ? 1.55F : 1.05F;

            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(moveYaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(movePitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(t * 42.0F));
            poseStack.scale(scale, scale, scale);

            // Pass 1: Sharp luminous pure-white spearhead core & crossed razor fins
            VertexConsumer coreVc = buffer.getBuffer(RenderType.entityTranslucentEmissive(WIND_FX_TEX));
            PoseStack.Pose p = poseStack.last();
            for (int blade = 0; blade < 2; blade++) {
                poseStack.pushPose();
                poseStack.mulPose(Axis.ZP.rotationDegrees(blade * 90.0F));
                PoseStack.Pose bp = poseStack.last();
                // Sleek swept arrow-lance silhouette tapering cleanly to a sharp tip!
                addQuadUV(coreVc, bp,
                        0.0F, 0.0F, 0.78F, 0.5F, 0.0F,
                        0.32F, 0.0F, -0.18F, 1.0F, 0.6F,
                        0.0F, 0.0F, -0.75F, 0.5F, 1.0F,
                        -0.32F, 0.0F, -0.18F, 0.0F, 0.6F,
                        252, 253, 255, 240);
                poseStack.popPose();
            }

            // Pass 2: Spiraling silky pure-white air wake fins
            VertexConsumer flowVc = buffer.getBuffer(RenderType.breezeWind(WIND_FLOW_TEX, (t * 0.08F) % 1.0F, (-t * 0.18F) % 1.0F));
            for (int fin = 0; fin < 2; fin++) {
                poseStack.pushPose();
                poseStack.mulPose(Axis.ZP.rotationDegrees(fin * 90.0F + 45.0F));
                PoseStack.Pose fp = poseStack.last();
                addQuadUV(flowVc, fp,
                        0.0F, 0.0F, 0.68F, 0.5F, 0.0F,
                        0.52F, 0.0F, -0.45F, 1.0F, 0.8F,
                        0.0F, 0.0F, -1.25F, 0.5F, 1.0F,
                        -0.52F, 0.0F, -0.45F, 0.0F, 0.8F,
                        238, 242, 248, 200);
                poseStack.popPose();
            }

            poseStack.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(WindBlastEntity entity) {
            return WIND_FLOW_TEX;
        }
    }

    /** Massive Full-Destructive Pure-White Tempest Crescent Blade! */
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

            float sc = entity.getSliceScale();
            float halfWidth = (entity.isAmplified() ? 3.35F : 2.45F) * sc;
            float depth = (entity.isAmplified() ? 1.65F : 1.15F) * sc;
            float thickness = (entity.isAmplified() ? 0.30F : 0.20F) * sc;

            PoseStack.Pose pose = poseStack.last();
            int segs = 24;

            // Pass 1: Razor-bright pure-white leading crescent edge
            VertexConsumer coreVc = buffer.getBuffer(RenderType.entityTranslucentEmissive(WIND_FX_TEX));
            for (int i = 0; i < segs; i++) {
                float f0 = i / (float) segs;
                float f1 = (i + 1) / (float) segs;
                float u0 = f0 * 2.0F - 1.0F;
                float u1 = f1 * 2.0F - 1.0F;
                float taper0 = Math.max(0.02F, 1.0F - u0 * u0);
                float taper1 = Math.max(0.02F, 1.0F - u1 * u1);

                float x0 = u0 * halfWidth, x1 = u1 * halfWidth;
                float zLead0 = taper0 * depth, zLead1 = taper1 * depth;
                float zMid0 = zLead0 - (0.34F + taper0 * 0.52F) * sc;
                float zMid1 = zLead1 - (0.34F + taper1 * 0.52F) * sc;

                addQuadUV(coreVc, pose,
                        x0, thickness * 0.45F * taper0, zLead0, f0, 0.0F,
                        x1, thickness * 0.45F * taper1, zLead1, f1, 0.0F,
                        x1, 0.0F, zMid1, f1, 1.0F,
                        x0, 0.0F, zMid0, f0, 1.0F,
                        255, 255, 255, 245);
                addQuadUV(coreVc, pose,
                        x0, -thickness * 0.45F * taper0, zLead0, f0, 0.0F,
                        x1, -thickness * 0.45F * taper1, zLead1, f1, 0.0F,
                        x1, 0.0F, zMid1, f1, 1.0F,
                        x0, 0.0F, zMid0, f0, 1.0F,
                        236, 240, 246, 215);
            }

            // Pass 2: Silky pure-white streaming wind wake
            VertexConsumer flowVc = buffer.getBuffer(RenderType.breezeWind(WIND_FLOW_TEX, (t * 0.06F) % 1.0F, (-t * 0.22F) % 1.0F));
            for (int i = 0; i < segs; i++) {
                float f0 = i / (float) segs;
                float f1 = (i + 1) / (float) segs;
                float u0 = f0 * 2.0F - 1.0F;
                float u1 = f1 * 2.0F - 1.0F;
                float taper0 = Math.max(0.02F, 1.0F - u0 * u0);
                float taper1 = Math.max(0.02F, 1.0F - u1 * u1);

                float x0 = u0 * halfWidth, x1 = u1 * halfWidth;
                float zLead0 = taper0 * depth, zLead1 = taper1 * depth;
                float zTail0 = zLead0 - (0.90F + taper0 * 1.45F) * sc;
                float zTail1 = zLead1 - (0.90F + taper1 * 1.45F) * sc;

                addQuadUV(flowVc, pose,
                        x0, thickness * 0.90F * taper0, zLead0 + 0.08F, f0 * 2.0F, 0.0F,
                        x1, thickness * 0.90F * taper1, zLead1 + 0.08F, f1 * 2.0F, 0.0F,
                        x1, 0.0F, zTail1, f1 * 2.0F, 1.0F,
                        x0, 0.0F, zTail0, f0 * 2.0F, 1.0F,
                        244, 246, 250, 215);
                addQuadUV(flowVc, pose,
                        x0, -thickness * 0.90F * taper0, zLead0 + 0.08F, f0 * 2.0F, 0.0F,
                        x1, -thickness * 0.90F * taper1, zLead1 + 0.08F, f1 * 2.0F, 0.0F,
                        x1, 0.0F, zTail1, f1 * 2.0F, 1.0F,
                        x0, 0.0F, zTail0, f0 * 2.0F, 1.0F,
                        225, 230, 238, 195);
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

            poseStack.pushPose();
            poseStack.translate(0.0, 0.5, 0.0);
            poseStack.mulPose(Axis.YP.rotationDegrees(-t * 28.0F));
            VertexConsumer vc = buffer.getBuffer(RenderType.breezeWind(WIND_FLOW_TEX, (t * 0.08F) % 1.0F, (-t * 0.10F) % 1.0F));
            drawWindArcBlade(poseStack, vc, 0.88F, 0.16F, Mth.PI * 1.5F, 10, 245, 248, 252, 200);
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

            VertexConsumer coreVc = buffer.getBuffer(RenderType.entityTranslucentEmissive(WIND_FX_TEX));
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(t * 22.0F));
            drawGlowingBox(poseStack, coreVc, 0.16F, 0.22F, 0.16F, 255, 255, 255, 248);
            drawGlowingBox(poseStack, coreVc, 0.26F, 0.30F, 0.26F, 220, 228, 238, 130);
            poseStack.popPose();

            VertexConsumer swirlVc = buffer.getBuffer(RenderType.breezeWind(WIND_FLOW_TEX, (t * 0.07F) % 1.0F, (-t * 0.12F) % 1.0F));
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(-t * 36.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(26.0F));
            drawWindArcBlade(poseStack, swirlVc, 0.44F, 0.10F, Mth.PI * 1.6F, 10, 248, 250, 255, 220);
            poseStack.popPose();

            poseStack.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(ExtractedSoulEntity entity) {
            return WIND_FLOW_TEX;
        }
    }
}
