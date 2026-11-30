package com.techhand.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.techhand.client.model.RoboticHandModel;
import com.techhand.item.TechHandRigItem;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/**
 * Third-person render layer that attaches the blocky Minecraft-style robotic arms,
 * translucent glass chambers, and rotating left-arm radioactive core onto any player
 * wearing the Cybernetic Tech Hand Rig.
 */
public class TechHandArmorLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private final RoboticHandModel roboticHandModel;

    public TechHandArmorLayer(
            RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> renderer,
            EntityModelSet modelSet
    ) {
        super(renderer);
        this.roboticHandModel = new RoboticHandModel(
                modelSet.bakeLayer(RoboticHandModel.METAL_LAYER),
                modelSet.bakeLayer(RoboticHandModel.GLASS_LAYER)
        );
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
        if (player.isInvisible() || !TechHandRigItem.isWearingRig(player)) {
            return;
        }

        float coreAngle = ageInTicks * 0.12F;
        float pulseTime = ageInTicks * 0.15F;
        float surge = player.isSprinting() ? 0.45F : (player.swinging ? 0.9F : 0.0F);
        float clench = player.swinging ? 0.7F : 0.0F;

        PlayerModel<AbstractClientPlayer> parentModel = this.getParentModel();

        // Render Left Robotic Arm with Glass Chamber + Rotating Radioactive Core
        poseStack.pushPose();
        parentModel.leftArm.translateAndRotate(poseStack);
        poseStack.translate(1.0F / 16.0F, -2.0F / 16.0F, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.scale(0.92F, 0.88F, 0.92F);
        this.roboticHandModel.renderLeftArm(poseStack, buffer, packedLight, coreAngle, pulseTime, surge, clench);
        poseStack.popPose();

        // Render Right Robotic Arm with Glass Energy Conduit
        poseStack.pushPose();
        parentModel.rightArm.translateAndRotate(poseStack);
        poseStack.translate(-1.0F / 16.0F, -2.0F / 16.0F, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.scale(0.92F, 0.88F, 0.92F);
        this.roboticHandModel.renderRightArm(poseStack, buffer, packedLight, pulseTime, surge, clench);
        poseStack.popPose();
    }
}
