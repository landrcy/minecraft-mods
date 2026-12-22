package dev.nullaperture.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.nullaperture.NullApertureMod;
import dev.nullaperture.entity.NullPylonEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Sleek Custom Aerospace Drop-Pylon Renderer (Option 3: Sharp Articulated Hardware).
 * Renders the multi-stage dark-alloy containment spear, unfolding hydraulic stabilizer legs,
 * titanium emitter crown, and glowing void-cyan phase conduit.
 */
public class NullPylonRenderer extends EntityRenderer<NullPylonEntity> {
    private static final ResourceLocation TEX =
            ResourceLocation.fromNamespaceAndPath(NullApertureMod.MOD_ID, "textures/entity/null_pylon.png");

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
        pose.scale(2.25f, 2.25f, 2.25f);

        VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());
        float deploy = pylon.getDeployProgress();
        float chg = pylon.getBeamCharge();

        // Heavy lower anchor spike (dark carbon alloy)
        VoxelVfxRenderer.drawBox(pose, vc, -0.32, 0.0, -0.32, 0.32, 1.1, 0.32, 0.14f, 0.17f, 0.22f, 1.0f);
        // Main aerospace gunmetal column
        VoxelVfxRenderer.drawBox(pose, vc, -0.48, 1.1, -0.48, 0.48, 3.4, 0.48, 0.22f, 0.27f, 0.34f, 1.0f);
        // Upper machined titanium sleeve
        VoxelVfxRenderer.drawBox(pose, vc, -0.40, 3.4, -0.40, 0.40, 4.9, 0.40, 0.56f, 0.62f, 0.69f, 1.0f);

        // Top containment emitter crown ring
        VoxelVfxRenderer.drawBox(pose, vc, -0.68, 4.85, -0.68, 0.68, 5.22, 0.68, 0.42f, 0.48f, 0.56f, 1.0f);
        // Amber telemetry accent trim
        VoxelVfxRenderer.drawBox(pose, vc, -0.71, 4.96, -0.71, 0.71, 5.10, 0.71, 0.95f, 0.60f, 0.13f, 1.0f);

        // Vertical glowing void-cyan phase conduit (brightens smoothly as containment field locks!)
        float cr = 0.14f + chg * 0.70f;
        float cg = 0.56f + chg * 0.42f;
        float cb = 0.74f + chg * 0.26f;
        VoxelVfxRenderer.drawBox(pose, vc, -0.22, 1.25, -0.52, 0.22, 4.75, 0.52, cr, cg, cb, 0.95f);
        VoxelVfxRenderer.drawBox(pose, vc, -0.52, 1.25, -0.22, 0.52, 4.75, 0.22, cr, cg, cb, 0.95f);

        // 4 Articulated Hydraulic Stabilizer Legs (unfold cleanly upon ground impact!)
        float legAngle = 6.0f + deploy * 34.0f;
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(i * 90.0f));
            pose.translate(0.0, 2.1, 0.42);
            pose.mulPose(Axis.XP.rotationDegrees(legAngle));
            VoxelVfxRenderer.drawBox(pose, vc, -0.14, -2.0, -0.14, 0.14, 0.25, 0.18, 0.30f, 0.36f, 0.44f, 1.0f);
            // Hydraulic amber piston highlight
            VoxelVfxRenderer.drawBox(pose, vc, -0.08, -1.5, 0.15, 0.08, -0.2, 0.22, 0.92f, 0.58f, 0.14f, 1.0f);
            pose.popPose();
        }

        // Upper unfolded orbital emitter vanes (open wide as beam charges!)
        float vaneAngle = 5.0f + deploy * 26.0f + chg * 14.0f;
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(i * 90.0f + 45.0f));
            pose.translate(0.0, 4.75, 0.42);
            pose.mulPose(Axis.XP.rotationDegrees(-vaneAngle));
            VoxelVfxRenderer.drawBox(pose, vc, -0.12, 0.0, -0.08, 0.12, 1.35, 0.12, 0.62f, 0.68f, 0.76f, 1.0f);
            pose.popPose();
        }

        pose.popPose();
        super.render(pylon, entityYaw, partialTick, pose, buffers, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(NullPylonEntity entity) {
        return TEX;
    }
}
