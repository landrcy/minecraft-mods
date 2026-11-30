package com.nanomultitool.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.nanomultitool.NanoMultiToolMod;
import com.nanomultitool.item.NanoMultiToolItem;
import com.nanomultitool.item.ToolForm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

/**
 * Renders the EXACT 40-cube, 24-bone hierarchical monolithic Blockbench model (NanoMegaRigData)
 * with 3 strictly sequential GPU passes (MC 1.21.1 safe):
 * 1) 256x256 beveled obsidian-titanium diffuse atlas
 * 2) 256x256 full-bright crimson plasma core & conduit atlas
 * 3) Additive RenderType.eyes(nano_mega_bloom.png) dual-shell pulsing ambient crimson plasma glow!
 */
public final class NanoToolItemRenderer extends BlockEntityWithoutLevelRenderer {
    public static final ResourceLocation DIFFUSE_TEX = NanoMultiToolMod.id("textures/entity/nano_mega_diffuse.png");
    public static final ResourceLocation GLOW_TEX = NanoMultiToolMod.id("textures/entity/nano_mega_glow.png");
    public static final ResourceLocation BLOOM_TEX = NanoMultiToolMod.id("textures/entity/nano_mega_bloom.png");

    // Smoothed live bone transforms [boneIndex][9] for fluid visible mechanical morphing
    private static final float[][] LIVE_BONES = new float[NanoMegaRigData.BONE_COUNT][9];
    private static boolean initialized = false;
    private static long lastNanos = 0L;

    public NanoToolItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    private static float[][] computeTargetPose(ToolForm form, boolean mega, float bowDraw, float timeSec) {
        int baseIdx = mega ? 6 : 0;
        float[][] out = new float[NanoMegaRigData.BONE_COUNT][9];
        if (form == ToolForm.BOW) {
            float[][] idle = NanoMegaRigData.POSES[baseIdx + 4];
            float[][] drawn = NanoMegaRigData.POSES[baseIdx + 5];
            for (int b = 0; b < NanoMegaRigData.BONE_COUNT; b++) {
                for (int k = 0; k < 9; k++) {
                    out[b][k] = Mth.lerp(bowDraw, idle[b][k], drawn[b][k]);
                }
            }
        } else {
            float[][] src = NanoMegaRigData.POSES[baseIdx + form.id];
            for (int b = 0; b < NanoMegaRigData.BONE_COUNT; b++) {
                System.arraycopy(src[b], 0, out[b], 0, 9);
            }
        }
        // Bone 3 = hub_core_crystal (reactor diamond), Bone 17 = mega_halo (NEVER Bone 16 which is nano_arrow!)
        out[3][5] += timeSec * (mega ? 120.0F : 45.0F);
        if (mega) {
            out[17][5] += timeSec * 90.0F;
        }
        return out;
    }

    private static void stepLiveBones(float[][] target, float speedMult) {
        if (!initialized) {
            for (int b = 0; b < NanoMegaRigData.BONE_COUNT; b++) {
                System.arraycopy(target[b], 0, LIVE_BONES[b], 0, 9);
            }
            initialized = true;
            lastNanos = System.nanoTime();
            return;
        }
        long now = System.nanoTime();
        float dt = Mth.clamp((now - lastNanos) / 1.0e9F, 0.001F, 0.05F);
        lastNanos = now;
        float rate = Math.min(1.0F, dt * speedMult);
        for (int b = 0; b < NanoMegaRigData.BONE_COUNT; b++) {
            for (int k = 0; k < 9; k++) {
                LIVE_BONES[b][k] = Mth.lerp(rate, LIVE_BONES[b][k], target[b][k]);
            }
        }
    }

    @Override
    public void renderByItem(
            ItemStack stack,
            ItemDisplayContext ctx,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        ToolForm form = NanoMultiToolItem.getActiveForm(stack);
        boolean mega = NanoMultiToolItem.isMega(stack, form);
        float bowDraw = 0.0F;
        float timeSec = (System.nanoTime() % 10_000_000_000L) / 1.0e9F;

        boolean isThirdPerson = ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        LocalPlayer player = Minecraft.getInstance().player;
        if ((isThirdPerson || ctx == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.FIRST_PERSON_LEFT_HAND)
                && player != null && player.isUsingItem() && player.getUseItem() == stack) {
            form = ToolForm.BOW;
            mega = NanoMultiToolItem.isMega(stack, ToolForm.BOW);
            int used = stack.getUseDuration(player) - player.getUseItemRemainingTicks();
            bowDraw = Mth.clamp(used / 16.0F, 0.0F, 1.0F);
        }

        float[][] pose;
        if (ctx == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.FIRST_PERSON_LEFT_HAND || isThirdPerson) {
            stepLiveBones(computeTargetPose(form, mega, bowDraw, timeSec), 9.0F);
            pose = LIVE_BONES;
        } else {
            pose = computeTargetPose(form, mega, 0.0F, timeSec);
        }

        poseStack.pushPose();
        applyDisplayTransform(poseStack, ctx, form, mega, bowDraw);
        renderRig(poseStack, buffer, packedLight, pose, timeSec, mega, 0.0F);
        poseStack.popPose();
    }

    /** Public helper used by NanoFirstPersonHandler for our two-handed heavy weapon & pause-in-place morph view! */
    public static void renderLiveRig(
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            ToolForm form,
            boolean mega,
            float bowDraw,
            float morphHighlight,
            float morphSpeed
    ) {
        float timeSec = (System.nanoTime() % 10_000_000_000L) / 1.0e9F;
        stepLiveBones(computeTargetPose(form, mega, bowDraw, timeSec), morphSpeed);
        renderRig(poseStack, buffer, packedLight, LIVE_BONES, timeSec, mega, morphHighlight);
    }

    private static void renderRig(
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            float[][] bonesPose,
            float timeSec,
            boolean mega,
            float morphHighlight
    ) {
        Matrix4f[] boneMatrices = new Matrix4f[NanoMegaRigData.BONE_COUNT];
        for (int i = 0; i < NanoMegaRigData.BONE_COUNT; i++) {
            NanoMegaRigData.BoneDef b = NanoMegaRigData.BONES[i];
            float[] t = bonesPose[i];
            Matrix4f m = b.parentIndex() >= 0 ? new Matrix4f(boneMatrices[b.parentIndex()]) : new Matrix4f().identity();
            m.translate(t[0] / 16.0F, t[1] / 16.0F, t[2] / 16.0F);
            if (Math.abs(t[5]) > 1e-4F) m.rotateZ(t[5] * Mth.DEG_TO_RAD);
            if (Math.abs(t[4]) > 1e-4F) m.rotateY(t[4] * Mth.DEG_TO_RAD);
            if (Math.abs(t[3]) > 1e-4F) m.rotateX(t[3] * Mth.DEG_TO_RAD);
            m.scale(t[6], t[7], t[8]);
            boneMatrices[i] = m;
        }

        // ==================== PASS 1: 256x256 BEVELED OBSIDIAN TITANIUM DIFFUSE ====================
        VertexConsumer diffVc = buffer.getBuffer(RenderType.entityCutoutNoCull(DIFFUSE_TEX));
        drawAllBoxes(poseStack, diffVc, boneMatrices, packedLight, 0.0F, 255, 255, 255, 255);

        // ==================== PASS 2: 256x256 FULL-BRIGHT CRIMSON PLASMA CORE & CONDUITS ====================
        VertexConsumer glowVc = buffer.getBuffer(RenderType.entityTranslucentEmissive(GLOW_TEX));
        drawAllBoxes(poseStack, glowVc, boneMatrices, LightTexture.FULL_BRIGHT, 0.0020F, 255, 255, 255, 255);

        // ==================== PASS 3: TRUE ADDITIVE AMBIENT CRIMSON PLASMA BLOOM HALO ====================
        // RenderType.eyes uses GPU additive blending: black adds nothing, blurred crimson adds rich ambient glow!
        float pulse = 0.78F + 0.22F * Mth.sin(timeSec * (mega ? 5.2F : 3.0F));
        float boost = Mth.clamp((mega ? 1.15F : 0.92F) * pulse + morphHighlight * 0.55F, 0.55F, 1.55F);
        int innerR = Math.min(255, (int) (220 * boost));
        int innerG = Math.min(255, (int) (55 * boost + morphHighlight * 70));
        int innerB = Math.min(255, (int) (72 * boost + morphHighlight * 55));
        int outerR = Math.min(255, (int) (135 * boost));
        int outerG = Math.min(255, (int) (20 * boost));
        int outerB = Math.min(255, (int) (32 * boost));

        VertexConsumer bloomVc = buffer.getBuffer(RenderType.eyes(BLOOM_TEX));
        // Tight hot crimson glow halo around conduits & core
        drawAllBoxes(poseStack, bloomVc, boneMatrices, LightTexture.FULL_BRIGHT, 0.015F, innerR, innerG, innerB, 255);
        // Wider soft ambient crimson aura radiating off the glowing weapon edges
        drawAllBoxes(poseStack, bloomVc, boneMatrices, LightTexture.FULL_BRIGHT, 0.034F, outerR, outerG, outerB, 255);
    }

    private static void drawAllBoxes(
            PoseStack poseStack,
            VertexConsumer vc,
            Matrix4f[] boneMatrices,
            int light,
            float inf,
            int r, int g, int b, int a
    ) {
        for (int i = 0; i < NanoMegaRigData.BONE_COUNT; i++) {
            float m00 = boneMatrices[i].m00();
            if (Math.abs(m00) + Math.abs(boneMatrices[i].m01()) + Math.abs(boneMatrices[i].m02()) < 0.02F) {
                continue;
            }
            poseStack.pushPose();
            poseStack.mulPose(boneMatrices[i]);
            PoseStack.Pose p = poseStack.last();
            for (NanoMegaRigData.BoxDef bx : NanoMegaRigData.BONES[i].boxes()) {
                drawTexturedBox(vc, p, bx, inf, light, r, g, b, a);
            }
            poseStack.popPose();
        }
    }

    private static void drawTexturedBox(
            VertexConsumer vc, PoseStack.Pose pose, NanoMegaRigData.BoxDef box, float inf, int light,
            int r, int g, int b, int a
    ) {
        float x0 = box.x() / 16.0F - inf;
        float y0 = box.y() / 16.0F - inf;
        float z0 = box.z() / 16.0F - inf;
        float x1 = (box.x() + box.dx()) / 16.0F + inf;
        float y1 = (box.y() + box.dy()) / 16.0F + inf;
        float z1 = (box.z() + box.dz()) / 16.0F + inf;

        float u = box.u(), v = box.v(), ix = box.ix(), iy = box.iy(), iz = box.iz();
        float tw = NanoMegaRigData.TEX_W, th = NanoMegaRigData.TEX_H;

        face(vc, pose, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0,
                (u + iz) / tw, v / th, (u + iz + ix) / tw, (v + iz) / th, light, 0, 1, 0, r, g, b, a);
        face(vc, pose, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1,
                (u + iz + ix) / tw, v / th, (u + iz + ix + ix) / tw, (v + iz) / th, light, 0, -1, 0, r, g, b, a);
        face(vc, pose, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1,
                u / tw, (v + iz) / th, (u + iz) / tw, (v + iz + iy) / th, light, -1, 0, 0, r, g, b, a);
        face(vc, pose, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1,
                (u + iz) / tw, (v + iz) / th, (u + iz + ix) / tw, (v + iz + iy) / th, light, 0, 0, 1, r, g, b, a);
        face(vc, pose, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0,
                (u + iz + ix) / tw, (v + iz) / th, (u + iz + ix + iz) / tw, (v + iz + iy) / th, light, 1, 0, 0, r, g, b, a);
        face(vc, pose, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0,
                (u + iz + ix + iz) / tw, (v + iz) / th, (u + iz + ix + iz + ix) / tw, (v + iz + iy) / th, light, 0, 0, -1, r, g, b, a);
    }

    private static void face(
            VertexConsumer vc, PoseStack.Pose pose,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float u0, float v0, float u1, float v1,
            int light, float nx, float ny, float nz,
            int r, int g, int b, int a
    ) {
        Matrix4f m = pose.pose();
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(m, x2, y2, z2).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(m, x3, y3, z3).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    private static void applyDisplayTransform(PoseStack pose, ItemDisplayContext ctx, ToolForm form, boolean mega, float bowDraw) {
        pose.translate(0.5F, 0.5F, 0.5F);
        switch (ctx) {
            case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> {
                if (form == ToolForm.BOW) {
                    pose.translate(0.0F, -0.10F, 0.08F);
                    pose.mulPose(Axis.YP.rotationDegrees(90.0F));
                    pose.mulPose(Axis.XP.rotationDegrees(-6.0F));
                    float s = mega ? 0.62F : 0.70F;
                    pose.scale(s, s, s);
                    pose.translate(0.0F, -0.52F, 0.0F);
                } else {
                    pose.translate(0.0F, -0.05F, 0.06F);
                    pose.mulPose(Axis.YP.rotationDegrees(90.0F));
                    pose.mulPose(Axis.ZP.rotationDegrees(-12.0F));
                    float s = mega ? 0.76F : 0.80F;
                    pose.scale(s, s, s);
                    pose.translate(0.0F, -0.35F, 0.0F);
                }
            }
            case GUI -> {
                pose.translate(0.02F, -0.04F, 0.0F);
                pose.mulPose(Axis.ZP.rotationDegrees(-35.0F));
                pose.mulPose(Axis.YP.rotationDegrees(18.0F));
                float s = mega ? 0.44F : 0.50F;
                pose.scale(s, s, s);
                pose.translate(0.0F, -0.68F, 0.0F);
            }
            case GROUND -> {
                pose.translate(0.0F, 0.08F, 0.0F);
                pose.scale(0.45F, 0.45F, 0.45F);
                pose.translate(0.0F, -0.5F, 0.0F);
            }
            default -> {
                pose.scale(0.55F, 0.55F, 0.55F);
                pose.translate(0.0F, -0.55F, 0.0F);
            }
        }
    }
}
