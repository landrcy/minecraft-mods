package dev.nullaperture.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import dev.nullaperture.NullApertureMod;
import dev.nullaperture.entity.NullPylonEntity;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * Floating-Segment Dark Obelisk Renderer (Option 3 + Option 2 v2.0).
 * Tall tapered cold-alloy dark-steel monolith with real UV-mapped armor plating,
 * splayed armored buttresses, and 3 upper emitter segments & halo rings that physically
 * detach and levitate apart with glowing white-gold/amber plasma cores and crackling lightning gaps.
 */
public class NullPylonRenderer extends EntityRenderer<NullPylonEntity> {
    private static final ResourceLocation TEX =
            ResourceLocation.fromNamespaceAndPath(NullApertureMod.MOD_ID, "textures/entity/null_pylon.png");
    private static final ResourceLocation HALO_TEX =
            ResourceLocation.fromNamespaceAndPath(NullApertureMod.MOD_ID, "textures/vfx/photon_halo.png");

    public NullPylonRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(NullPylonEntity pylon, float entityYaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-pylon.getFacingYaw()));

        if (pylon.isCollapsed()) {
            pose.mulPose(Axis.XP.rotationDegrees(pylon.getCollapseAngle()));
        }

        float deploy = pylon.getDeployProgress();
        float chg = pylon.getBeamCharge();
        float time = (pylon.tickCount + partialTick) * 0.08f;

        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEX));

        // 1. Anchored Tapered Dark-Alloy Monolith Base (0.0 -> 6.8 blocks)
        drawTaperedPrism(pose, vc, 0.0f, 1.8f, 1.55f, 1.30f, packedLight, false);
        drawTaperedPrism(pose, vc, 1.8f, 6.6f, 1.30f, 0.92f, packedLight, false);

        // 4 Splayed Armored Hydraulic Buttresses locked into the ground
        float legSpread = 0.25f + deploy * 0.85f;
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(i * 90.0f + 45.0f));
            pose.translate(0.0, 2.2, 0.85 + legSpread * 0.45);
            pose.mulPose(Axis.XP.rotationDegrees(14.0f + deploy * 22.0f));
            drawTexturedBox(pose, vc, -0.34f, -2.6f, -0.30f, 0.34f, 1.4f, 0.36f, packedLight, false);
            // Glowing amber hydraulic lock band
            drawTexturedBox(pose, vc, -0.20f, -1.5f, 0.34f, 0.20f, 0.3f, 0.42f, 0x00F000F0, true);
            pose.popPose();
        }

        // 2. Floating Segment #1 (detaches smoothly upward when deployed!)
        float gap1 = deploy * 1.35f + (deploy > 0.2f ? (float) Math.sin(time * 1.4f) * 0.14f : 0.0f);
        float seg1Y = 6.7f + gap1;
        pose.pushPose();
        pose.translate(0.0, seg1Y, 0.0);
        pose.mulPose(Axis.YP.rotationDegrees(deploy * time * 14.0f));
        drawTaperedPrism(pose, vc, 0.0f, 2.1f, 0.96f, 0.78f, packedLight, false);
        // Emissive reactor collar band on underside
        drawTaperedPrism(pose, vc, -0.18f, 0.05f, 0.82f, 0.88f, 0x00F000F0, true);
        pose.popPose();

        // 3. Floating Segment #2 (counter-rotating dark-alloy emitter ring + fins)
        float gap2 = deploy * 2.85f + (deploy > 0.2f ? (float) Math.cos(time * 1.7f) * 0.16f : 0.0f);
        float seg2Y = 8.9f + gap2;
        pose.pushPose();
        pose.translate(0.0, seg2Y, 0.0);
        pose.mulPose(Axis.YP.rotationDegrees(-deploy * time * 22.0f));
        drawTaperedPrism(pose, vc, 0.0f, 1.75f, 0.80f, 0.62f, packedLight, false);
        drawTaperedPrism(pose, vc, -0.15f, 0.05f, 0.68f, 0.72f, 0x00F000F0, true);
        // 4 Hovering Angled Emitter Prongs around Ring #2
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(i * 90.0f));
            pose.translate(0.0, 0.8f, 0.88f + deploy * 0.42f);
            pose.mulPose(Axis.XP.rotationDegrees(-12.0f - deploy * 18.0f));
            drawTexturedBox(pose, vc, -0.16f, -0.9f, -0.14f, 0.16f, 1.6f, 0.16f, packedLight, false);
            pose.popPose();
        }
        pose.popPose();

        // 4. Floating Crown Spire #3 (apex focal tip at ~13.8 blocks)
        float gap3 = deploy * 4.10f + (deploy > 0.2f ? (float) Math.sin(time * 2.1f + 1.2f) * 0.18f : 0.0f);
        float seg3Y = 10.6f + gap3;
        pose.pushPose();
        pose.translate(0.0, seg3Y, 0.0);
        pose.mulPose(Axis.YP.rotationDegrees(deploy * time * 30.0f));
        drawTaperedPrism(pose, vc, 0.0f, 1.9f, 0.56f, 0.16f, packedLight, false);
        pose.popPose();

        // Flush solid geometry before rendering additive glowing plasma gaps
        if (buffers instanceof MultiBufferSource.BufferSource bs) {
            bs.endBatch(RenderType.entityCutoutNoCull(TEX));
        }

        // 5. Additive Glowing White-Gold Plasma Cores & Crackling Arcs Inside the Floating Gaps!
        if (deploy > 0.12f && !pylon.isCollapsed()) {
            renderPlasmaGaps(pose, seg1Y, seg2Y, seg3Y, deploy, chg, time);
        }

        pose.popPose();
        super.render(pylon, entityYaw, partialTick, pose, buffers, packedLight);
    }

    private void renderPlasmaGaps(PoseStack pose, float seg1Y, float seg2Y, float seg3Y,
                                  float deploy, float chg, float time) {
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, HALO_TEX);

        Matrix4f m = pose.last().pose();
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

        float intensity = Math.min(1.0f, deploy * 0.7f + chg * 0.6f);
        float[] gapYs = { (6.6f + seg1Y) * 0.5f, (seg1Y + 2.1f + seg2Y) * 0.5f, (seg2Y + 1.75f + seg3Y) * 0.5f };
        float[] radii = { 1.45f, 1.25f, 1.05f };

        // Crossed additive plasma flare planes inside every detached gap + apex focal flare
        for (int g = 0; g < gapYs.length; g++) {
            float gy = gapYs[g];
            float r = radii[g] * (0.85f + 0.25f * (float) Math.sin(time * 4.5f + g));
            addCrossedGlow(bb, m, gy, r, 1.0f, 0.78f, 0.28f, 0.90f * intensity);
            addCrossedGlow(bb, m, gy, r * 0.52f, 1.0f, 0.98f, 0.88f, 0.98f * intensity);
        }
        // Apex emitter focal orb
        float apexY = seg3Y + 1.1f;
        float apexR = 1.65f + chg * 1.45f;
        addCrossedGlow(bb, m, apexY, apexR, 1.0f, 0.66f, 0.16f, 0.85f * intensity);
        addCrossedGlow(bb, m, apexY, apexR * 0.48f, 1.0f, 0.98f, 0.90f, 1.0f * intensity);

        MeshData mesh = bb.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
    }

    private static void addCrossedGlow(BufferBuilder bb, Matrix4f m, float y, float r,
                                       float cr, float cg, float cb, float ca) {
        // Plane X-Y
        bb.addVertex(m, -r, y - r, 0).setUv(0, 1).setColor(cr, cg, cb, ca);
        bb.addVertex(m,  r, y - r, 0).setUv(1, 1).setColor(cr, cg, cb, ca);
        bb.addVertex(m,  r, y + r, 0).setUv(1, 0).setColor(cr, cg, cb, ca);
        bb.addVertex(m, -r, y + r, 0).setUv(0, 0).setColor(cr, cg, cb, ca);
        // Plane Z-Y
        bb.addVertex(m, 0, y - r, -r).setUv(0, 1).setColor(cr, cg, cb, ca);
        bb.addVertex(m, 0, y - r,  r).setUv(1, 1).setColor(cr, cg, cb, ca);
        bb.addVertex(m, 0, y + r,  r).setUv(1, 0).setColor(cr, cg, cb, ca);
        bb.addVertex(m, 0, y + r, -r).setUv(0, 0).setColor(cr, cg, cb, ca);
        // Horizontal X-Z halo
        bb.addVertex(m, -r, y, -r).setUv(0, 1).setColor(cr, cg, cb, ca * 0.8f);
        bb.addVertex(m,  r, y, -r).setUv(1, 1).setColor(cr, cg, cb, ca * 0.8f);
        bb.addVertex(m,  r, y,  r).setUv(1, 0).setColor(cr, cg, cb, ca * 0.8f);
        bb.addVertex(m, -r, y,  r).setUv(0, 0).setColor(cr, cg, cb, ca * 0.8f);
    }

    private static void drawTaperedPrism(PoseStack pose, VertexConsumer vc, float y0, float y1,
                                         float r0, float r1, int light, boolean emissive) {
        PoseStack.Pose p = pose.last();
        Matrix4f m = p.pose();
        float v0 = emissive ? 0.76f : 0.0f;
        float v1 = emissive ? 0.99f : 0.72f;
        int col = emissive ? 0xFFFFFFFF : 0xFFE6ECF2;

        // 4 tapered side walls
        quad(vc, m, p, -r0, y0, -r0,  r0, y0, -r0,  r1, y1, -r1, -r1, y1, -r1, 0, v1, 1, v0, 0, 0, -1, col, light);
        quad(vc, m, p,  r0, y0,  r0, -r0, y0,  r0, -r1, y1,  r1,  r1, y1,  r1, 0, v1, 1, v0, 0, 0,  1, col, light);
        quad(vc, m, p, -r0, y0,  r0, -r0, y0, -r0, -r1, y1, -r1, -r1, y1,  r1, 0, v1, 1, v0, -1, 0, 0, col, light);
        quad(vc, m, p,  r0, y0, -r0,  r0, y0,  r0,  r1, y1,  r1,  r1, y1, -r1, 0, v1, 1, v0,  1, 0, 0, col, light);
        // Top & bottom caps
        quad(vc, m, p, -r1, y1,  r1,  r1, y1,  r1,  r1, y1, -r1, -r1, y1, -r1, 0, v1, 0.5f, v0, 0, 1, 0, col, light);
        quad(vc, m, p, -r0, y0, -r0,  r0, y0, -r0,  r0, y0,  r0, -r0, y0,  r0, 0, v1, 0.5f, v0, 0, -1, 0, col, light);
    }

    private static void drawTexturedBox(PoseStack pose, VertexConsumer vc,
                                        float x0, float y0, float z0,
                                        float x1, float y1, float z1, int light, boolean emissive) {
        PoseStack.Pose p = pose.last();
        Matrix4f m = p.pose();
        float v0 = emissive ? 0.76f : 0.0f;
        float v1 = emissive ? 0.99f : 0.72f;
        int col = emissive ? 0xFFFFFFFF : 0xFFE6ECF2;

        quad(vc, m, p, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, 0, v1, 0.5f, v0, 0, 0, -1, col, light);
        quad(vc, m, p, x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, 0, v1, 0.5f, v0, 0, 0,  1, col, light);
        quad(vc, m, p, x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, 0, v1, 0.5f, v0, -1, 0, 0, col, light);
        quad(vc, m, p, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, 0, v1, 0.5f, v0,  1, 0, 0, col, light);
        quad(vc, m, p, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, v1, 0.5f, v0, 0, 1, 0, col, light);
        quad(vc, m, p, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, v1, 0.5f, v0, 0, -1, 0, col, light);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, PoseStack.Pose p,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3,
                             float u0, float v0, float u1, float v1,
                             float nx, float ny, float nz, int argb, int light) {
        vc.addVertex(m, x0, y0, z0).setColor(argb).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
        vc.addVertex(m, x1, y1, z1).setColor(argb).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
        vc.addVertex(m, x2, y2, z2).setColor(argb).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
        vc.addVertex(m, x3, y3, z3).setColor(argb).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
    }

    @Override
    public ResourceLocation getTextureLocation(NullPylonEntity entity) {
        return TEX;
    }
}
