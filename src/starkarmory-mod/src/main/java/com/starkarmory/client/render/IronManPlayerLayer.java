package com.starkarmory.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.starkarmory.StarkArmoryMod;
import com.starkarmory.client.model.IronManSuitModel;
import com.starkarmory.registry.ModItems;
import com.starkarmory.suit.SuitState;
import com.starkarmory.suit.SuitStateManager;
import com.starkarmory.suit.SuitType;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

import java.util.EnumMap;
import java.util.Map;

/**
 * Renders the 1:1 Blockbench articulated 3D Iron Man Mark 46, Mark 50, and Mark 85 armor,
 * emissive glow pass (Arc Reactor, eyes, palm repulsors, Nano Blade, Holographic Shield, thrusters),
 * and live Mark 85 continuous Unibeam/Repulsor laser beams on players!
 */
public class IronManPlayerLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier BEAM_WHITE = Identifier.fromNamespaceAndPath(
            StarkArmoryMod.MOD_ID, "textures/entity/iron_man_mark85_glow.png");

    private final Map<SuitType, IronManSuitModel> models = new EnumMap<>(SuitType.class);

    public IronManPlayerLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityModelSet modelSet) {
        super(parent);
        models.put(SuitType.MARK46, new IronManSuitModel(SuitType.MARK46, modelSet.bakeLayer(IronManSuitModel.MARK46_LAYER)));
        models.put(SuitType.MARK50, new IronManSuitModel(SuitType.MARK50, modelSet.bakeLayer(IronManSuitModel.MARK50_LAYER)));
        models.put(SuitType.MARK85, new IronManSuitModel(SuitType.MARK85, modelSet.bakeLayer(IronManSuitModel.MARK85_LAYER)));
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int packedLight, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible) return;

        // Detect worn Stark suit directly from AvatarRenderState equipment stacks (handles partial Mark 46 too!)
        boolean hasM46Head = state.headEquipment.is(ModItems.MARK46_HELMET.get());
        boolean hasM46Chest = state.chestEquipment.is(ModItems.MARK46_CHESTPLATE.get());
        boolean hasM46Legs = state.legsEquipment.is(ModItems.MARK46_LEGGINGS.get());
        boolean hasM46Boots = state.feetEquipment.is(ModItems.MARK46_BOOTS.get());
        boolean hasM50 = state.chestEquipment.is(ModItems.MARK50_ARC_HOUSING.get());
        boolean hasM85 = state.chestEquipment.is(ModItems.MARK85_ARC_HOUSING.get());

        SuitType suit;
        boolean showHead, showBody, showLegs, showBoots;
        if (hasM85) {
            suit = SuitType.MARK85;
            showHead = showBody = showLegs = showBoots = true;
        } else if (hasM50) {
            suit = SuitType.MARK50;
            showHead = showBody = showLegs = showBoots = true;
        } else if (hasM46Head || hasM46Chest || hasM46Legs || hasM46Boots) {
            suit = SuitType.MARK46;
            showHead = hasM46Head;
            showBody = hasM46Chest;
            showLegs = hasM46Legs;
            showBoots = hasM46Boots;
        } else {
            return;
        }

        IronManSuitModel suitModel = models.get(suit);
        if (suitModel == null) return;

        SuitState synced = SuitStateManager.getClient(state.id);
        SuitState effective = synced != null ? synced : new SuitState();
        if (synced == null) {
            effective.suit = suit;
            effective.transformed = !suit.nanotech;
            effective.transformProgress = effective.transformed ? 1.0f : 0.0f;
        }

        suitModel.copyFromHumanoid(this.getParentModel());
        suitModel.applyPlayerSuitState(effective, state.ageInTicks, showHead, showBody, showLegs, showBoots);

        // Pass 1: Shaded 1:1 pixel-art armor plating
        RenderType baseType = RenderTypes.entityTranslucent(suit.baseTexture());
        collector.submitModelPart(suitModel.root, poseStack, baseType, packedLight, OverlayTexture.NO_OVERLAY, null);

        // Pass 2: Fullbright Emissive Glow Mask (Arc Reactor, Eyes, Palm Repulsors, Thrusters, Nano Blade, Holo Shield!)
        RenderType glowType = RenderTypes.eyes(suit.glowTexture());
        poseStack.pushPose();
        poseStack.scale(1.005f, 1.005f, 1.005f);
        collector.submitModelPart(suitModel.root, poseStack, glowType, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
        poseStack.popPose();

        // Pass 3: Live 3D Mark 85 Continuous Repulsor / Unibeam Energy Beam!
        if (suit == SuitType.MARK85 && effective.beamFireTicks > 0) {
            submitUnibeamGeometry(poseStack, collector, state, effective.beamFireTicks);
        }
    }

    private void submitUnibeamGeometry(PoseStack poseStack, SubmitNodeCollector collector, AvatarRenderState state, int fireTicks) {
        poseStack.pushPose();
        // Anchor at chest Arc Reactor in humanoid model space (Y=0.22 down from neck, Z=-0.22 forward)
        poseStack.translate(0.0f, 0.24f, -0.22f);
        poseStack.rotateDegrees(Axis.YP, state.yRot);
        poseStack.rotateDegrees(Axis.XP, state.xRot);

        float pulse = 0.14f + 0.04f * Mth.sin(state.ageInTicks * 1.9f);
        float beamLen = 28.0f;
        RenderType rt = RenderTypes.entityTranslucentEmissive(BEAM_WHITE);

        collector.submitCustomGeometry(poseStack, rt, (pose, vc) -> {
            // Outer cyan plasma sheath
            drawBeamPrism(pose, vc, pulse * 1.55f, beamLen, 64, 232, 255, 165);
            // Hot white core laser
            drawBeamPrism(pose, vc, pulse * 0.72f, beamLen, 240, 255, 255, 245);
        });
        poseStack.popPose();
    }

    public static void drawBeamPrism(PoseStack.Pose pose, VertexConsumer vc, float r, float len, int cr, int cg, int cb, int ca) {
        // 4 longitudinal quads forming a glowing volumetric laser beam along -Z
        float[][] corners = {
                {-r, -r}, {r, -r}, {r, r}, {-r, r}
        };
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            float x0 = corners[i][0], y0 = corners[i][1];
            float x1 = corners[j][0], y1 = corners[j][1];
            vc.addVertex(pose, x0, y0, 0.0f).setColor(cr, cg, cb, ca).setUv(0.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, x1, y1, 0.0f).setColor(cr, cg, cb, ca).setUv(1.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, x1, y1, -len).setColor(cr, cg, cb, ca).setUv(1.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, x0, y0, -len).setColor(cr, cg, cb, ca).setUv(0.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        }
    }
}
