package com.starkarmory.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.starkarmory.client.model.IronManSuitModel;
import com.starkarmory.entity.IronManSentryEntity;
import com.starkarmory.suit.SuitType;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/**
 * Renders the autonomous Mark 46 Sentry Mode entity with smooth dorsal hatch opening in Open Entry Mode
 * and fullbright glowing eyes/Arc Reactor/thrusters when Active!
 */
public class IronManSentryRenderer extends EntityRenderer<IronManSentryEntity, IronManSentryRenderer.SentryRenderState> {
    private final IronManSuitModel model;

    public IronManSentryRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.5f;
        this.model = new IronManSuitModel(SuitType.MARK46, ctx.bakeLayer(IronManSuitModel.MARK46_LAYER));
    }

    @Override
    public SentryRenderState createRenderState() {
        return new SentryRenderState();
    }

    @Override
    public void extractRenderState(IronManSentryEntity entity, SentryRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        state.headYaw = Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot) - state.bodyYaw;
        state.headPitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        state.openMode = entity.isOpenMode();
        state.aiming = entity.isAiming();
        state.hovering = entity.isHovering();
        state.hatchProgress = entity.clientHatchProgress;
    }

    @Override
    public void submit(SentryRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, poseStack, collector, camera);
        poseStack.pushPose();
        poseStack.rotateDegrees(Axis.YP, 180.0f - state.bodyYaw);
        poseStack.scale(-1.0f, -1.0f, 1.0f);
        poseStack.translate(0.0f, -1.501f, 0.0f);

        model.applySentryPose(
                state.headYaw * Mth.DEG_TO_RAD,
                state.headPitch * Mth.DEG_TO_RAD,
                state.aiming,
                state.hovering,
                state.hatchProgress,
                state.ageInTicks
        );

        collector.submitModelPart(model.root, poseStack,
                RenderTypes.entityTranslucent(SuitType.MARK46.baseTexture()),
                state.lightCoords, OverlayTexture.NO_OVERLAY, null);

        // Dim reactor & eyes when Open Entry Mode is active; fullbright cyan glow when Active Guard!
        if (!state.openMode || state.hatchProgress < 0.65f) {
            poseStack.pushPose();
            poseStack.scale(1.006f, 1.006f, 1.006f);
            collector.submitModelPart(model.root, poseStack,
                    RenderTypes.eyes(SuitType.MARK46.glowTexture()),
                    LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    public static class SentryRenderState extends EntityRenderState {
        public float bodyYaw;
        public float headYaw;
        public float headPitch;
        public boolean openMode;
        public boolean aiming;
        public boolean hovering;
        public float hatchProgress;
    }
}
