package com.airsteppers.client.render;

import com.airsteppers.AirSteppersMod;
import com.airsteppers.item.AirSteppersItem;
import com.airsteppers.logic.AirPlayerData;
import com.airsteppers.registry.ModAttachments;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * World-space 3D renderer for the 20-block Wind Tendril, Spectral Wind Hands,
 * grabbed floating blocks, and Superman rocket flight trails.
 * Strictly uses ONE active VertexConsumer per pass and flushes only its own RenderTypes
 * (100% safe alongside Create / Flywheel / Sodium / Iris / Sable).
 */
@EventBusSubscriber(modid = AirSteppersMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class AirWorldEffectsRenderer {
    private AirWorldEffectsRenderer() {
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        Vec3 camPos = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffer = mc.renderBuffers().bufferSource();

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

        for (Player player : mc.level.players()) {
            if (!AirSteppersItem.isWearing(player)) continue;
            AirPlayerData data = player.getData(ModAttachments.AIR_DATA);
            float t = player.tickCount + partialTick;

            if (data.tendrilActive) {
                renderWindTendril(poseStack, buffer, mc, player, data, partialTick, t);
            }
            if (data.flightState == AirPlayerData.FLIGHT_ROCKET) {
                renderRocketFlightTrails(poseStack, buffer, player, data, partialTick, t);
            }
        }

        poseStack.popPose();
    }

    private static void renderWindTendril(
            PoseStack poseStack,
            MultiBufferSource.BufferSource buffer,
            Minecraft mc,
            Player player,
            AirPlayerData data,
            float partialTick,
            float t
    ) {
        Vec3 playerPos = player.getPosition(partialTick);
        Vec3 look = player.getViewVector(partialTick).normalize();
        Vec3 upRef = Math.abs(look.y) > 0.92 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(upRef).normalize();
        Vec3 up = right.cross(look).normalize();

        Vec3 start = playerPos.add(0.0, player.getEyeHeight() - 0.24, 0.0)
                .add(right.scale(0.32))
                .add(look.scale(0.35));

        Vec3 end = new Vec3(data.tendrilTipX, data.tendrilTipY, data.tendrilTipZ);
        if (end.distanceToSqr(start) < 0.05) {
            end = start.add(look.scale(data.tendrilLength));
        }

        LivingEntity grabbedMob = null;
        if (data.grabbedEntityId != -1) {
            Entity ent = mc.level.getEntity(data.grabbedEntityId);
            if (ent instanceof LivingEntity living && living.isAlive()) {
                grabbedMob = living;
                end = living.getPosition(partialTick).add(0.0, living.getBbHeight() * 0.78, 0.0);
            }
        }

        int segments = Math.max(20, (int) (start.distanceTo(end) * 2.5));
        float baseRadius = data.monsterActive ? 0.19F : 0.13F;

        Vec3[] pts = new Vec3[segments + 1];
        pts[0] = start;
        for (int i = 1; i <= segments; i++) {
            float u = i / (float) segments;
            Vec3 linear = start.lerp(end, u);
            float env = Mth.sin(u * Mth.PI);
            double waveAmp = Math.min(0.72, start.distanceTo(end) * 0.058) * env;
            double sx = Math.sin(u * 10.5 - t * 0.42) * waveAmp;
            double sy = Math.cos(u * 8.5 - t * 0.34) * waveAmp * 0.72;
            pts[i] = linear.add(right.scale(sx)).add(up.scale(sy));
        }
        Vec3 midBranchPt = pts[(int) (segments * 0.72)];

        float gripScale = data.monsterActive ? 1.38F : 1.05F;
        boolean gripping = grabbedMob != null || data.hasGrabbedBlock();

        // Precompute second hand position if active
        Vec3 hand2Pos = null;
        Vec3 dir2 = look;
        float prog = data.soulHandProgress;
        if (grabbedMob != null && prog > 0.01F) {
            Vec3 mouthPos = grabbedMob.getPosition(partialTick).add(0.0, grabbedMob.getBbHeight() * 0.84, 0.0);
            Vec3 throatDeep = grabbedMob.getPosition(partialTick).add(0.0, grabbedMob.getBbHeight() * 0.54, 0.0);
            if (prog < 0.5F) {
                float p = prog * 2.0F;
                Vec3 arcCtrl = mouthPos.add(up.scale(0.68)).subtract(look.scale(0.55));
                hand2Pos = midBranchPt.lerp(arcCtrl, p).lerp(arcCtrl.lerp(throatDeep, p), p);
            } else {
                float p = (prog - 0.5F) * 2.0F;
                Vec3 pullOut = mouthPos.add(up.scale(0.80)).subtract(look.scale(0.90));
                hand2Pos = throatDeep.lerp(pullOut, p);
            }
            Vec3 d2 = hand2Pos.subtract(midBranchPt);
            if (d2.lengthSqr() >= 1e-4) dir2 = d2.normalize();
        }

        // ==================== PASS 1: SCROLLING BREEZE WIND LAYER ====================
        RenderType windType = RenderType.breezeWind(AirEntityRenderers.WIND_FLOW_TEX, (t * 0.04F) % 1.0F, (-t * 0.16F) % 1.0F);
        VertexConsumer windVc = buffer.getBuffer(windType);

        for (int i = 0; i < segments; i++) {
            float u0 = i / (float) segments;
            float u1 = (i + 1) / (float) segments;
            float r0 = baseRadius * (1.22F - u0 * 0.40F);
            float r1 = baseRadius * (1.22F - u1 * 0.40F);
            drawSmoothWindTubeSeg(poseStack, windVc, pts[i], pts[i + 1], r0, r1, u0 * 4.0F, u1 * 4.0F,
                    data.monsterActive ? 185 : 235, 252, 255, 215);
            if (i % 5 == 2) {
                poseStack.pushPose();
                poseStack.translate(pts[i].x, pts[i].y, pts[i].z);
                poseStack.mulPose(Axis.YP.rotationDegrees(t * 24.0F + i * 32.0F));
                poseStack.mulPose(Axis.XP.rotationDegrees(52.0F));
                AirEntityRenderers.drawSpinningRing(poseStack, windVc, r0 * 2.4F, 0.075F, 10, 215, 250, 255, 185);
                poseStack.popPose();
            }
        }
        renderSpectralWindHandPass(poseStack, windVc, end, look, gripScale, gripping ? 0.88F : 0.25F, t, false, false);

        if (hand2Pos != null) {
            Vec3 prev2 = midBranchPt;
            for (int k = 1; k <= 10; k++) {
                float u0 = (k - 1) / 10.0F;
                float u1 = k / 10.0F;
                Vec3 p2 = midBranchPt.lerp(hand2Pos, u1).add(up.scale(Math.sin(u1 * Math.PI) * 0.34));
                drawSmoothWindTubeSeg(poseStack, windVc, prev2, p2, baseRadius * 0.78F, baseRadius * 0.65F, u0 * 2.0F, u1 * 2.0F,
                        130, 248, 255, 225);
                prev2 = p2;
            }
            renderSpectralWindHandPass(poseStack, windVc, hand2Pos, dir2, gripScale * 0.88F, prog > 0.45F ? 0.96F : 0.32F, t * 1.4F, true, false);
            if (prog >= 0.48F) {
                poseStack.pushPose();
                poseStack.translate(hand2Pos.x, hand2Pos.y, hand2Pos.z);
                poseStack.mulPose(Axis.YP.rotationDegrees(t * 28.0F));
                float s = 0.14F + (prog - 0.48F) * 0.26F;
                AirEntityRenderers.drawSpinningRing(poseStack, windVc, s * 2.4F, 0.085F, 12, 105, 246, 255, 220);
                poseStack.popPose();
            }
        }
        buffer.endBatch(windType);

        // ==================== PASS 2: LUMINOUS EMISSIVE INNER CORE ====================
        RenderType coreType = RenderType.entityTranslucentEmissive(AirEntityRenderers.WIND_FX_TEX);
        VertexConsumer coreVc = buffer.getBuffer(coreType);

        for (int i = 0; i < segments; i++) {
            float u0 = i / (float) segments;
            float u1 = (i + 1) / (float) segments;
            float r0 = baseRadius * (1.22F - u0 * 0.40F) * 0.38F;
            float r1 = baseRadius * (1.22F - u1 * 0.40F) * 0.38F;
            drawSmoothWindTubeSeg(poseStack, coreVc, pts[i], pts[i + 1], r0, r1, u0, u1, 245, 255, 255, 165);
        }
        renderSpectralWindHandPass(poseStack, coreVc, end, look, gripScale, gripping ? 0.88F : 0.25F, t, false, true);

        if (hand2Pos != null) {
            renderSpectralWindHandPass(poseStack, coreVc, hand2Pos, dir2, gripScale * 0.88F, prog > 0.45F ? 0.96F : 0.32F, t * 1.4F, true, true);
            if (prog >= 0.48F) {
                poseStack.pushPose();
                poseStack.translate(hand2Pos.x, hand2Pos.y, hand2Pos.z);
                poseStack.mulPose(Axis.YP.rotationDegrees(t * 28.0F));
                float s = 0.14F + (prog - 0.48F) * 0.26F;
                AirEntityRenderers.drawGlowingBox(poseStack, coreVc, s, s * 1.25F, s, 190, 254, 255, 245);
                poseStack.popPose();
            }
        }
        buffer.endBatch(coreType);

        // ==================== PASS 3: FLOATING GRABBED BLOCK ====================
        if (data.hasGrabbedBlock()) {
            BlockRenderDispatcher brd = mc.getBlockRenderer();
            poseStack.pushPose();
            poseStack.translate(end.x, end.y, end.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(t * 3.5F));
            poseStack.translate(-0.5, -0.5, -0.5);
            brd.renderSingleBlock(data.getGrabbedBlockState(), poseStack, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            poseStack.popPose();
        }
    }

    private static void drawSmoothWindTubeSeg(
            PoseStack poseStack,
            VertexConsumer vc,
            Vec3 a,
            Vec3 b,
            float r0,
            float r1,
            float v0,
            float v1,
            int cr,
            int cg,
            int cb,
            int alpha
    ) {
        Vec3 d = b.subtract(a);
        if (d.lengthSqr() < 1e-6) return;
        Vec3 dir = d.normalize();
        Vec3 ref = Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 side = dir.cross(ref).normalize();
        Vec3 ortho = dir.cross(side).normalize();
        PoseStack.Pose pose = poseStack.last();

        int sides = 6;
        for (int s = 0; s < sides; s++) {
            float u0 = s / (float) sides;
            float u1 = (s + 1) / (float) sides;
            float a0 = u0 * Mth.TWO_PI;
            float a1 = u1 * Mth.TWO_PI;
            Vec3 n0 = side.scale(Mth.cos(a0)).add(ortho.scale(Mth.sin(a0)));
            Vec3 n1 = side.scale(Mth.cos(a1)).add(ortho.scale(Mth.sin(a1)));

            Vec3 p0 = a.add(n0.scale(r0));
            Vec3 p1 = a.add(n1.scale(r0));
            Vec3 p2 = b.add(n1.scale(r1));
            Vec3 p3 = b.add(n0.scale(r1));

            AirEntityRenderers.addQuadUV(vc, pose,
                    (float) p0.x, (float) p0.y, (float) p0.z, u0, v0,
                    (float) p1.x, (float) p1.y, (float) p1.z, u1, v0,
                    (float) p2.x, (float) p2.y, (float) p2.z, u1, v1,
                    (float) p3.x, (float) p3.y, (float) p3.z, u0, v1,
                    cr, cg, cb, alpha);
        }
    }

    private static void renderSpectralWindHandPass(
            PoseStack poseStack,
            VertexConsumer vc,
            Vec3 pos,
            Vec3 forward,
            float scale,
            float clench,
            float t,
            boolean soulTint,
            boolean isCorePass
    ) {
        float yaw = (float) (Mth.atan2(forward.x, forward.z) * Mth.RAD_TO_DEG);
        float horiz = (float) Math.sqrt(forward.x * forward.x + forward.z * forward.z);
        float pitch = (float) (-Mth.atan2(forward.y, horiz) * Mth.RAD_TO_DEG);

        int r = soulTint ? 125 : 220;
        int g = soulTint ? 248 : 250;
        int b = 255;

        poseStack.pushPose();
        poseStack.translate(pos.x, pos.y, pos.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        poseStack.scale(scale, scale, scale);

        if (!isCorePass) {
            AirEntityRenderers.drawGlowingBox(poseStack, vc, 0.24F, 0.12F, 0.25F, r, g, b, 220);
        } else {
            AirEntityRenderers.drawGlowingBox(poseStack, vc, 0.16F, 0.08F, 0.18F, 245, 255, 255, 160);
        }

        for (int f = 0; f < 5; f++) {
            float fx = (f - 2) * 0.11F;
            float curl = (28.0F + clench * 54.0F) + Mth.sin(t * 0.38F + f) * 5.0F;
            poseStack.pushPose();
            poseStack.translate(fx, 0.04F, 0.22F);
            poseStack.mulPose(Axis.XP.rotationDegrees(curl));
            if (!isCorePass) {
                AirEntityRenderers.drawGlowingBox(poseStack, vc, 0.044F, 0.044F, 0.17F, 240, 253, 255, 225);
            } else {
                poseStack.translate(0.0F, 0.0F, 0.16F);
                poseStack.mulPose(Axis.XP.rotationDegrees(curl * 0.68F));
                AirEntityRenderers.drawGlowingBox(poseStack, vc, 0.032F, 0.032F, 0.15F, r, g, b, 215);
            }
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    private static void renderRocketFlightTrails(
            PoseStack poseStack,
            MultiBufferSource.BufferSource buffer,
            Player player,
            AirPlayerData data,
            float partialTick,
            float t
    ) {
        Vec3 pos = player.getPosition(partialTick).add(0.0, 0.9, 0.0);
        Vec3 look = player.getViewVector(partialTick).normalize();
        Vec3 upRef = Math.abs(look.y) > 0.92 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(upRef).normalize();
        Vec3 up = right.cross(look).normalize();

        float yaw = (float) (Mth.atan2(look.x, look.z) * Mth.RAD_TO_DEG);
        float horiz = (float) Math.sqrt(look.x * look.x + look.z * look.z);
        float pitch = (float) (-Mth.atan2(look.y, horiz) * Mth.RAD_TO_DEG);

        RenderType windType = RenderType.breezeWind(AirEntityRenderers.WIND_FLOW_TEX, (t * 0.05F) % 1.0F, (-t * 0.22F) % 1.0F);
        VertexConsumer windVc = buffer.getBuffer(windType);
        PoseStack.Pose pose = poseStack.last();

        int ribbonSegs = 12;
        float ribbonLen = data.monsterActive ? 5.2F : 3.6F;
        for (int sideSign : new int[]{-1, 1}) {
            Vec3 prev = pos.add(right.scale(sideSign * 0.42)).subtract(look.scale(0.35));
            for (int i = 1; i <= ribbonSegs; i++) {
                float u0 = (i - 1) / (float) ribbonSegs;
                float u1 = i / (float) ribbonSegs;
                float wave = Mth.sin(u1 * 8.0F - t * 0.65F) * 0.16F * u1;
                Vec3 next = pos.add(right.scale(sideSign * (0.42 + u1 * 0.38)))
                        .add(up.scale(wave))
                        .subtract(look.scale(0.35 + u1 * ribbonLen));
                float halfW0 = (data.monsterActive ? 0.20F : 0.14F) * (1.0F - u0 * 0.85F);
                float halfW1 = (data.monsterActive ? 0.20F : 0.14F) * (1.0F - u1 * 0.85F);
                int alpha = (int) ((1.0F - u1) * 215);
                AirEntityRenderers.addQuadUV(windVc, pose,
                        (float) (prev.x - up.x * halfW0), (float) (prev.y - up.y * halfW0), (float) (prev.z - up.z * halfW0), 0.0F, u0 * 2.0F,
                        (float) (prev.x + up.x * halfW0), (float) (prev.y + up.y * halfW0), (float) (prev.z + up.z * halfW0), 1.0F, u0 * 2.0F,
                        (float) (next.x + up.x * halfW1), (float) (next.y + up.y * halfW1), (float) (next.z + up.z * halfW1), 1.0F, u1 * 2.0F,
                        (float) (next.x - up.x * halfW1), (float) (next.y - up.y * halfW1), (float) (next.z - up.z * halfW1), 0.0F, u1 * 2.0F,
                        232, 252, 255, alpha);
                prev = next;
            }
        }

        for (int i = 0; i < 3; i++) {
            float phase = ((t * 0.18F + i * 0.33F) % 1.0F);
            Vec3 ringPos = pos.subtract(look.scale(0.55 + phase * 3.1));
            float radius = (data.monsterActive ? 1.05F : 0.68F) + phase * 1.10F;
            int alpha = (int) ((1.0F - phase) * 215);
            poseStack.pushPose();
            poseStack.translate(ringPos.x, ringPos.y, ringPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch + 90.0F));
            AirEntityRenderers.drawSpinningRing(poseStack, windVc, radius, 0.16F, 16, 232, 252, 255, alpha);
            poseStack.popPose();
        }
        buffer.endBatch(windType);
    }
}
