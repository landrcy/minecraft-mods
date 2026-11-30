package com.airsteppers.client;

import com.airsteppers.AirSteppersMod;
import com.airsteppers.client.render.AirEntityRenderers;
import com.airsteppers.item.AirSteppersItem;
import com.airsteppers.logic.AirPlayerData;
import com.airsteppers.network.ModNetworking;
import com.airsteppers.registry.ModAttachments;
import com.airsteppers.registry.ModParticles;
import com.airsteppers.registry.ModSounds;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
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
 * Air Steppers v2.2 Client Input & First-Person Handler:
 * - Infinite mid-air jumps
 * - Hold Jump mid-air -> Hover -> Release Jump -> Rocket Flight (Spacebar OFF) -> Press Jump again -> Stop!
 * - Double-tap W or S -> Directional Air Dash!
 * - Flying First-Person Pose: BOTH hands sticking out ahead & actively moving/banking in the rushing wind!
 * - Empty-hand [Q] Wind Monster Surge + [Z] Gale Blink + [X] Cyclone Pull + [C] Tempest Barrage
 */
@EventBusSubscriber(modid = AirSteppersMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class AirInputController {
    private static boolean prevJumpDown = false;
    private static int jumpHoldAirTicks = 0;
    private static boolean hoveringNow = false;
    private static boolean leftHolding = false;
    private static int leftHoldTicks = 0;
    private static boolean rightHolding = false;
    private static float localTendrilLength = 6.5F;
    private static float prevYaw = 0.0F;
    private static float smoothedBank = 0.0F;
    private static long lastWPressMs = 0L;
    private static long lastSPressMs = 0L;

    private AirInputController() {
    }

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.screen != null || event.getAction() != GLFW.GLFW_PRESS) {
            return;
        }
        if (!AirSteppersItem.isWearing(player)) {
            return;
        }

        // [Q] triggers Wind Monster Surge ONLY when wearing Air Steppers with an EMPTY main hand!
        if (event.getKey() == GLFW.GLFW_KEY_Q && player.getMainHandItem().isEmpty()) {
            ModNetworking.sendToServer(ModNetworking.ACTION_Q_MONSTER_SURGE, 0.0F);
            return;
        }

        // Double-tap W (forward) or S (backward) -> Directional Air Dash!
        long now = System.currentTimeMillis();
        int key = event.getKey();
        if (key == GLFW.GLFW_KEY_W) {
            if (now - lastWPressMs <= 280L) {
                lastWPressMs = 0L;
                triggerClientAirDash(player, 1.0F);
            } else {
                lastWPressMs = now;
            }
        } else if (key == GLFW.GLFW_KEY_S) {
            if (now - lastSPressMs <= 280L) {
                lastSPressMs = 0L;
                triggerClientAirDash(player, -1.0F);
            } else {
                lastSPressMs = now;
            }
        }
    }

    private static void triggerClientAirDash(LocalPlayer player, float dirSign) {
        AirPlayerData data = player.getData(ModAttachments.AIR_DATA);
        ModNetworking.sendToServer(ModNetworking.ACTION_AIR_DASH, dirSign);
        Vec3 look = player.getLookAngle();
        Vec3 horiz = new Vec3(look.x, 0.0, look.z);
        if (horiz.lengthSqr() > 1e-4) {
            horiz = horiz.normalize();
            double speed = data.monsterActive ? 2.35 : 1.68;
            double up = player.onGround() ? 0.34 : (dirSign > 0 ? Math.max(0.14, look.y * 0.65) : 0.22);
            player.setDeltaMovement(horiz.x * dirSign * speed, up, horiz.z * dirSign * speed);
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.isPaused()) {
            return;
        }

        // Toggle [V] Ghost Wind Monster + [Z] Blink + [X] Cyclone + [C] Tempest Barrage
        while (AirSteppersClientEvents.WIND_MONSTER_KEY.consumeClick()) {
            if (AirSteppersItem.isWearing(player)) {
                ModNetworking.sendToServer(ModNetworking.ACTION_TOGGLE_MONSTER, 0.0F);
            }
        }
        while (AirSteppersClientEvents.GALE_BLINK_KEY.consumeClick()) {
            if (AirSteppersItem.isWearing(player)) {
                ModNetworking.sendToServer(ModNetworking.ACTION_Z_GALE_BLINK, 0.0F);
            }
        }
        while (AirSteppersClientEvents.CYCLONE_PULL_KEY.consumeClick()) {
            if (AirSteppersItem.isWearing(player)) {
                ModNetworking.sendToServer(ModNetworking.ACTION_X_CYCLONE_PULL, 0.0F);
            }
        }
        while (AirSteppersClientEvents.TEMPEST_BARRAGE_KEY.consumeClick()) {
            if (AirSteppersItem.isWearing(player)) {
                ModNetworking.sendToServer(ModNetworking.ACTION_C_TEMPEST_BARRAGE, 0.0F);
            }
        }

        if (!AirSteppersItem.isWearing(player)) {
            resetLocalInputs();
            return;
        }

        AirPlayerData data = player.getData(ModAttachments.AIR_DATA);

        // --- 1. INFINITE AIR JUMP + HOLD TO HOVER -> RELEASE TO FLY -> PRESS JUMP TO STOP ---
        boolean jumpDown = mc.options.keyJump.isDown() && mc.screen == null;
        if (player.onGround()) {
            jumpHoldAirTicks = 0;
            hoveringNow = false;
            smoothedBank = Mth.lerp(0.25F, smoothedBank, 0.0F);
            if (data.flightState != AirPlayerData.FLIGHT_IDLE) {
                ModNetworking.sendToServer(ModNetworking.ACTION_STOP_FLIGHT, 0.0F);
            }
            if (mc.level != null && !mc.options.getCameraType().isFirstPerson()
                    && player.getDeltaMovement().horizontalDistanceSqr() < 0.002 && player.tickCount % 9 == 0) {
                mc.level.addParticle(ModParticles.WIND_WISP.get(),
                        player.getX() + (player.getRandom().nextDouble() - 0.5) * 0.35,
                        player.getY() + 0.08,
                        player.getZ() + (player.getRandom().nextDouble() - 0.5) * 0.35,
                        0.0, 0.02, 0.0);
            }
        } else {
            // Case A: Currently Rocket Flying (Spacebar is OFF) -> pressing Spacebar stops flight cleanly!
            if (data.flightState == AirPlayerData.FLIGHT_ROCKET) {
                if (jumpDown && !prevJumpDown) {
                    ModNetworking.sendToServer(ModNetworking.ACTION_STOP_FLIGHT, 0.0F);
                    Vec3 cur = player.getDeltaMovement();
                    player.setDeltaMovement(cur.x * 0.12, Math.max(-0.04, cur.y * 0.12), cur.z * 0.12);
                    jumpHoldAirTicks = 0;
                    hoveringNow = false;
                }
            } else {
                // Case B: Mid-air Idle or Hovering
                if (jumpDown && !prevJumpDown) {
                    // Fresh tap in mid-air -> INFINITE Air Jump!
                    ModNetworking.sendToServer(ModNetworking.ACTION_AIR_JUMP, 0.0F);
                    Vec3 cur = player.getDeltaMovement();
                    player.setDeltaMovement(cur.x, data.monsterActive ? 1.18 : 0.86, cur.z);
                    jumpHoldAirTicks = 1;
                    hoveringNow = false;
                } else if (jumpDown) {
                    jumpHoldAirTicks++;
                    // Continue holding Space in air -> Hover smoothly in place!
                    if (jumpHoldAirTicks == 6) {
                        hoveringNow = true;
                        ModNetworking.sendToServer(ModNetworking.ACTION_START_HOVER, 0.0F);
                    }
                    if (hoveringNow) {
                        Vec3 v = player.getDeltaMovement();
                        player.setDeltaMovement(v.x * 0.78, Math.max(-0.015, v.y * 0.45), v.z * 0.78);
                    }
                } else {
                    // Released Spacebar! If we were hovering -> LAUNCH INTO ROCKET FLIGHT!
                    if (hoveringNow || data.flightState == AirPlayerData.FLIGHT_HOVER) {
                        hoveringNow = false;
                        ModNetworking.sendToServer(ModNetworking.ACTION_LAUNCH_ROCKET, 0.0F);
                        Vec3 look = player.getLookAngle().normalize();
                        player.setDeltaMovement(look.scale(data.monsterActive ? 2.45 : 1.65));
                    }
                    jumpHoldAirTicks = 0;
                }
            }
        }
        prevJumpDown = jumpDown;

        // Smooth Superman rocket banking tilt & responsive client prediction while flying
        float yawDelta = Mth.wrapDegrees(player.getYRot() - prevYaw);
        prevYaw = player.getYRot();
        if (data.flightState == AirPlayerData.FLIGHT_ROCKET) {
            float targetBank = Mth.clamp(-yawDelta * 3.2F, -34.0F, 34.0F);
            smoothedBank = Mth.lerp(0.22F, smoothedBank, targetBank);
            data.bankingRoll = smoothedBank;
            if (player.tickCount % 2 == 0) {
                ModNetworking.sendToServer(ModNetworking.ACTION_UPDATE_BANKING, smoothedBank);
            }
            Vec3 look = player.getLookAngle().normalize();
            double speed = data.monsterActive ? 2.45 : 1.65;
            player.setDeltaMovement(player.getDeltaMovement().lerp(look.scale(speed), 0.38));
        } else {
            smoothedBank = Mth.lerp(0.25F, smoothedBank, 0.0F);
        }

        // --- 2. EMPTY-HAND LEFT CLICK: AIR VORTEX LANCE vs FULL-DESTRUCTIVE CRESCENT SLASH ---
        boolean emptyMain = player.getMainHandItem().isEmpty();
        boolean leftDown = mc.screen == null && emptyMain
                && GLFW.glfwGetMouseButton(mc.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;

        if (leftDown) {
            if (!leftHolding) {
                leftHolding = true;
                leftHoldTicks = 0;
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
                if (leftHoldTicks == 12) {
                    player.playSound(ModSounds.HOVER_HUM.get(), 0.70F, 1.55F);
                }
            }
        } else if (leftHolding) {
            if (leftHoldTicks >= 11) {
                ModNetworking.sendToServer(ModNetworking.ACTION_FIRE_SLICE, 0.0F);
            } else {
                ModNetworking.sendToServer(ModNetworking.ACTION_FIRE_LANCE, 0.0F);
            }
            leftHolding = false;
            leftHoldTicks = 0;
            data.leftChargeTicks = 0;
        }

        // --- 3. EMPTY-HAND RIGHT CLICK: SMOOTH SHORTER WIND TENDRIL (SCROLL LENGTH) ---
        boolean rightDown = mc.screen == null && emptyMain
                && GLFW.glfwGetMouseButton(mc.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;

        if (rightDown) {
            if (!rightHolding) {
                rightHolding = true;
                localTendrilLength = Mth.clamp(localTendrilLength, 3.0F, data.getMaxTendrilLength());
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
            float delta = (float) event.getScrollDeltaY() * 1.15F;
            localTendrilLength = Mth.clamp(localTendrilLength + delta, 2.5F, data.getMaxTendrilLength());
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

        if (player.onGround() && data.flightState == AirPlayerData.FLIGHT_IDLE && !player.isCrouching()) {
            float speedSq = (float) player.getDeltaMovement().horizontalDistanceSqr();
            float idleFactor = Mth.clamp(1.0F - speedSq * 24.0F, 0.15F, 1.0F);
            float bounce = Math.abs(Mth.sin(t * 0.24F)) * 0.14F * idleFactor;
            pose.translate(0.0, bounce, 0.0);
        }

        if (data.monsterActive && data.flightState != AirPlayerData.FLIGHT_ROCKET) {
            float hover = 0.30F + Mth.sin(t * 0.14F) * 0.10F;
            pose.translate(0.0, hover, 0.0);
        }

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

        AirPlayerData data = player.getData(ModAttachments.AIR_DATA);
        boolean isFlying = data.flightState == AirPlayerData.FLIGHT_ROCKET;

        // While Rocket Flying with empty hand, cancel off-hand so our custom dual outstretched flight hands render cleanly!
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            if (isFlying && player.getMainHandItem().isEmpty() && event.getItemStack().isEmpty()) {
                event.setCanceled(true);
            }
            return;
        }

        float pt = event.getPartialTick();
        float t = player.tickCount + pt;
        PoseStack pose = event.getPoseStack();

        // 0. ROCKET FLIGHT FIRST-PERSON POSE: BOTH hands sticking straight out in front & actively moving/banking in the rushing wind!
        if (isFlying && event.getItemStack().isEmpty()) {
            event.setCanceled(true);
            PlayerRenderer playerRenderer = (PlayerRenderer) mc.getEntityRenderDispatcher().getRenderer(player);
            int light = event.getPackedLight();
            float bank = data.bankingRoll;

            for (int sideSign : new int[]{-1, 1}) {
                boolean isRight = sideSign > 0;
                // Dynamic living turbulence & wind-swimming motion in the slipstream!
                float waveY = Mth.sin(t * 0.42F + sideSign * 1.4F) * 0.045F + Mth.cos(t * 0.78F) * 0.015F;
                float waveX = Mth.cos(t * 0.36F + sideSign * 0.9F) * 0.032F;
                float bankLift = -sideSign * (bank * 0.0045F);
                float steerPitch = Mth.sin(t * 0.34F + sideSign) * 7.5F;
                float steerYaw = sideSign * (-10.0F + Mth.cos(t * 0.28F) * 6.0F);

                pose.pushPose();
                // Both arms extended boldly forward in front of the camera!
                pose.translate(sideSign * 0.42F + waveX, -0.34F + waveY + bankLift, -0.78F + Mth.sin(t * 0.5F + sideSign) * 0.035F);
                pose.mulPose(Axis.ZP.rotationDegrees(bank * 0.55F + sideSign * 14.0F));
                pose.mulPose(Axis.YP.rotationDegrees(steerYaw));
                pose.mulPose(Axis.XP.rotationDegrees(82.0F + steerPitch));
                pose.scale(0.92F, 0.92F, 0.92F);

                // Render actual skinned player hand reaching forward!
                if (isRight) {
                    playerRenderer.renderRightHand(pose, event.getMultiBufferSource(), light, player);
                } else {
                    playerRenderer.renderLeftHand(pose, event.getMultiBufferSource(), light, player);
                }

                // Wrap outstretched hand in silky pure-white rushing wind aura sheath!
                pose.pushPose();
                float armCx = isRight ? (-6.0F / 16.0F) : (6.0F / 16.0F);
                pose.translate(armCx, 6.0F / 16.0F, 0.0F);
                VertexConsumer auraVc = event.getMultiBufferSource().getBuffer(RenderType.breezeWind(
                        AirEntityRenderers.WIND_FLOW_TEX,
                        (t * 0.06F) % 1.0F,
                        (-t * 0.24F) % 1.0F
                ));
                AirEntityRenderers.drawGlowingBox(pose, auraVc,
                        2.55F / 16.0F, 6.55F / 16.0F, 2.55F / 16.0F,
                        252, 253, 255, 165);
                pose.popPose();

                pose.popPose();
            }
        }
        // 1. Clean see-through pure-white wind aura sheath wrapping OUTSIDE your actual hand when not rocket flying!
        else if (event.getItemStack().isEmpty()) {
            boolean isRight = player.getMainArm() == HumanoidArm.RIGHT;
            float f = isRight ? 1.0F : -1.0F;
            float equip = event.getEquipProgress();
            float swing = event.getSwingProgress();
            float f1 = Mth.sqrt(swing);
            float f2 = -0.3F * Mth.sin(f1 * Mth.PI);
            float f3 = 0.4F * Mth.sin(f1 * Mth.TWO_PI);
            float f4 = -0.4F * Mth.sin(swing * Mth.PI);
            float f5 = Mth.sin(swing * swing * Mth.PI);
            float f6 = Mth.sin(f1 * Mth.PI);

            float chargeFrac = Mth.clamp(data.leftChargeTicks / 12.0F, 0.0F, 1.0F);
            int innerAlpha = (int) Mth.clamp(110 + chargeFrac * 115 + (data.monsterActive ? 35 : 0), 90, 235);
            int outerAlpha = (int) Mth.clamp(55 + chargeFrac * 70 + (data.monsterActive ? 25 : 0), 45, 145);

            pose.pushPose();
            // Exact vanilla ItemInHandRenderer.renderPlayerArm transform -> 100% locked to your real hand!
            pose.translate(f * (f2 + 0.64000005F), f3 - 0.6F + equip * -0.6F, f4 - 0.71999997F);
            pose.mulPose(Axis.YP.rotationDegrees(f * 45.0F));
            pose.mulPose(Axis.YP.rotationDegrees(f * f6 * 70.0F));
            pose.mulPose(Axis.ZP.rotationDegrees(f * f5 * -20.0F));
            pose.translate(f * -1.0F, 3.6F, 3.5F);
            pose.mulPose(Axis.ZP.rotationDegrees(f * 120.0F));
            pose.mulPose(Axis.XP.rotationDegrees(200.0F));
            pose.mulPose(Axis.YP.rotationDegrees(f * -135.0F));
            pose.translate(f * 5.6F, 0.0F, 0.0F);

            // Match exact PlayerModel arm pivot offset: rightArm at (-5/16, 2/16, 0), leftArm at (+5/16, 2/16, 0)
            // Arm geometry spans x: [-3..1]/16 (right) or [-1..3]/16 (left), y: [-2..10]/16, z: [-2..2]/16
            float armCenterX = isRight ? (-6.0F / 16.0F) : (6.0F / 16.0F);
            float armCenterY = 6.0F / 16.0F;
            pose.translate(armCenterX, armCenterY, 0.0F);

            // Inner silky see-through wind aura sheath (sits cleanly OUTSIDE the hand skin — never clips inside!)
            VertexConsumer innerVc = event.getMultiBufferSource().getBuffer(RenderType.breezeWind(
                    AirEntityRenderers.WIND_FLOW_TEX,
                    (t * (0.025F + chargeFrac * 0.06F)) % 1.0F,
                    (-t * (0.075F + chargeFrac * 0.14F)) % 1.0F
            ));
            AirEntityRenderers.drawGlowingBox(pose, innerVc,
                    2.48F / 16.0F, 6.45F / 16.0F, 2.48F / 16.0F,
                    250, 252, 255, innerAlpha);

            // Outer soft glowing mist halo floating slightly further around the hand!
            VertexConsumer outerVc = event.getMultiBufferSource().getBuffer(RenderType.breezeWind(
                    AirEntityRenderers.WIND_FLOW_TEX,
                    (-t * (0.02F + chargeFrac * 0.05F)) % 1.0F,
                    (-t * (0.11F + chargeFrac * 0.18F)) % 1.0F
            ));
            float breathe = 1.0F + Mth.sin(t * 0.16F) * 0.03F + chargeFrac * 0.10F;
            AirEntityRenderers.drawGlowingBox(pose, outerVc,
                    (2.95F / 16.0F) * breathe, (6.85F / 16.0F) * breathe, (2.95F / 16.0F) * breathe,
                    240, 244, 252, outerAlpha);

            pose.popPose();
        }

        // 2. FIRST-PERSON GHOST FORM ([V]) & [Q] MONSTER SURGE CLAWED SPECTRAL FOREARMS!
        // Makes Ghost Form unmistakably felt and seen right in first-person!
        if (data.monsterActive || data.qSurgeTicks > 0) {
            float emerge = data.monsterActive
                    ? Mth.clamp((data.ghostEmergeTicks + pt) / 14.0F, 0.05F, 1.0F)
                    : Mth.sin((data.qSurgeTicks / 24.0F) * Mth.PI);
            float ease = 1.0F - (1.0F - emerge) * (1.0F - emerge);
            float surgeFwd = data.qSurgeTicks > 0 ? Mth.sin((data.qSurgeTicks / 24.0F) * Mth.PI) * 0.42F : 0.0F;

            VertexConsumer ghostVc = event.getMultiBufferSource().getBuffer(RenderType.breezeWind(
                    AirEntityRenderers.WIND_FLOW_TEX,
                    (t * 0.03F) % 1.0F,
                    (-t * 0.14F) % 1.0F
            ));
            for (int sideSign : new int[]{-1, 1}) {
                pose.pushPose();
                // Towering translucent pure-white ghostly claws framing the outer left & right screen edges
                float sway = Mth.sin(t * 0.14F + sideSign) * 0.025F;
                pose.translate(sideSign * (0.92F - ease * 0.14F), -0.62F + ease * 0.18F + sway, -0.88F - surgeFwd);
                pose.mulPose(Axis.YP.rotationDegrees(-sideSign * 22.0F));
                pose.mulPose(Axis.XP.rotationDegrees(-26.0F - surgeFwd * 40.0F));
                pose.mulPose(Axis.ZP.rotationDegrees(sideSign * 16.0F));
                float sc = 0.55F + ease * 0.45F;
                pose.scale(sc, sc, sc);

                // Spectral forearm & palm
                AirEntityRenderers.drawGlowingBox(pose, ghostVc, 0.13F, 0.11F, 0.34F, 245, 248, 255, (int) (ease * 155));
                // 3 elongated razor-white spectral monster claws reaching forward!
                for (int c = -1; c <= 1; c++) {
                    pose.pushPose();
                    pose.translate(c * 0.075F, 0.04F, -0.34F);
                    pose.mulPose(Axis.XP.rotationDegrees(22.0F));
                    AirEntityRenderers.drawGlowingBox(pose, ghostVc, 0.026F, 0.026F, 0.22F, 255, 255, 255, (int) (ease * 210));
                    pose.popPose();
                }
                pose.popPose();
            }
        }
    }

    private static void resetLocalInputs() {
        prevJumpDown = false;
        jumpHoldAirTicks = 0;
        hoveringNow = false;
        leftHolding = false;
        leftHoldTicks = 0;
        rightHolding = false;
        smoothedBank = 0.0F;
    }
}
