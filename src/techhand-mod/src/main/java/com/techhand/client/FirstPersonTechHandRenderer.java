package com.techhand.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.techhand.TechHandMod;
import com.techhand.client.model.RoboticHandModel;
import com.techhand.item.TechHandRigItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/**
 * Renders both Minecraft-style robotic hands right in front of the player in first-person
 * whenever the Cybernetic Tech Hand Rig is equipped in the chestplate slot.
 *
 * The left hand ALWAYS displays the hollow Minecraft glass chamber with the rotating
 * radioactive core powering the entire rig, while the right hand displays the matching
 * robotic hand with its pulsing glass energy conduit.
 */
@EventBusSubscriber(modid = TechHandMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class FirstPersonTechHandRenderer {
    private static RoboticHandModel cachedModel;

    private FirstPersonTechHandRenderer() {
    }

    public static void clearCache() {
        cachedModel = null;
    }

    private static RoboticHandModel getOrCreateModel() {
        if (cachedModel == null) {
            var entityModels = Minecraft.getInstance().getEntityModels();
            cachedModel = new RoboticHandModel(
                    entityModels.bakeLayer(RoboticHandModel.METAL_LAYER),
                    entityModels.bakeLayer(RoboticHandModel.GLASS_LAYER)
            );
        }
        return cachedModel;
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator() || player.isInvisible()) {
            return;
        }
        if (!TechHandRigItem.isWearingRig(player)) {
            return;
        }

        TechHandClientState.DisplayMode mode = TechHandClientState.getDisplayMode();
        if (mode == TechHandClientState.DisplayMode.HIDDEN) {
            return;
        }

        RoboticHandModel model = getOrCreateModel();
        float partialTick = event.getPartialTick();
        float coreAngle = TechHandClientState.getInterpolatedCoreAngle(partialTick);
        float pulseTime = TechHandClientState.getInterpolatedPulseTime(partialTick);
        float powerSurge = TechHandClientState.getPowerSurge();

        boolean mainIsRight = player.getMainArm() == HumanoidArm.RIGHT;
        boolean forceBoth = (mode == TechHandClientState.DisplayMode.ALWAYS);

        if (event.getHand() == InteractionHand.MAIN_HAND) {
            boolean mainEmpty = event.getItemStack().isEmpty();
            boolean offEmpty = player.getOffhandItem().isEmpty();
            boolean holdingTwoHandedMap = event.getItemStack().is(Items.FILLED_MAP) && offEmpty;

            if (forceBoth || mainEmpty) {
                event.setCanceled(true);
                renderRoboticFirstPersonArm(
                        model,
                        event.getPoseStack(),
                        event.getMultiBufferSource(),
                        event.getPackedLight(),
                        mainIsRight,
                        event.getSwingProgress(),
                        event.getEquipProgress(),
                        coreAngle,
                        pulseTime,
                        powerSurge
                );
            }

            if (offEmpty && (forceBoth || !holdingTwoHandedMap)) {
                float offSwing = player.getAttackAnim(partialTick);
                float effectiveOffSwing = player.swingingArm == InteractionHand.OFF_HAND ? offSwing : 0.0F;
                renderRoboticFirstPersonArm(
                        model,
                        event.getPoseStack(),
                        event.getMultiBufferSource(),
                        event.getPackedLight(),
                        !mainIsRight,
                        effectiveOffSwing,
                        0.0F,
                        coreAngle,
                        pulseTime,
                        powerSurge
                );
            }
        } else if (event.getHand() == InteractionHand.OFF_HAND) {
            if (forceBoth) {
                event.setCanceled(true);
                renderRoboticFirstPersonArm(
                        model,
                        event.getPoseStack(),
                        event.getMultiBufferSource(),
                        event.getPackedLight(),
                        !mainIsRight,
                        event.getSwingProgress(),
                        event.getEquipProgress(),
                        coreAngle,
                        pulseTime,
                        powerSurge
                );
            }
        }
    }

    /**
     * Positions and renders either the Right (isRightSide=true) or Left (isRightSide=false)
     * articulated 5-finger robotic hand naturally in front of the first-person camera.
     */
    private static void renderRoboticFirstPersonArm(
            RoboticHandModel model,
            PoseStack poseStack,
            net.minecraft.client.renderer.MultiBufferSource buffer,
            int packedLight,
            boolean isRightSide,
            float swingProgress,
            float equipProgress,
            float coreAngle,
            float pulseTime,
            float powerSurge
    ) {
        poseStack.pushPose();

        float side = isRightSide ? 1.0F : -1.0F;

        // Subtle mechanical idle breathing offset
        float idleBob = Mth.sin(pulseTime * 0.45F + (isRightSide ? 0.6F : 0.0F)) * 0.010F;
        float idleSway = Mth.cos(pulseTime * 0.35F + (isRightSide ? 0.0F : 1.0F)) * 0.006F;

        // Smooth punch / swing arc + fist clench
        float swingSqrt = Mth.sqrt(swingProgress);
        float swingSin = Mth.sin(swingSqrt * Mth.PI);
        float swingSinSq = Mth.sin(swingProgress * swingProgress * Mth.PI);
        float clench = swingSin;

        // Natural first-person framing: hands held comfortably out in front showing fingers, glass, and spinning core
        float x = side * 0.43F + idleSway - side * swingSin * 0.16F;
        float y = -0.44F + idleBob - equipProgress * 0.35F + swingSin * 0.10F;
        float z = -0.78F - swingSin * 0.14F;
        poseStack.translate(x, y, z);

        // Angle inward & gently tilted so both the articulated fingers and the glass core window read clearly
        poseStack.mulPose(Axis.YP.rotationDegrees(side * 22.0F - side * swingSin * 26.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(side * 16.0F + side * swingSinSq * 10.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(-62.0F - swingSin * 30.0F));

        // Subtle reactor hum on left arm during power surges
        if (!isRightSide && powerSurge > 0.05F) {
            float hum = Mth.sin(pulseTime * 8.0F) * 0.0028F * powerSurge;
            poseStack.translate(hum, 0.0F, 0.0F);
        }

        poseStack.translate(0.0F, -0.34F, 0.0F);
        poseStack.scale(0.92F, 0.92F, 0.92F);

        if (isRightSide) {
            model.renderRightArm(poseStack, buffer, packedLight, pulseTime, powerSurge, clench);
        } else {
            model.renderLeftArm(poseStack, buffer, packedLight, coreAngle, pulseTime, powerSurge, clench);
        }

        poseStack.popPose();
    }
}
