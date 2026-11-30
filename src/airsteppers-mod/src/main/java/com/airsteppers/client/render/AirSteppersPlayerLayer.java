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
 * 1) Sculpted 3D winged pure-white Air Steppers boots
 * 2) Sleek pure-white wispy wind blades hugging the player's wrists
 * 3) Towering Ghost Wind Monster with smooth emergence out of your chest ([V]) & forward lunge ([Q] Surge)!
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
                : (data.flightState == AirPlayerData.FLIGHT_HOVER ? 0.65F : (player.onGround() ? 0.0F : 0.30F));
        PlayerModel<AbstractClientPlayer> parent = this.getParentModel();

        // 1. Custom 3D Winged Air Steppers boots
        poseStack.pushPose();
        parent.leftLeg.translateAndRotate(poseStack);
        this.bootsModel.renderBoot(poseStack, buffer, packedLight, true, ageInTicks, flightIntensity);
        poseStack.popPose();

        poseStack.pushPose();
        parent.rightLeg.translateAndRotate(poseStack);
        this.bootsModel.renderBoot(poseStack, buffer, packedLight, false, ageInTicks, flightIntensity);
        poseStack.popPose();

        // 2. Sleek pure-white wispy wind arcs hugging both wrists
        VertexConsumer fx = buffer.getBuffer(RenderType.breezeWind(
                AirEntityRenderers.WIND_FLOW_TEX,
                (ageInTicks * 0.04F) % 1.0F,
                (-ageInTicks * 0.09F) % 1.0F
        ));
        float chargeBoost = Math.min(1.0F, data.leftChargeTicks / 14.0F);
        renderHandWindWisps(poseStack, fx, parent.leftArm, ageInTicks, chargeBoost, data.monsterActive, true);
        renderHandWindWisps(poseStack, fx, parent.rightArm, ageInTicks, chargeBoost, data.monsterActive, false);

        // 3. Towering Ghost Wind Monster with smooth emergence animation ([V]) OR forward lunge ([Q] Surge)!
        boolean showMonster = data.monsterActive || data.qSurgeTicks > 0;
        if (showMonster) {
            float emerge = data.monsterActive
                    ? Mth.clamp((data.ghostEmergeTicks + partialTick) / 14.0F, 0.1F, 1.0F)
                    : Mth.sin((data.qSurgeTicks / 24.0F) * Mth.PI);
            float ease = 1.0F - (1.0F - emerge) * (1.0F - emerge);
            float lungeZ = data.qSurgeTicks > 0 ? -Mth.sin((data.qSurgeTicks / 24.0F) * Mth.PI) * 1.45F : 0.0F;

            poseStack.pushPose();
            poseStack.translate(0.0F, 0.35F + (1.0F - ease) * 0.55F, lungeZ);
            float scale = 0.25F + ease * 0.96F;
            poseStack.scale(scale, scale, scale);
            this.monsterModel.render(
                    poseStack,
                    buffer,
                    ageInTicks,
                    netHeadYaw,
                    headPitch,
                    Math.max(0.45F, data.monsterEnergy / 100.0F),
                    data.flightState == AirPlayerData.FLIGHT_ROCKET,
                    data.tendrilActive || data.qSurgeTicks > 0
            );
            poseStack.popPose();
        }
    }

    private void renderHandWindWisps(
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

        float spin = ageInTicks * (15.0F + chargeBoost * 34.0F) * (isLeft ? 1.0F : -1.0F);
        float radius = (amplified ? 0.25F : 0.18F) + chargeBoost * 0.07F;
        int alpha = (int) Mth.clamp(140 + chargeBoost * 90 + (amplified ? 25 : 0), 100, 245);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        poseStack.mulPose(Axis.XP.rotationDegrees(22.0F));
        AirEntityRenderers.drawWindArcBlade(poseStack, vc, radius, 0.055F, Mth.PI * 1.35F, 8, 248, 250, 255, alpha);
        poseStack.popPose();

        poseStack.popPose();
    }
}
