package com.airsteppers.client.render;

import com.airsteppers.client.model.AirSteppersBootsModel;
import com.airsteppers.client.model.WindMonsterModel;
import com.airsteppers.item.AirSteppersItem;
import com.airsteppers.logic.AirPlayerData;
import com.airsteppers.registry.ModAttachments;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.util.Mth;

/**
 * Third-person render layer attaching:
 * 1) Sculpted 3D winged Air Steppers boots with emissive vents & scrolling Breeze wind sheath
 * 2) Persistent live-scrolling Breeze wind gusts curling around both hands
 * 3) Towering (~4.2-block) Ethereal Phantom Wind Monster Colossus when [V] mode is active
 */
public class AirSteppersPlayerLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private final AirSteppersBootsModel bootsModel;
    private final WindMonsterModel monsterModel;

    public AirSteppersPlayerLayer(
            RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> renderer,
            EntityModelSet modelSet
    ) {
        super(renderer);
        this.bootsModel = new AirSteppersBootsModel(modelSet.bakeLayer(AirSteppersBootsModel.LAYER));
        this.monsterModel = new WindMonsterModel(modelSet.bakeLayer(WindMonsterModel.LAYER));
    }

    @Override
    public void render(
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            AbstractClientPlayer player,
            float limbSwing,
            float limbSwingAmount,
            float partialTick,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        if (player.isInvisible() || !AirSteppersItem.isWearing(player)) {
            return;
        }

        AirPlayerData data = player.getData(ModAttachments.AIR_DATA);
        float flightIntensity = data.flightState == AirPlayerData.FLIGHT_ROCKET ? 1.0F
                : (data.flightState == AirPlayerData.FLIGHT_FLOAT ? 0.55F : (player.onGround() ? 0.0F : 0.30F));
        PlayerModel<AbstractClientPlayer> parent = this.getParentModel();

        // 1. Render custom 3D Winged Air Steppers boots on both legs
        poseStack.pushPose();
        parent.leftLeg.translateAndRotate(poseStack);
        this.bootsModel.renderBoot(poseStack, buffer, packedLight, true, ageInTicks, flightIntensity);
        poseStack.popPose();

        poseStack.pushPose();
        parent.rightLeg.translateAndRotate(poseStack);
        this.bootsModel.renderBoot(poseStack, buffer, packedLight, false, ageInTicks, flightIntensity);
        poseStack.popPose();

        // 2. Always-active flowing Breeze wind gusts across both hands
        VertexConsumer fx = buffer.getBuffer(RenderType.breezeWind(
                AirEntityRenderers.WIND_FLOW_TEX,
                (ageInTicks * 0.045F) % 1.0F,
                (-ageInTicks * 0.095F) % 1.0F
        ));
        float chargeBoost = Math.min(1.0F, data.leftChargeTicks / 15.0F);
        renderHandWindGusts(poseStack, fx, parent.leftArm, ageInTicks, chargeBoost, data.monsterActive, true);
        renderHandWindGusts(poseStack, fx, parent.rightArm, ageInTicks, chargeBoost, data.monsterActive, false);

        // 3. Towering Ethereal Wind Monster Colossus suspending the player in its chest core ([V] mode)
        if (data.monsterActive) {
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.35F, 0.0F);
            poseStack.scale(1.18F, 1.18F, 1.18F);
            this.monsterModel.render(
                    poseStack,
                    buffer,
                    ageInTicks,
                    netHeadYaw,
                    headPitch,
                    data.monsterEnergy / 100.0F,
                    data.flightState == AirPlayerData.FLIGHT_ROCKET,
                    data.tendrilActive
            );
            poseStack.popPose();
        }
    }

    private void renderHandWindGusts(
            PoseStack poseStack,
            VertexConsumer vc,
            net.minecraft.client.model.geom.ModelPart arm,
            float ageInTicks,
            float chargeBoost,
            boolean amplified,
            boolean isLeft
    ) {
        poseStack.pushPose();
        arm.translateAndRotate(poseStack);
        poseStack.translate(isLeft ? 0.05F : -0.05F, 0.56F, 0.0F);

        float spin = ageInTicks * (15.0F + chargeBoost * 36.0F) * (isLeft ? 1.0F : -1.0F);
        float radius = (amplified ? 0.28F : 0.21F) + chargeBoost * 0.09F;
        int alpha = (int) Mth.clamp(135 + chargeBoost * 95 + (amplified ? 25 : 0), 95, 245);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        poseStack.mulPose(Axis.XP.rotationDegrees(24.0F));
        AirEntityRenderers.drawSpinningRing(poseStack, vc, radius, 0.085F, 12, 236, 252, 255, alpha);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.translate(0.0F, -0.08F, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(-spin * 1.35F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(-26.0F));
        AirEntityRenderers.drawSpinningRing(poseStack, vc, radius * 0.84F, 0.065F, 12, 160, 244, 255, alpha - 15);
        poseStack.popPose();

        poseStack.popPose();
    }
}
