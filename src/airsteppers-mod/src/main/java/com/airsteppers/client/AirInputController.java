package com.airsteppers.client;

import com.airsteppers.AirSteppersMod;
import com.airsteppers.client.render.AirEntityRenderers;
import com.airsteppers.item.AirSteppersItem;
import com.airsteppers.logic.AirPlayerData;
import com.airsteppers.network.ModNetworking;
import com.airsteppers.registry.ModAttachments;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Client-side input controller and visual pose/first-person effect handler.
 * Minimalist design: ZERO HUD charge bars — all states are communicated
 * diegetically via hand wind swirls, F5 foot bounce, Superman banking tilt, and audio.
 */
@EventBusSubscriber(modid = AirSteppersMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class AirInputController {
    private static boolean prevJumpDown = false;
    private static int jumpHoldAirTicks = 0;
    private static boolean leftHolding = false;
    private static int leftHoldTicks = 0;
    private static boolean rightHolding = false;
    private static float localTendrilLength = 8.0F;
    private static float prevYaw = 0.0F;
    private static float smoothedBank = 0.0F;

    private AirInputController() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.isPaused()) {
            return;
        }

        // Toggle [V] Wind Monster Aura
        while (AirSteppersClientEvents.WIND_MONSTER_KEY.consumeClick()) {
            if (AirSteppersItem.isWearing(player)) {
                ModNetworking.sendToServer(ModNetworking.ACTION_TOGGLE_MONSTER, 0.0F);
            }
        }

        if (!AirSteppersItem.isWearing(player)) {
            resetLocalInputs();
            return;
        }

        AirPlayerData data = player.getData(ModAttachments.AIR_DATA);

        // --- 1. AIR DOUBLE-JUMP -> BRIEF FLOAT -> SUDDEN SUPERMAN ROCKET FLIGHT ---
        boolean jumpDown = mc.options.keyJump.isDown() && mc.screen == null;
        if (player.onGround()) {
            jumpHoldAirTicks = 0;
            smoothedBank = Mth.lerp(0.25F, smoothedBank, 0.0F);
            if (data.flightState != AirPlayerData.FLIGHT_IDLE) {
                ModNetworking.sendToServer(ModNetworking.ACTION_STOP_FLIGHT, 0.0F);
            }
            // Subtle F5 foot-bounce air puffs on ground idle
            if (mc.level != null && !mc.options.getCameraType().isFirstPerson() && player.getDeltaMovement().horizontalDistanceSqr() < 0.002 && player.tickCount % 9 == 0) {
                mc.level.addParticle(ParticleTypes.CLOUD,
                        player.getX() + (player.getRandom().nextDouble() - 0.5) * 0.35,
                        player.getY() + 0.06,
                        player.getZ() + (player.getRandom().nextDouble() - 0.5) * 0.35,
                        0.0, 0.02, 0.0);
            }
        } else {
            // Fresh jump tap in mid-air -> crisp Wind Charge Double Jump bounce!
            if (jumpDown && !prevJumpDown && data.flightState == AirPlayerData.FLIGHT_IDLE) {
                int maxAirJumps = data.monsterActive ? 3 : 2;
                if (data.airJumpsUsed < maxAirJumps) {
                    ModNetworking.sendToServer(ModNetworking.ACTION_DOUBLE_JUMP, 0.0F);
                    // Immediate responsive client velocity prediction
                    Vec3 cur = player.getDeltaMovement();
                    player.setDeltaMovement(cur.x, data.monsterActive ? 1.12 : 0.88, cur.z);
                    jumpHoldAirTicks = 1;
                }
            } else if (jumpDown) {
                jumpHoldAirTicks++;
                // Continue holding Jump -> slow float for ~11 ticks (0.55s) -> SUDDEN Superman Rocket Flight!
                if (jumpHoldAirTicks == 5 && data.flightState == AirPlayerData.FLIGHT_IDLE) {
                    ModNetworking.sendToServer(ModNetworking.ACTION_START_FLOAT, 0.0F);
                } else if (jumpHoldAirTicks == 16 && data.flightState != AirPlayerData.FLIGHT_ROCKET) {
                    ModNetworking.sendToServer(ModNetworking.ACTION_START_ROCKET, 0.0F);
                }
            } else {
                // Release Jump -> clean stop!
                if (data.flightState == AirPlayerData.FLIGHT_ROCKET || data.flightState == AirPlayerData.FLIGHT_FLOAT) {
                    ModNetworking.sendToServer(ModNetworking.ACTION_STOP_FLIGHT, 0.0F);
                    if (data.flightState == AirPlayerData.FLIGHT_ROCKET) {
                        Vec3 cur = player.getDeltaMovement();
                        player.setDeltaMovement(cur.x * 0.18, Math.max(-0.08, cur.y * 0.15), cur.z * 0.18);
                    }
                }
                jumpHoldAirTicks = 0;
            }
        }
        prevJumpDown = jumpDown;

        // Smooth Superman rocket banking tilt synced while turning
        float yawDelta = Mth.wrapDegrees(player.getYRot() - prevYaw);
        prevYaw = player.getYRot();
        if (data.flightState == AirPlayerData.FLIGHT_ROCKET) {
            float targetBank = Mth.clamp(-yawDelta * 3.2F, -34.0F, 34.0F);
            smoothedBank = Mth.lerp(0.22F, smoothedBank, targetBank);
            data.bankingRoll = smoothedBank;
            if (player.tickCount % 2 == 0) {
                ModNetworking.sendToServer(ModNetworking.ACTION_UPDATE_BANKING, smoothedBank);
            }
            // Client-side smooth prediction during rocket flight
            Vec3 look = player.getLookAngle().normalize();
            double speed = data.monsterActive ? 2.05 : 1.50;
            player.setDeltaMovement(player.getDeltaMovement().lerp(look.scale(speed), 0.35));
        } else {
            smoothedBank = Mth.lerp(0.25F, smoothedBank, 0.0F);
        }

        // --- 2. EMPTY-HAND LEFT CLICK: QUICK AIR BLAST vs HOLD CHARGED CRESCENT SLICE ---
        boolean emptyMain = player.getMainHandItem().isEmpty();
        boolean leftDown = mc.screen == null && emptyMain
                && GLFW.glfwGetMouseButton(mc.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;

        if (leftDown) {
            if (!leftHolding) {
                leftHolding = true;
                leftHoldTicks = 0;
                // If carrying a grabbed block or mob with the tendril, left-click launches it!
                if (data.tendrilActive && (data.hasGrabbedBlock() || data.grabbedEntityId != -1)) {
                    ModNetworking.sendToServer(ModNetworking.ACTION_THROW_GRABBED, 0.0F);
                    rightHolding = false;
                    leftHolding = false;
                    return;
                }
            } else {
                leftHoldTicks++;
                data.leftChargeTicks = Math.min(30, leftHoldTicks);
                if (leftHoldTicks % 3 == 0) {
                    ModNetworking.sendToServer(ModNetworking.ACTION_SET_CHARGE, data.leftChargeTicks);
                }
                // Subtle diegetic chime right when Crescent Wind Slice reaches full charge (zero HUD bar!)
                if (leftHoldTicks == 14) {
                    player.playSound(SoundEvents.BREEZE_IDLE_AIR, 0.75F, 1.65F);
                }
            }
        } else if (leftHolding) {
            if (leftHoldTicks >= 12) {
                ModNetworking.sendToServer(ModNetworking.ACTION_FIRE_SLICE, 0.0F);
            } else {
                ModNetworking.sendToServer(ModNetworking.ACTION_FIRE_BLAST, 0.0F);
            }
            leftHolding = false;
            leftHoldTicks = 0;
            data.leftChargeTicks = 0;
        }

        // --- 3. EMPTY-HAND RIGHT CLICK: 20-BLOCK SNAKING WIND TENDRIL (SCROLL TO ADJUST LENGTH) ---
        boolean rightDown = mc.screen == null && emptyMain
                && GLFW.glfwGetMouseButton(mc.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;

        if (rightDown) {
            if (!rightHolding) {
                rightHolding = true;
                localTendrilLength = Mth.clamp(localTendrilLength, 4.0F, data.getMaxTendrilLength());
                ModNetworking.sendToServer(ModNetworking.ACTION_START_TENDRIL, localTendrilLength);
            }
        } else if (rightHolding) {
            rightHolding = false;
            ModNetworking.sendToServer(ModNetworking.ACTION_RELEASE_TENDRIL, 0.0F);
        }
    }

    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.screen != null || !AirSteppersItem.isWearing(player)) {
            return;
        }
        AirPlayerData data = player.getData(ModAttachments.AIR_DATA);
        if (rightHolding || data.tendrilActive) {
            // Scroll wheel extends/retracts the 20-block wind tendril instead of swapping hotbar slot
            float delta = (float) event.getScrollDeltaY() * 1.6F;
            localTendrilLength = Mth.clamp(localTendrilLength + delta, 3.0F, data.getMaxTendrilLength());
            data.tendrilLength = localTendrilLength;
            ModNetworking.sendToServer(ModNetworking.ACTION_UPDATE_TENDRIL_LENGTH, localTendrilLength);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player) || !AirSteppersItem.isWearing(player)) {
            return;
        }
        AirPlayerData data = player.getData(ModAttachments.AIR_DATA);
        PoseStack pose = event.getPoseStack();
        float t = player.tickCount + event.getPartialTick();

        // 1. F5 Rhythmic Idle Foot Bounce when standing on ground wearing Air Steppers!
        if (player.onGround() && data.flightState == AirPlayerData.FLIGHT_IDLE && !player.isCrouching()) {
            float speedSq = (float) player.getDeltaMovement().horizontalDistanceSqr();
            float idleFactor = Mth.clamp(1.0F - speedSq * 24.0F, 0.15F, 1.0F);
            float bounce = Math.abs(Mth.sin(t * 0.24F)) * 0.14F * idleFactor;
            pose.translate(0.0, bounce, 0.0);
        }

        // 2. V Wind Monster mode: gently levitate player inside the towering Wind Monster core
        if (data.monsterActive && data.flightState != AirPlayerData.FLIGHT_ROCKET) {
            float hover = 0.28F + Mth.sin(t * 0.14F) * 0.10F;
            pose.translate(0.0, hover, 0.0);
        }

        // 3. Full 3D Superman Rocket Flight Pose with smooth look pitch + banking roll!
        if (data.flightState == AirPlayerData.FLIGHT_ROCKET) {
            float pitch = player.getViewXRot(event.getPartialTick());
            float bodyYaw = Mth.rotLerp(event.getPartialTick(), player.yBodyRotO, player.yBodyRot);
            pose.translate(0.0, 0.9, 0.0);
            pose.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
            pose.mulPose(Axis.XP.rotationDegrees(90.0F + pitch));
            pose.mulPose(Axis.ZP.rotationDegrees(data.bankingRoll));
            pose.mulPose(Axis.YP.rotationDegrees(bodyYaw));
            pose.translate(0.0, -0.9, 0.0);
        }
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator() || !AirSteppersItem.isWearing(player)) {
            return;
        }
        if (!event.getItemStack().isEmpty()) {
            return;
        }

        AirPlayerData data = player.getData(ModAttachments.AIR_DATA);
        float t = player.tickCount + event.getPartialTick();
        boolean isRight = (event.getHand() == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.RIGHT);
        float side = isRight ? 1.0F : -1.0F;
        float chargeFrac = Mth.clamp(data.leftChargeTicks / 14.0F, 0.0F, 1.0F);

        // Minimalist diegetic first-person scrolling Breeze wind gusts curling across open hands (zero HUD bars!)
        PoseStack pose = event.getPoseStack();
        VertexConsumer windVc = event.getMultiBufferSource().getBuffer(RenderType.breezeWind(
                AirEntityRenderers.WIND_FLOW_TEX,
                (t * (0.04F + chargeFrac * 0.08F)) % 1.0F,
                (-t * (0.09F + chargeFrac * 0.16F)) % 1.0F
        ));

        pose.pushPose();
        pose.translate(side * 0.48F, -0.44F + Mth.sin(t * 0.16F) * 0.015F, -0.78F);

        float spin = t * (16.0F + chargeFrac * 44.0F) * side;
        float outerR = (data.monsterActive ? 0.20F : 0.145F) + chargeFrac * 0.075F;
        int alpha = (int) Mth.clamp(120 + chargeFrac * 120 + (data.monsterActive ? 35 : 0), 95, 245);

        // Primary flowing Breeze wind ribbon ring around hand
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(spin));
        pose.mulPose(Axis.XP.rotationDegrees(58.0F));
        AirEntityRenderers.drawSpinningRing(pose, windVc, outerR, 0.052F + chargeFrac * 0.022F, 14, 240, 253, 255, alpha);
        pose.popPose();

        // Secondary pale-cyan counter-spinning ethereal gust
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-spin * 1.28F));
        pose.mulPose(Axis.ZP.rotationDegrees(42.0F * side));
        AirEntityRenderers.drawSpinningRing(pose, windVc, outerR * 0.80F, 0.042F, 12, 152, 244, 255, alpha - 15);
        pose.popPose();

        // Diegetic full-charge bright emissive crescent pulse on main hand (signals Crescent Slice ready!)
        if (chargeFrac > 0.15F && event.getHand() == InteractionHand.MAIN_HAND) {
            VertexConsumer coreVc = event.getMultiBufferSource().getBuffer(
                    RenderType.entityTranslucentEmissive(AirEntityRenderers.WIND_FX_TEX));
            float coreSize = 0.032F + chargeFrac * 0.048F;
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(t * 38.0F));
            pose.mulPose(Axis.XP.rotationDegrees(t * 26.0F));
            AirEntityRenderers.drawGlowingBox(pose, coreVc, coreSize, coreSize, coreSize,
                    chargeFrac >= 0.95F ? 255 : 210, 253, 255, (int) (chargeFrac * 240));
            pose.popPose();
        }

        pose.popPose();
    }

    private static void resetLocalInputs() {
        prevJumpDown = false;
        jumpHoldAirTicks = 0;
        leftHolding = false;
        leftHoldTicks = 0;
        rightHolding = false;
        smoothedBank = 0.0F;
    }
}
