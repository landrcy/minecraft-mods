package com.airsteppers.client.render;

import com.airsteppers.AirSteppersMod;
import com.airsteppers.item.AirSteppersItem;
import com.airsteppers.logic.AirPlayerData;
import com.airsteppers.registry.ModAttachments;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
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
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Upgraded Air Steppers v2.0 World-Space 3D Renderer:
 * - Pure luminous WHITE silky wind tendril (ZERO blue tint, ZERO concentric rings!)
 * - Camera-space hand anchor in first-person -> stays 100% locked onto your hand even looking straight down!
 * - Smooth 60-144 FPS client-interpolated tendril tip & grabbed block (ZERO 20-tick FPS stutter!)
 * - Pure-white twin Superman flight aero ribbons!
 */
@EventBusSubscriber(modid = AirSteppersMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class AirWorldEffectsRenderer {
    private static final Map<UUID, Vec3> SMOOTH_TIPS = new HashMap<>();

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
        Camera camera = event.getCamera();
        Vec3 camPos = camera.getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffer = mc.renderBuffers().bufferSource();

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

        for (Player player : mc.level.players()) {
            if (!AirSteppersItem.isWearing(player)) continue;
            AirPlayerData data = player.getData(ModAttachments.AIR_DATA);
            float t = player.tickCount + partialTick;

            if (data.tendrilActive) {
                renderWindTendril(poseStack, buffer, mc, camera, player, data, partialTick, t);
            } else {
                SMOOTH_TIPS.remove(player.getUUID());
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
            Camera camera,
            Player player,
            AirPlayerData data,
            float partialTick,
            float t
    ) {
        boolean isLocalFirstPerson = player == mc.player && mc.options.getCameraType().isFirstPerson();
        Vec3 look = player.getViewVector(partialTick).normalize();
        Vec3 start;
        Vec3 right;
        Vec3 up;

        if (isLocalFirstPerson) {
            // Exact camera-space right-hand anchor: NEVER disconnects even when looking straight down 90 deg!
            Vector3f leftF = camera.getLeftVector();
            Vector3f upF = camera.getUpVector();
            Vector3f fwdF = camera.getLookVector();
            right = new Vec3(-leftF.x(), -leftF.y(), -leftF.z()).normalize();
            up = new Vec3(upF.x(), upF.y(), upF.z()).normalize();
            Vec3 fwd = new Vec3(fwdF.x(), fwdF.y(), fwdF.z()).normalize();
            start = camera.getPosition()
                    .add(right.scale(0.34))
                    .add(up.scale(-0.26))
                    .add(fwd.scale(0.46));
            look = fwd;
        } else {
            Vec3 playerPos = player.getPosition(partialTick);
            Vec3 upRef = Math.abs(look.y) > 0.92 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            right = look.cross(upRef).normalize();
            up = right.cross(look).normalize();
            start = playerPos.add(0.0, player.getEyeHeight() - 0.24, 0.0)
                    .add(right.scale(0.32))
                    .add(look.scale(0.38));
        }

        // Compute smooth 60-144 FPS target tip (ZERO 20-tick chop when carrying a block or extending!)
        Vec3 eyePos = isLocalFirstPerson ? camera.getPosition() : player.getEyePosition(partialTick);
        Vec3 desiredEnd = eyePos.add(look.scale(data.tendrilLength));
        LivingEntity grabbedMob = null;
        if (data.grabbedEntityId != -1) {
            Entity ent = mc.level.getEntity(data.grabbedEntityId);
            if (ent instanceof LivingEntity living && living.isAlive()) {
                grabbedMob = living;
                desiredEnd = living.getPosition(partialTick).add(0.0, living.getBbHeight() * 0.78, 0.0);
            }
        }
        Vec3 prevSmooth = SMOOTH_TIPS.getOrDefault(player.getUUID(), desiredEnd);
        Vec3 end = prevSmooth.lerp(desiredEnd, 0.48);
        SMOOTH_TIPS.put(player.getUUID(), end);

        int segments = Math.max(20, (int) (start.distanceTo(end) * (data.monsterActive ? 2.8 : 2.4)));
        // In Monster Form: COLOSSAL roaring gale tentacle (3.5x thicker + 2.65x huge clawed spectral hand!)
        float baseRadius = data.monsterActive ? 0.34F : 0.095F;

        Vec3[] pts = new Vec3[segments + 1];
        pts[0] = start;
        for (int i = 1; i <= segments; i++) {
            float u = i / (float) segments;
            Vec3 linear = start.lerp(end, u);
            float env = Mth.sin(u * Mth.PI);
            double waveScale = data.monsterActive ? 0.068 : 0.042;
            double maxWave = data.monsterActive ? 0.92 : 0.42;
            double waveAmp = Math.min(maxWave, start.distanceTo(end) * waveScale) * env;
            double sx = Math.sin(u * 8.5 - t * 0.42) * waveAmp;
            double sy = Math.cos(u * 6.5 - t * 0.34) * waveAmp * 0.65;
            pts[i] = linear.add(right.scale(sx)).add(up.scale(sy));
        }
        Vec3 midBranchPt = pts[(int) (segments * 0.70)];

        float gripScale = data.monsterActive ? 2.65F : 0.95F;
        boolean gripping = grabbedMob != null || data.hasGrabbedBlock();

        Vec3 hand2Pos = null;
        Vec3 dir2 = look;
        float prog = data.soulHandProgress;
        if (grabbedMob != null && prog > 0.01F) {
            Vec3 mouthPos = grabbedMob.getPosition(partialTick).add(0.0, grabbedMob.getBbHeight() * 0.84, 0.0);
            Vec3 throatDeep = grabbedMob.getPosition(partialTick).add(0.0, grabbedMob.getBbHeight() * 0.54, 0.0);
            if (prog < 0.5F) {
                float p = prog * 2.0F;
                Vec3 arcCtrl = mouthPos.add(up.scale(0.62)).subtract(look.scale(0.50));
                hand2Pos = midBranchPt.lerp(arcCtrl, p).lerp(arcCtrl.lerp(throatDeep, p), p);
            } else {
                float p = (prog - 0.5F) * 2.0F;
                Vec3 pullOut = mouthPos.add(up.scale(0.75)).subtract(look.scale(0.85));
                hand2Pos = throatDeep.lerp(pullOut, p);
            }
            Vec3 d2 = hand2Pos.subtract(midBranchPt);
            if (d2.lengthSqr() >= 1e-4) dir2 = d2.normalize();
        }

        // ==================== PASS 1: PURE WHITE SILKY BREEZE WIND TUBE ====================
        RenderType windType = RenderType.breezeWind(AirEntityRenderers.WIND_FLOW_TEX, (t * 0.03F) % 1.0F, (-t * 0.16F) % 1.0F);
        VertexConsumer windVc = buffer.getBuffer(windType);

        for (int i = 0; i < segments; i++) {
            float u0 = i / (float) segments;
            float u1 = (i + 1) / (float) segments;
            // Taper gently near first-person hand so colossal Monster tentacle never obscures the screen, then swell huge!
            float nearTaper0 = (isLocalFirstPerson && data.monsterActive) ? Mth.clamp(0.28F + u0 * 2.4F, 0.28F, 1.0F) : 1.0F;
            float nearTaper1 = (isLocalFirstPerson && data.monsterActive) ? Mth.clamp(0.28F + u1 * 2.4F, 0.28F, 1.0F) : 1.0F;
            float r0 = baseRadius * nearTaper0 * (1.20F - u0 * 0.30F);
            float r1 = baseRadius * nearTaper1 * (1.20F - u1 * 0.30F);
            drawSmoothWindTubeSeg(poseStack, windVc, pts[i], pts[i + 1], r0, r1, u0 * 3.0F, u1 * 3.0F, 246, 248, 252, data.monsterActive ? 225 : 205);
        }

        // Monster Form Bonus: Twin spiraling gale vortex ribbons coiling around the colossal tentacle!
        if (data.monsterActive) {
            for (int coil = 0; coil < 2; coil++) {
                double phase = coil * Math.PI;
                Vec3 prevCoil = null;
                for (int i = 2; i <= segments; i++) {
                    float u = i / (float) segments;
                    float nearTaper = isLocalFirstPerson ? Mth.clamp(0.25F + u * 2.2F, 0.25F, 1.0F) : 1.0F;
                    double coilR = baseRadius * nearTaper * (1.55 - u * 0.35);
                    double ang = u * 18.0 - t * 0.55 + phase;
                    Vec3 cp = pts[i].add(right.scale(Math.cos(ang) * coilR)).add(up.scale(Math.sin(ang) * coilR));
                    if (prevCoil != null) {
                        drawSmoothWindTubeSeg(poseStack, windVc, prevCoil, cp, 0.085F * nearTaper, 0.075F * nearTaper,
                                (i - 1) * 0.25F, i * 0.25F, 255, 255, 255, 190);
                    }
                    prevCoil = cp;
                }
            }
        }

        renderSpectralWindHandPass(poseStack, windVc, end, look, gripScale, gripping ? 0.88F : 0.28F, t, false);

        if (hand2Pos != null) {
            Vec3 prev2 = midBranchPt;
            for (int k = 1; k <= 10; k++) {
                float u0 = (k - 1) / 10.0F;
                float u1 = k / 10.0F;
                Vec3 p2 = midBranchPt.lerp(hand2Pos, u1).add(up.scale(Math.sin(u1 * Math.PI) * 0.34));
                drawSmoothWindTubeSeg(poseStack, windVc, prev2, p2, baseRadius * 0.62F, baseRadius * 0.48F, u0 * 2.0F, u1 * 2.0F, 255, 255, 255, 225);
                prev2 = p2;
            }
            renderSpectralWindHandPass(poseStack, windVc, hand2Pos, dir2, gripScale * 0.78F, prog > 0.45F ? 0.96F : 0.32F, t * 1.4F, false);
        }
        buffer.endBatch(windType);

        // ==================== PASS 2: PURE WHITE LUMINOUS FILAMENT & SOUL ORB ====================
        RenderType coreType = RenderType.entityTranslucentEmissive(AirEntityRenderers.WIND_FX_TEX);
        VertexConsumer coreVc = buffer.getBuffer(coreType);
        for (int i = 0; i < segments; i++) {
            float u0 = i / (float) segments;
            float u1 = (i + 1) / (float) segments;
            float nearTaper0 = (isLocalFirstPerson && data.monsterActive) ? Mth.clamp(0.28F + u0 * 2.4F, 0.28F, 1.0F) : 1.0F;
            float nearTaper1 = (isLocalFirstPerson && data.monsterActive) ? Mth.clamp(0.28F + u1 * 2.4F, 0.28F, 1.0F) : 1.0F;
            float r0 = baseRadius * nearTaper0 * (1.20F - u0 * 0.30F) * 0.38F;
            float r1 = baseRadius * nearTaper1 * (1.20F - u1 * 0.30F) * 0.38F;
            drawSmoothWindTubeSeg(poseStack, coreVc, pts[i], pts[i + 1], r0, r1, u0, u1, 255, 255, 255, 180);
        }
        renderSpectralWindHandPass(poseStack, coreVc, end, look, gripScale, gripping ? 0.88F : 0.28F, t, true);

        if (hand2Pos != null && prog >= 0.48F) {
            poseStack.pushPose();
            poseStack.translate(hand2Pos.x, hand2Pos.y, hand2Pos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(t * 28.0F));
            float s = (data.monsterActive ? 0.22F : 0.14F) + (prog - 0.48F) * 0.28F;
            AirEntityRenderers.drawGlowingBox(poseStack, coreVc, s, s * 1.25F, s, 255, 255, 255, 248);
            poseStack.popPose();
        }
        buffer.endBatch(coreType);

        // ==================== PASS 3: SMOOTH FLOATING GRABBED BLOCK (60-144 FPS!) ====================
        if (data.hasGrabbedBlock()) {
            BlockRenderDispatcher brd = mc.getBlockRenderer();
            poseStack.pushPose();
            poseStack.translate(end.x, end.y, end.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(t * 2.8F));
            poseStack.translate(-0.5, -0.5, -0.5);
            brd.renderSingleBlock(data.getGrabbedBlockState(), poseStack, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            poseStack.popPose();
        }
    }

    private static void drawSmoothWindTubeSeg(
            PoseStack poseStack, VertexConsumer vc, Vec3 a, Vec3 b, float r0, float r1, float v0, float v1,
            int cr, int cg, int cb, int alpha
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
            PoseStack poseStack, VertexConsumer vc, Vec3 pos, Vec3 forward, float scale, float clench, float t, boolean isCorePass
    ) {
        float yaw = (float) (Mth.atan2(forward.x, forward.z) * Mth.RAD_TO_DEG);
        float horiz = (float) Math.sqrt(forward.x * forward.x + forward.z * forward.z);
        float pitch = (float) (-Mth.atan2(forward.y, horiz) * Mth.RAD_TO_DEG);

        poseStack.pushPose();
        poseStack.translate(pos.x, pos.y, pos.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        poseStack.scale(scale, scale, scale);

        if (!isCorePass) {
            AirEntityRenderers.drawGlowingBox(poseStack, vc, 0.22F, 0.10F, 0.22F, 244, 246, 250, 210);
        } else {
            AirEntityRenderers.drawGlowingBox(poseStack, vc, 0.14F, 0.06F, 0.15F, 255, 255, 255, 165);
        }

        for (int f = 0; f < 5; f++) {
            float fx = (f - 2) * 0.10F;
            float curl = (28.0F + clench * 54.0F) + Mth.sin(t * 0.38F + f) * 4.0F;
            poseStack.pushPose();
            poseStack.translate(fx, 0.04F, 0.20F);
            poseStack.mulPose(Axis.XP.rotationDegrees(curl));
            if (!isCorePass) {
                AirEntityRenderers.drawGlowingBox(poseStack, vc, 0.040F, 0.040F, 0.16F, 248, 250, 255, 220);
            } else {
                poseStack.translate(0.0F, 0.0F, 0.15F);
                poseStack.mulPose(Axis.XP.rotationDegrees(curl * 0.68F));
                AirEntityRenderers.drawGlowingBox(poseStack, vc, 0.028F, 0.028F, 0.14F, 255, 255, 255, 215);
            }
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    private static void renderRocketFlightTrails(
            PoseStack poseStack, MultiBufferSource.BufferSource buffer, Player player, AirPlayerData data, float partialTick, float t
    ) {
        Vec3 pos = player.getPosition(partialTick).add(0.0, 0.9, 0.0);
        Vec3 look = player.getViewVector(partialTick).normalize();
        Vec3 upRef = Math.abs(look.y) > 0.92 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(upRef).normalize();
        Vec3 up = right.cross(look).normalize();

        RenderType windType = RenderType.breezeWind(AirEntityRenderers.WIND_FLOW_TEX, (t * 0.04F) % 1.0F, (-t * 0.24F) % 1.0F);
        VertexConsumer windVc = buffer.getBuffer(windType);
        PoseStack.Pose pose = poseStack.last();

        int ribbonSegs = 14;
        float ribbonLen = data.monsterActive ? 6.0F : 4.0F;
        for (int sideSign : new int[]{-1, 1}) {
            Vec3 prev = pos.add(right.scale(sideSign * 0.42)).subtract(look.scale(0.35));
            for (int i = 1; i <= ribbonSegs; i++) {
                float u0 = (i - 1) / (float) ribbonSegs;
                float u1 = i / (float) ribbonSegs;
                float wave = Mth.sin(u1 * 8.0F - t * 0.65F) * 0.16F * u1;
                Vec3 next = pos.add(right.scale(sideSign * (0.42 + u1 * 0.36)))
                        .add(up.scale(wave))
                        .subtract(look.scale(0.35 + u1 * ribbonLen));
                float halfW0 = (data.monsterActive ? 0.22F : 0.14F) * (1.0F - u0 * 0.88F);
                float halfW1 = (data.monsterActive ? 0.22F : 0.14F) * (1.0F - u1 * 0.88F);
                int alpha = (int) ((1.0F - u1) * 225);
                AirEntityRenderers.addQuadUV(windVc, pose,
                        (float) (prev.x - up.x * halfW0), (float) (prev.y - up.y * halfW0), (float) (prev.z - up.z * halfW0), 0.0F, u0 * 2.0F,
                        (float) (prev.x + up.x * halfW0), (float) (prev.y + up.y * halfW0), (float) (prev.z + up.z * halfW0), 1.0F, u0 * 2.0F,
                        (float) (next.x + up.x * halfW1), (float) (next.y + up.y * halfW1), (float) (next.z + up.z * halfW1), 1.0F, u1 * 2.0F,
                        (float) (next.x - up.x * halfW1), (float) (next.y - up.y * halfW1), (float) (next.z - up.z * halfW1), 0.0F, u1 * 2.0F,
                        250, 252, 255, alpha);
                prev = next;
            }
        }
        buffer.endBatch(windType);
    }
}
