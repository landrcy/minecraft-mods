package dev.nullaperture.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.nullaperture.entity.TerrainSlabEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

import java.util.List;

/**
 * Renders impossible off-grid tilted real Minecraft terrain slabs (grass, trees, stone, ores)
 * using vanilla BlockRenderDispatcher inside a full 3-axis rotated PoseStack.
 */
public class TerrainSlabRenderer extends EntityRenderer<TerrainSlabEntity> {
    private final BlockRenderDispatcher blockRenderer;

    public TerrainSlabRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.blockRenderer = ctx.getBlockRenderDispatcher();
    }

    @Override
    public void render(TerrainSlabEntity slab, float entityYaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight) {
        List<TerrainSlabEntity.LocalBlock> blocks = slab.getBlocks(slab.level());
        if (blocks.isEmpty()) return;

        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(slab.getRotZ()));
        pose.mulPose(Axis.YP.rotationDegrees(slab.getRotY()));
        pose.mulPose(Axis.XP.rotationDegrees(slab.getRotX()));

        for (TerrainSlabEntity.LocalBlock b : blocks) {
            pose.pushPose();
            pose.translate(b.dx() - 0.5, b.dy() - 0.5, b.dz() - 0.5);
            blockRenderer.renderSingleBlock(b.state(), pose, buffers, packedLight, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }

        pose.popPose();
        super.render(slab, entityYaw, partialTick, pose, buffers, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(TerrainSlabEntity entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
