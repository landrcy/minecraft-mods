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
 * Renders the EXACT 40-cube, 23-bone hierarchical monolithic Blockbench model (NanoMegaRigData)
 * using the exact 256x256 nano_mega_diffuse.png (Pass 1) and nano_mega_glow.png (Pass 2) textures.
 * Smoothly interpolates every bone in real time during Base & MEGA morphs and bow draw!
 */
public final class NanoToolItemRenderer extends BlockEntityWithoutLevelRenderer {
    public static final ResourceLocation DIFFUSE_TEX = NanoMultiToolMod.id("textures/entity/nano_mega_diffuse.png");
    public static final ResourceLocation GLOW_TEX = NanoMultiToolMod.id("textures/entity/nano_mega_glow.png");

    // Smoothed live bone transforms [boneIndex][9] for fluid first-person / held morphing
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
        // Subtle live spinning reactor diamond & MEGA overdrive halo!
        out[3][5] += timeSec * (mega ? 120.0F : 45.0F); // hub_core_crystal rz
        if (mega) {
            out[16][5] += timeSec * 90.0F; // mega_halo rz
        }
        return out;
    }

    private static void stepLiveBones(float[][] target) {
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
        float rate = Math.min(1.0F, dt * 13.5F);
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
            stepLiveBones(computeTargetPose(form, mega, bowDraw, timeSec));
            pose = LIVE_BONES;
        } else {
            pose = computeTargetPose(form, mega, 0.0F, timeSec);
        }

        poseStack.pushPose();
        applyDisplayTransform(poseStack, ctx, form, mega, bowDraw);
        renderRig(poseStack, buffer, packedLight, pose);
        poseStack.popPose();
    }

    /** Public helper used by NanoFirstPersonHandler for our two-handed heavy weapon view! */
    public static void renderLiveRig(
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            ToolForm form,
            boolean mega,
            float bowDraw
    ) {
        float timeSec = (System.nanoTime() % 10_000_000_000L) / 1.0e9F;
        stepLiveBones(computeTargetPose(form, mega, bowDraw, timeSec));
        renderRig(poseStack, buffer, packedLight, LIVE_BONES);
    }

    private static void renderRig(PoseStack poseStack, MultiBufferSource buffer, int packedLight, float[][] bonesPose) {
        // Compute hierarchical world matrices for all 23 bones once
        Matrix4f[] boneMatrices = new Matrix4f[NanoMegaRigData.BONE_COUNT];
        for (int i = 0; i < NanoMegaRigData.BONE_COUNT; i++) {
            NanoMegaRigData.BoneDef b = NanoMegaRigData.BONES[i];
            float[] t = bonesPose[i];
            Matrix4f m = b.parentIndex() >= 0 ? new Matrix4f(boneMatrices[b.parentIndex()]) : new Matrix4f().identity();
            m.translate(t[0] / 16.0F, t[1] / 16.0F, t[2] / 16.0F);
            // Match Blockbench / Python Z -> Y -> X Euler rotation order
            if (Math.abs(t[5]) > 1e-4F) m.rotateZ(t[5] * Mth.DEG_TO_RAD);
            if (Math.abs(t[4]) > 1e-4F) m.rotateY(t[4] * Mth.DEG_TO_RAD);
            if (Math.abs(t[3]) > 1e-4F) m.rotateX(t[3] * Mth.DEG_TO_RAD);
            m.scale(t[6], t[7], t[8]);
            boneMatrices[i] = m;
        }

        // ==================== PASS 1: 256x256 BEVELED OBSIDIAN DIFFUSE ATLAS ====================
        VertexConsumer diffVc = buffer.getBuffer(RenderType.entityCutoutNoCull(DIFFUSE_TEX));
        drawAllBoxes(poseStack, diffVc, boneMatrices, packedLight, false);

        // ==================== PASS 2: 256x256 FULL-BRIGHT CRIMSON PLASMA GLOW ATLAS ====================
        VertexConsumer glowVc = buffer.getBuffer(RenderType.entityTranslucentEmissive(GLOW_TEX));
        drawAllBoxes(poseStack, glowVc, boneMatrices, LightTexture.FULL_BRIGHT, true);
    }

    private static void drawAllBoxes(PoseStack poseStack, VertexConsumer vc, Matrix4f[] boneMatrices, int light, boolean inflateGlow) {
        float inf = inflateGlow ? 0.0018F : 0.0F;
        for (int i = 0; i < NanoMegaRigData.BONE_COUNT; i++) {
            // Skip stowed bones (scale ~ 0.001)
            float m00 = boneMatrices[i].m00(), m11 = boneMatrices[i].m11(), m22 = boneMatrices[i].m22();
            if (Math.abs(m00) + Math.abs(boneMatrices[i].m01()) + Math.abs(boneMatrices[i].m02()) < 0.02F) {
                continue;
            }
            poseStack.pushPose();
            poseStack.mulPose(boneMatrices[i]);
            PoseStack.Pose p = poseStack.last();
            for (NanoMegaRigData.BoxDef bx : NanoMegaRigData.BONES[i].boxes()) {
                drawTexturedBox(vc, p, bx, inf, light);
            }
            poseStack.popPose();
        }
    }

    private static void drawTexturedBox(VertexConsumer vc, PoseStack.Pose pose, NanoMegaRigData.BoxDef b, float inf, int light) {
        float x0 = b.x() / 16.0F - inf;
        float y0 = b.y() / 16.0F - inf;
        float z0 = b.z() / 16.0F - inf;
        float x1 = (b.x() + b.dx()) / 16.0F + inf;
        float y1 = (b.y() + b.dy()) / 16.0F + inf;
        float z1 = (b.z() + b.dz()) / 16.0F + inf;

        float u = b.u(), v = b.v(), ix = b.ix(), iy = b.iy(), iz = b.iz();
        float tw = NanoMegaRigData.TEX_W, th = NanoMegaRigData.TEX_H;

        // Exact UV face mapping matching build_mega_multitool.py paint_clean_box:
        // top:    (u + iz, v, ix, iz)
        face(vc, pose, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0,
                (u + iz) / tw, v / th, (u + iz + ix) / tw, (v + iz) / th, light, 0, 1, 0);
        // bottom: (u + iz + ix, v, ix, iz)
        face(vc, pose, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1,
                (u + iz + ix) / tw, v / th, (u + iz + ix + ix) / tw, (v + iz) / th, light, 0, -1, 0);
        // right (-X): (u, v + iz, iz, iy)
        face(vc, pose, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1,
                u / tw, (v + iz) / th, (u + iz) / tw, (v + iz + iy) / th, light, -1, 0, 0);
        // front (+Z): (u + iz, v + iz, ix, iy)
        face(vc, pose, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1,
                (u + iz) / tw, (v + iz) / th, (u + iz + ix) / tw, (v + iz + iy) / th, light, 0, 0, 1);
        // left (+X): (u + iz + ix, v + iz, iz, iy)
        face(vc, pose, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0,
                (u + iz + ix) / tw, (v + iz) / th, (u + iz + ix + iz) / tw, (v + iz + iy) / th, light, 1, 0, 0);
        // back (-Z): (u + iz + ix + iz, v + iz, ix, iy)
        face(vc, pose, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0,
                (u + iz + ix + iz) / tw, (v + iz) / th, (u + iz + ix + iz + ix) / tw, (v + iz + iy) / th, light, 0, 0, -1);
    }

    private static void face(
            VertexConsumer vc, PoseStack.Pose pose,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float u0, float v0, float u1, float v1,
            int light, float nx, float ny, float nz
    ) {
        Matrix4f m = pose.pose();
        vc.addVertex(m, x0, y0, z0).setColor(255, 255, 255, 255).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(m, x1, y1, z1).setColor(255, 255, 255, 255).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(m, x2, y2, z2).setColor(255, 255, 255, 255).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(m, x3, y3, z3).setColor(255, 255, 255, 255).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    private static void applyDisplayTransform(PoseStack pose, ItemDisplayContext ctx, ToolForm form, boolean mega, float bowDraw) {
        pose.translate(0.5F, 0.5F, 0.5F);
        switch (ctx) {
            case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> {
                if (form == ToolForm.BOW) {
                    // Clean upright third-person Compound Bow / MEGA Railbow aiming straight forward!
                    pose.translate(0.0F, -0.10F, 0.08F);
                    pose.mulPose(Axis.YP.rotationDegrees(90.0F));
                    pose.mulPose(Axis.XP.rotationDegrees(-6.0F));
                    float s = mega ? 0.62F : 0.70F;
                    pose.scale(s, s, s);
                    pose.translate(0.0F, -0.52F, 0.0F);
                } else {
                    // Big weighty two-handed weapon in third person
                    pose.translate(0.0F, -0.05F, 0.06F);
                    pose.mulPose(Axis.YP.rotationDegrees(90.0F));
                    pose.mulPose(Axis.ZP.rotationDegrees(-12.0F));
                    float s = mega ? 0.76F : 0.80F;
                    pose.scale(s, s, s);
                    pose.translate(0.0F, -0.35F, 0.0F);
                }
            }
            case GUI -> {
                // Crisp full silhouette in inventory & hotbar (zero cropping!)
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
