package com.starkarmory.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.starkarmory.StarkArmoryMod;
import com.starkarmory.block.SuitDisplayStandBlock;
import com.starkarmory.block.SuitDisplayStandBlockEntity;
import com.starkarmory.client.model.IronManSuitModel;
import com.starkarmory.suit.SuitType;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * Renders the 3D standing Iron Man Mark 46, Mark 50, or Mark 85 suit inside the Hall of Armor Display Stand,
 * complete with emissive glowing Arc Reactor/eyes and optional translucent Stark glass display case!
 */
public class SuitDisplayStandRenderer implements BlockEntityRenderer<SuitDisplayStandBlockEntity, SuitDisplayStandRenderer.StandRenderState> {
    private static final Identifier GLASS_TEX = Identifier.fromNamespaceAndPath(
            StarkArmoryMod.MOD_ID, "textures/block/suit_display_stand_top.png");

    private final Map<SuitType, IronManSuitModel> models = new EnumMap<>(SuitType.class);

    public SuitDisplayStandRenderer(BlockEntityRendererProvider.Context ctx) {
        models.put(SuitType.MARK46, new IronManSuitModel(SuitType.MARK46, ctx.bakeLayer(IronManSuitModel.MARK46_LAYER)));
        models.put(SuitType.MARK50, new IronManSuitModel(SuitType.MARK50, ctx.bakeLayer(IronManSuitModel.MARK50_LAYER)));
        models.put(SuitType.MARK85, new IronManSuitModel(SuitType.MARK85, ctx.bakeLayer(IronManSuitModel.MARK85_LAYER)));
    }

    @Override
    public StandRenderState createRenderState() {
        return new StandRenderState();
    }

    @Override
    public void extractRenderState(
            SuitDisplayStandBlockEntity be,
            StandRenderState state,
            float partialTick,
            Vec3 cameraPos,
            @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderState.extractBase(be, state, crumblingOverlay);
        state.suit = be.getDisplayedSuit();
        state.glassCase = be.hasGlassCase();
        state.facing = be.getBlockState().getValue(SuitDisplayStandBlock.FACING);
    }

    @Override
    public void submit(StandRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.5f, 0.19f, 0.5f);
        float rotY = switch (state.facing) {
            case NORTH -> 0.0f;
            case WEST -> 90.0f;
            case SOUTH -> 180.0f;
            case EAST -> 270.0f;
            default -> 0.0f;
        };
        poseStack.rotateDegrees(Axis.YP, rotY);

        if (state.suit != SuitType.NONE) {
            IronManSuitModel model = models.get(state.suit);
            if (model != null) {
                poseStack.pushPose();
                poseStack.scale(-0.92f, -0.92f, 0.92f);
                poseStack.translate(0.0f, -1.501f, 0.0f);
                model.applyDisplayStandPose();

                collector.submitModelPart(model.root, poseStack,
                        RenderTypes.entityTranslucent(state.suit.baseTexture()),
                        state.lightCoords, OverlayTexture.NO_OVERLAY, null);
                poseStack.pushPose();
                poseStack.scale(1.005f, 1.005f, 1.005f);
                collector.submitModelPart(model.root, poseStack,
                        RenderTypes.eyes(state.suit.glowTexture()),
                        LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
                poseStack.popPose();
                poseStack.popPose();
            }
        }

        if (state.glassCase) {
            // Sleek translucent cyan-tinted Stark glass showcase box around the displayed armor!
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(GLASS_TEX), (pose, vc) -> {
                drawGlassPane(pose, vc, -0.44f, 0.0f, -0.44f, 0.44f, 1.92f, -0.44f);
                drawGlassPane(pose, vc, 0.44f, 0.0f, 0.44f, -0.44f, 1.92f, 0.44f);
                drawGlassPane(pose, vc, -0.44f, 0.0f, 0.44f, -0.44f, 1.92f, -0.44f);
                drawGlassPane(pose, vc, 0.44f, 0.0f, -0.44f, 0.44f, 1.92f, 0.44f);
            });
        }
        poseStack.popPose();
    }

    private static void drawGlassPane(PoseStack.Pose pose, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1) {
        int r = 165, g = 238, b = 255, a = 48;
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x1, y0, z1).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x0, y1, z0).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    public static class StandRenderState extends BlockEntityRenderState {
        public SuitType suit = SuitType.NONE;
        public boolean glassCase = true;
        public Direction facing = Direction.NORTH;
    }
}
