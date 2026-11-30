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
 * 3D animated monolithic obsidian-black & glowing crimson renderer for the Nano Multi-Tool.
 * Strictly separates Pass 1 (obsidian solid) and Pass 2 (crimson emissive) so only ONE
 * VertexConsumer is active at any time (safe for MC 1.21.1 BufferSource & Sodium/Flywheel/Iris).
 */
public final class NanoToolItemRenderer extends BlockEntityWithoutLevelRenderer {
    public static final ResourceLocation OBSIDIAN_TEX = NanoMultiToolMod.id("textures/entity/nano_obsidian.png");
    public static final ResourceLocation CRIMSON_TEX = NanoMultiToolMod.id("textures/entity/nano_crimson.png");

    private static final float[] FORM_WEIGHTS = {1.0F, 0.0F, 0.0F, 0.0F, 0.0F};
    private static float smoothedMega = 0.0F;
    private static long lastFrameNanos = 0L;

    public NanoToolItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    private static void stepMorph(ToolForm target, boolean isMega) {
        long now = System.nanoTime();
        float dt = lastFrameNanos == 0L ? 0.016F : Mth.clamp((now - lastFrameNanos) / 1.0e9F, 0.001F, 0.05F);
        lastFrameNanos = now;
        float rate = Math.min(1.0F, dt * 15.0F);
        for (int i = 0; i < 5; i++) {
            float goal = (i == target.id) ? 1.0F : 0.0F;
            FORM_WEIGHTS[i] = Mth.lerp(rate, FORM_WEIGHTS[i], goal);
        }
        smoothedMega = Mth.lerp(rate, smoothedMega, isMega ? 1.0F : 0.0F);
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

        boolean inHand = ctx == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || ctx == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                || ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;

        float wPick, wShov, wAxe, wSword, wBow, megaF;
        float bowPull = 0.0F;
        if (inHand) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null && player.isUsingItem() && player.getUseItem() == stack) {
                form = ToolForm.BOW;
                mega = NanoMultiToolItem.isMega(stack, ToolForm.BOW);
                int used = stack.getUseDuration(player) - player.getUseItemRemainingTicks();
                bowPull = Mth.clamp(used / 16.0F, 0.0F, 1.0F);
            }
            stepMorph(form, mega);
            wPick = FORM_WEIGHTS[0];
            wShov = FORM_WEIGHTS[1];
            wAxe = FORM_WEIGHTS[2];
            wSword = FORM_WEIGHTS[3];
            wBow = FORM_WEIGHTS[4];
            megaF = smoothedMega;
        } else {
            wPick = form == ToolForm.PICKAXE ? 1.0F : 0.0F;
            wShov = form == ToolForm.SHOVEL ? 1.0F : 0.0F;
            wAxe = form == ToolForm.AXE ? 1.0F : 0.0F;
            wSword = form == ToolForm.SWORD ? 1.0F : 0.0F;
            wBow = form == ToolForm.BOW ? 1.0F : 0.0F;
            megaF = mega ? 1.0F : 0.0F;
        }

        poseStack.pushPose();
        applyDisplayTransform(poseStack, ctx, wBow, bowPull, megaF);
        float megaScale = 1.0F + megaF * 0.24F;
        poseStack.scale(megaScale, megaScale, megaScale);

        float shaftLen = 0.72F - wSword * 0.28F - wBow * 0.36F;
        float coreY = 0.26F - wSword * 0.36F - wBow * 0.24F;

        // ==================== PASS 1: ALL OBSIDIAN-BLACK SOLID PARTS ====================
        VertexConsumer darkVc = buffer.getBuffer(RenderType.entitySolid(OBSIDIAN_TEX));

        drawBox(poseStack, darkVc, 0.0F, -0.18F + shaftLen * 0.35F, 0.0F, 0.042F, shaftLen * 0.5F, 0.042F, packedLight, 34, 36, 44, 255);
        drawBox(poseStack, darkVc, 0.0F, -0.44F, 0.0F, 0.056F, 0.055F, 0.056F, packedLight, 24, 26, 32, 255);
        drawBox(poseStack, darkVc, 0.0F, coreY, 0.0F, 0.072F, 0.072F, 0.068F, packedLight, 22, 24, 30, 255);

        for (int side : new int[]{-1, 1}) {
            boolean isLeft = side < 0;
            float tx = side * (wPick * 0.22F + wShov * 0.075F + (isLeft ? wAxe * 0.18F : wAxe * 0.10F) + wSword * 0.13F + wBow * 0.02F);
            float ty = coreY + wPick * (-0.02F) + wShov * 0.18F + wAxe * 0.01F + wSword * (-0.02F) + wBow * (side * 0.30F);
            float tz = wBow * (-0.12F - bowPull * 0.06F);
            float rotZ = side * (wPick * -18.0F + (isLeft ? wAxe * -8.0F : wAxe * 14.0F) + wSword * 16.0F);
            float rotX = wBow * (side * (24.0F + bowPull * 16.0F));
            float hx = wPick * (0.18F + megaF * 0.06F) + wShov * (0.088F + megaF * 0.045F)
                    + (isLeft ? wAxe * (0.17F + megaF * 0.07F) : wAxe * (0.095F + megaF * 0.04F))
                    + wSword * (0.11F + megaF * 0.04F) + wBow * 0.036F;
            float hy = wPick * (0.044F + megaF * 0.018F) + wShov * (0.165F + megaF * 0.04F)
                    + (isLeft ? wAxe * (0.175F + megaF * 0.065F) : wAxe * (0.065F + megaF * 0.025F))
                    + wSword * 0.036F + wBow * (0.26F + megaF * 0.08F);
            float hz = 0.034F + wBow * 0.018F;

            poseStack.pushPose();
            poseStack.translate(tx, ty, tz);
            poseStack.mulPose(Axis.ZP.rotationDegrees(rotZ));
            poseStack.mulPose(Axis.XP.rotationDegrees(rotX));
            drawBox(poseStack, darkVc, 0.0F, 0.0F, 0.0F, hx, hy, hz, packedLight, 26, 28, 36, 255);
            poseStack.popPose();
        }

        if (wSword > 0.04F) {
            float bLen = (0.48F + megaF * 0.22F) * wSword;
            float bWid = 0.062F + megaF * 0.028F;
            drawBox(poseStack, darkVc, 0.0F, coreY + 0.06F + bLen, 0.0F, bWid, bLen, 0.026F, packedLight, 22, 24, 30, 255);
        }
        if (wShov > 0.04F) {
            float sH = (0.165F + megaF * 0.04F) * wShov;
            drawBox(poseStack, darkVc, 0.0F, coreY + 0.18F, 0.0F, 0.075F, sH, 0.034F, packedLight, 30, 32, 40, 255);
        }

        // ==================== PASS 2: ALL GLOWING CRIMSON TECH PARTS ====================
        VertexConsumer glowVc = buffer.getBuffer(RenderType.entityTranslucentEmissive(CRIMSON_TEX));

        drawBox(poseStack, glowVc, 0.0F, -0.12F, 0.0F, 0.046F, 0.14F, 0.018F, LightTexture.FULL_BRIGHT, 255, 28, 42, 245);
        drawBox(poseStack, glowVc, 0.0F, coreY, 0.0F, 0.078F, 0.032F + megaF * 0.014F, 0.074F, LightTexture.FULL_BRIGHT, 255, 24, 38, 255);

        for (int side : new int[]{-1, 1}) {
            boolean isLeft = side < 0;
            float tx = side * (wPick * 0.22F + wShov * 0.075F + (isLeft ? wAxe * 0.18F : wAxe * 0.10F) + wSword * 0.13F + wBow * 0.02F);
            float ty = coreY + wPick * (-0.02F) + wShov * 0.18F + wAxe * 0.01F + wSword * (-0.02F) + wBow * (side * 0.30F);
            float tz = wBow * (-0.12F - bowPull * 0.06F);
            float rotZ = side * (wPick * -18.0F + (isLeft ? wAxe * -8.0F : wAxe * 14.0F) + wSword * 16.0F);
            float rotX = wBow * (side * (24.0F + bowPull * 16.0F));
            float hx = wPick * (0.18F + megaF * 0.06F) + wShov * (0.088F + megaF * 0.045F)
                    + (isLeft ? wAxe * (0.17F + megaF * 0.07F) : wAxe * (0.095F + megaF * 0.04F))
                    + wSword * (0.11F + megaF * 0.04F) + wBow * 0.036F;
            float hy = wPick * (0.044F + megaF * 0.018F) + wShov * (0.165F + megaF * 0.04F)
                    + (isLeft ? wAxe * (0.175F + megaF * 0.065F) : wAxe * (0.065F + megaF * 0.025F))
                    + wSword * 0.036F + wBow * (0.26F + megaF * 0.08F);
            float hz = 0.034F + wBow * 0.018F;

            poseStack.pushPose();
            poseStack.translate(tx, ty, tz);
            poseStack.mulPose(Axis.ZP.rotationDegrees(rotZ));
            poseStack.mulPose(Axis.XP.rotationDegrees(rotX));
            drawBox(poseStack, glowVc,
                    side * (wPick * 0.03F + (isLeft ? wAxe * 0.04F : 0.0F)),
                    wShov * 0.03F,
                    0.0F,
                    hx * (wPick > 0.5F || wAxe > 0.5F ? 1.04F : 1.03F),
                    hy * (wShov > 0.5F ? 1.03F : 0.42F + megaF * 0.18F),
                    hz * 0.45F,
                    LightTexture.FULL_BRIGHT, 255, 22, 36, 248);
            poseStack.popPose();
        }

        if (wSword > 0.04F) {
            float bLen = (0.48F + megaF * 0.22F) * wSword;
            float bWid = 0.062F + megaF * 0.028F;
            drawBox(poseStack, glowVc, 0.0F, coreY + 0.06F + bLen, 0.0F, bWid * 1.12F, bLen * 1.02F, 0.011F, LightTexture.FULL_BRIGHT, 255, 22, 38, 250);
            drawBox(poseStack, glowVc, 0.0F, coreY + 0.08F + bLen * 2.04F, 0.0F, bWid * 0.52F, 0.075F, 0.012F, LightTexture.FULL_BRIGHT, 255, 68, 78, 250);
        }
        if (wShov > 0.04F) {
            float sH = (0.165F + megaF * 0.04F) * wShov;
            drawBox(poseStack, glowVc, 0.0F, coreY + 0.18F + sH, 0.0F, 0.155F + megaF * 0.055F, 0.016F, 0.024F, LightTexture.FULL_BRIGHT, 255, 26, 40, 245);
        }
        if (wBow > 0.08F) {
            float tipY = 0.52F + megaF * 0.14F;
            float tipZ = -0.22F - bowPull * 0.11F;
            float nockZ = tipZ - 0.04F - bowPull * 0.32F;
            drawLaserLine(poseStack, glowVc, 0.0F, coreY + tipY, tipZ, 0.0F, coreY, nockZ, 0.014F, 255, 38, 52, (int) (wBow * 245));
            drawLaserLine(poseStack, glowVc, 0.0F, coreY - tipY, tipZ, 0.0F, coreY, nockZ, 0.014F, 255, 38, 52, (int) (wBow * 245));
            if (bowPull > 0.05F) {
                float boltLen = 0.36F + megaF * 0.12F;
                drawBox(poseStack, glowVc, 0.0F, coreY, nockZ + boltLen, 0.018F + megaF * 0.008F, 0.018F + megaF * 0.008F, boltLen,
                        LightTexture.FULL_BRIGHT, 255, 60, 72, 255);
            }
        }

        poseStack.popPose();
    }

    private static void applyDisplayTransform(PoseStack pose, ItemDisplayContext ctx, float wBow, float bowPull, float megaF) {
        pose.translate(0.5F, 0.5F, 0.5F);
        switch (ctx) {
            case FIRST_PERSON_RIGHT_HAND -> {
                pose.translate(0.08F - wBow * 0.14F, 0.05F, -0.05F + bowPull * 0.12F);
                pose.mulPose(Axis.YP.rotationDegrees(-78.0F + wBow * 78.0F));
                pose.mulPose(Axis.ZP.rotationDegrees(-14.0F));
                pose.scale(0.95F, 0.95F, 0.95F);
            }
            case FIRST_PERSON_LEFT_HAND -> {
                pose.translate(-0.08F + wBow * 0.14F, 0.05F, -0.05F + bowPull * 0.12F);
                pose.mulPose(Axis.YP.rotationDegrees(78.0F - wBow * 78.0F));
                pose.mulPose(Axis.ZP.rotationDegrees(14.0F));
                pose.scale(0.95F, 0.95F, 0.95F);
            }
            case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> {
                pose.translate(0.0F, 0.16F, 0.04F);
                pose.mulPose(Axis.XP.rotationDegrees(-25.0F + wBow * 25.0F));
                pose.mulPose(Axis.YP.rotationDegrees(ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND ? -90.0F + wBow * 90.0F : 90.0F - wBow * 90.0F));
                pose.scale(0.88F, 0.88F, 0.88F);
            }
            case GUI -> {
                pose.translate(0.0F, -0.02F, 0.0F);
                pose.mulPose(Axis.ZP.rotationDegrees(-38.0F));
                pose.mulPose(Axis.YP.rotationDegrees(22.0F));
                float s = 0.88F / (1.0F + megaF * 0.14F);
                pose.scale(s, s, s);
            }
            case GROUND -> {
                pose.translate(0.0F, 0.12F, 0.0F);
                pose.scale(0.65F, 0.65F, 0.65F);
            }
            default -> {
                pose.scale(0.85F, 0.85F, 0.85F);
            }
        }
    }

    private static void drawLaserLine(PoseStack pose, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, float r, int cr, int cg, int cb, int a) {
        PoseStack.Pose p = pose.last();
        quad(vc, p, x0 - r, y0, z0, x0 + r, y0, z0, x1 + r, y1, z1, x1 - r, y1, z1, LightTexture.FULL_BRIGHT, cr, cg, cb, a);
        quad(vc, p, x0, y0, z0 - r, x0, y0, z0 + r, x1, y1, z1 + r, x1, y1, z1 - r, LightTexture.FULL_BRIGHT, cr, cg, cb, a);
    }

    private static void drawBox(PoseStack poseStack, VertexConsumer vc, float cx, float cy, float cz, float hx, float hy, float hz, int light, int r, int g, int b, int a) {
        PoseStack.Pose p = poseStack.last();
        float x0 = cx - hx, x1 = cx + hx;
        float y0 = cy - hy, y1 = cy + hy;
        float z0 = cz - hz, z1 = cz + hz;
        quad(vc, p, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, light, r, g, b, a);
        quad(vc, p, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, light, r, g, b, a);
        quad(vc, p, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, light, (int) (r * 0.85F), (int) (g * 0.85F), (int) (b * 0.85F), a);
        quad(vc, p, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, light, (int) (r * 0.85F), (int) (g * 0.85F), (int) (b * 0.85F), a);
        quad(vc, p, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, light, Math.min(255, (int) (r * 1.15F)), Math.min(255, (int) (g * 1.15F)), Math.min(255, (int) (b * 1.15F)), a);
        quad(vc, p, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, light, (int) (r * 0.72F), (int) (g * 0.72F), (int) (b * 0.72F), a);
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose pose, float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, int light, int r, int g, int b, int a) {
        Matrix4f m = pose.pose();
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(m, x2, y2, z2).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(m, x3, y3, z3).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }
}
