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
import net.minecraft.client.renderer.MultiBufferSource;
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
 * Air Steppers v2.3 Client Input & First-Person Hand Animation Controller:
 * - Hand Casting Animation State Machine on EVERY attack in both Normal Form & Full-Body Monster Form!
 * - Zero-clipping Monster Form first-person hands: sleek translucent spectral wind-claws fitted cleanly to YOUR hands!
 * - Real mouse-flick physics tracking on grabbed blocks & mobs when releasing the Wind Tendril!
 * - Unlimited spammable Q / Z (22-36 blocks!) / X / C / Double-tap W-S Dash & permanent free [V] toggle!
 * - Outstretched animated dual flying hands during Rocket Flight!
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

    // Client-side smooth hand casting animation state machine (60-144 FPS interpolated!)
    private static int localCastType = AirPlayerData.CAST_NONE;
    private static int localCastTicks = 0;
    private static int localCastDuration = 10;
    private static float lastDashSign = 1.0F;

    // Rolling tendril tip history for crisp real mouse-flick throw physics
    private static final Vec3[] TIP_HISTORY = new Vec3[4];
    private static int tipHistoryCount = 0;

    private AirInputController() {
    }

    private static void startLocalCast(int type, int duration) {
        localCastType = type;
        localCastTicks = duration;
        localCastDuration = Math.max(1, duration);
    }

    private static Vec3 computeFlickVelocity() {
        if (tipHistoryCount < 2) {
            return Vec3.ZERO;
        }
        int newestIdx = Math.min(tipHistoryCount, TIP_HISTORY.length) - 1;
        Vec3 newest = TIP_HISTORY[newestIdx];
        Vec3 prev1 = TIP_HISTORY[newestIdx - 1];
        Vec3 oldest = TIP_HISTORY[0];

        Vec3 instantDelta = newest.subtract(prev1);
        Vec3 avgDelta = newest.subtract(oldest).scale(1.0 / newestIdx);
        // Blend instant snap with 3-tick swing so fast mouse flicks feel ultra-responsive & accurate!
        return instantDelta.scale(0.65).add(avgDelta.scale(0.35));
    }

    private static void pushTipSample(Vec3 tip) {
        if (tipHistoryCount < TIP_HISTORY.length) {
            TIP_HISTORY[tipHistoryCount++] = tip;
        } else {
            System.arraycopy(TIP_HISTORY, 1, TIP_HISTORY, 0, TIP_HISTORY.length - 1);
            TIP_HISTORY[TIP_HISTORY.length - 1] = tip;
        }
    }

    private static void clearTipHistory() {
        tipHistoryCount = 0;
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
            startLocalCast(AirPlayerData.CAST_Q_SURGE, 22);
            return;
        }

        // Double-tap W (forward) or S (backward) -> Spammable Directional Air Dash!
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
        lastDashSign = dirSign;
        ModNetworking.sendToServer(ModNetworking.ACTION_AIR_DASH, dirSign);
        startLocalCast(AirPlayerData.CAST_AIR_DASH, 10);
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

        if (localCastTicks > 0) {
            localCastTicks--;
            if (localCastTicks == 0) {
                localCastType = AirPlayerData.CAST_NONE;
            }
        }

        // Toggle [V] Full-Body Wind Monster + [Z] Long Blink + [X] Cyclone + [C] Tempest Barrage
        while (AirSteppersClientEvents.WIND_MONSTER_KEY.consumeClick()) {
            if (AirSteppersItem.isWearing(player)) {
                ModNetworking.sendToServer(ModNetworking.ACTION_TOGGLE_MONSTER, 0.0F);
                startLocalCast(AirPlayerData.CAST_Q_SURGE, 16);
            }
        }
        while (AirSteppersClientEvents.GALE_BLINK_KEY.consumeClick()) {
            if (AirSteppersItem.isWearing(player)) {
                ModNetworking.sendToServer(ModNetworking.ACTION_Z_GALE_BLINK, 0.0F);
                startLocalCast(AirPlayerData.CAST_Z_BLINK, 10);
            }
        }
        while (AirSteppersClientEvents.CYCLONE_PULL_KEY.consumeClick()) {
            if (AirSteppersItem.isWearing(player)) {
                ModNetworking.sendToServer(ModNetworking.ACTION_X_CYCLONE_PULL, 0.0F);
                startLocalCast(AirPlayerData.CAST_X_CYCLONE, 16);
            }
        }
        while (AirSteppersClientEvents.TEMPEST_BARRAGE_KEY.consumeClick()) {
            if (AirSteppersItem.isWearing(player)) {
                ModNetworking.sendToServer(ModNetworking.ACTION_C_TEMPEST_BARRAGE, 0.0F);
                startLocalCast(AirPlayerData.CAST_C_BARRAGE, 16);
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
            if (data.flightState == AirPlayerData.FLIGHT_ROCKET) {
                if (jumpDown && !prevJumpDown) {
                    ModNetworking.sendToServer(ModNetworking.ACTION_STOP_FLIGHT, 0.0F);
                    Vec3 cur = player.getDeltaMovement();
                    player.setDeltaMovement(cur.x * 0.12, Math.max(-0.04, cur.y * 0.12), cur.z * 0.12);
                    jumpHoldAirTicks = 0;
                    hoveringNow = false;
                }
            } else {
                if (jumpDown && !prevJumpDown) {
                    ModNetworking.sendToServer(ModNetworking.ACTION_AIR_JUMP, 0.0F);
                    Vec3 cur = player.getDeltaMovement();
                    player.setDeltaMovement(cur.x, data.monsterActive ? 1.18 : 0.86, cur.z);
                    jumpHoldAirTicks = 1;
                    hoveringNow = false;
                } else if (jumpDown) {
                    jumpHoldAirTicks++;
                    if (jumpHoldAirTicks == 6) {
                        hoveringNow = true;
                        ModNetworking.sendToServer(ModNetworking.ACTION_START_HOVER, 0.0F);
                    }
                    if (hoveringNow) {
                        Vec3 v = player.getDeltaMovement();
                        player.setDeltaMovement(v.x * 0.78, Math.max(-0.015, v.y * 0.45), v.z * 0.78);
                    }
                } else {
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
                    Vec3 flick = computeFlickVelocity();
                    ModNetworking.sendToServer(ModNetworking.ACTION_THROW_GRABBED, 0.0F,
                            (float) flick.x, (float) flick.y, (float) flick.z);
                    startLocalCast(AirPlayerData.CAST_TENDRIL_THROW, 11);
                    rightHolding = false;
                    leftHolding = false;
                    clearTipHistory();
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
                startLocalCast(AirPlayerData.CAST_CRESCENT, 14);
            } else {
                ModNetworking.sendToServer(ModNetworking.ACTION_FIRE_LANCE, 0.0F);
                startLocalCast(AirPlayerData.CAST_LANCE, 10);
            }
            leftHolding = false;
            leftHoldTicks = 0;
            data.leftChargeTicks = 0;
        }

        // --- 3. EMPTY-HAND RIGHT CLICK: WIND TENDRIL WITH REAL FLICK-THROW PHYSICS ---
        boolean rightDown = mc.screen == null && emptyMain
                && GLFW.glfwGetMouseButton(mc.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;

        if (rightDown) {
            if (!rightHolding) {
                rightHolding = true;
                clearTipHistory();
                localTendrilLength = Mth.clamp(localTendrilLength, 3.0F, data.getMaxTendrilLength());
                ModNetworking.sendToServer(ModNetworking.ACTION_START_TENDRIL, localTendrilLength);
            }
            // Record live world-space tip position every tick so releasing mid-flick flings blocks & mobs cleanly!
            float len = data.tendrilLength > 1.0F ? data.tendrilLength : localTendrilLength;
            Vec3 currentTip = player.getEyePosition().add(player.getLookAngle().normalize().scale(len));
            pushTipSample(currentTip);
        } else if (rightHolding) {
            rightHolding = false;
            Vec3 flick = computeFlickVelocity();
            clearTipHistory();
            ModNetworking.sendToServer(ModNetworking.ACTION_RELEASE_TENDRIL, 0.0F,
                    (float) flick.x, (float) flick.y, (float) flick.z);
            if (flick.length() > 0.14) {
                startLocalCast(AirPlayerData.CAST_TENDRIL_THROW, 11);
            }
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
            float delta = (float) event.getScrollDeltaY() * (data.monsterActive ? 1.65F : 1.15F);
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

        if (player.onGround() && data.flightState == AirPlayerData.FLIGHT_IDLE && !player.isCrouching() && !data.monsterActive) {
            float speedSq = (float) player.getDeltaMovement().horizontalDistanceSqr();
            float idleFactor = Mth.clamp(1.0F - speedSq * 24.0F, 0.15F, 1.0F);
            float bounce = Math.abs(Mth.sin(t * 0.24F)) * 0.14F * idleFactor;
            pose.translate(0.0, bounce, 0.0);
        }

        // Suspend player HIGH UP inside the Full-Body Wind Monster's upper chest (+1.15 blocks up, matching CameraMixin 1:1!)
        if (data.monsterActive && data.flightState != AirPlayerData.FLIGHT_ROCKET) {
            float emerge = Mth.clamp((data.ghostEmergeTicks + event.getPartialTick()) / 14.0F, 0.0F, 1.0F);
            float ease = 1.0F - (1.0F - emerge) * (1.0F - emerge);
            float hover = (1.15F * ease) + Mth.sin(t * 0.14F) * 0.05F * ease;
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
        boolean emptyMain = player.getMainHandItem().isEmpty();
        boolean hasCustomHands = emptyMain && (
                isFlying
                || data.monsterActive
                || localCastTicks > 0
                || data.leftChargeTicks > 0
                || rightHolding
                || data.tendrilActive
        );

        // Cancel off-hand when our custom dual-hand choreography is active (zero overlap!)
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            if (hasCustomHands && event.getItemStack().isEmpty()) {
                event.setCanceled(true);
            }
            return;
        }

        if (!event.getItemStack().isEmpty()) {
            return;
        }

        float pt = event.getPartialTick();
        float t = player.tickCount + pt;
        PoseStack pose = event.getPoseStack();
        MultiBufferSource buffer = event.getMultiBufferSource();
        int light = event.getPackedLight();

        // 0. ROCKET FLIGHT FIRST-PERSON POSE: Rock-steady aerodynamic Superman flight hands (tiny slipstream micro-buzz, ZERO falling flail!)
        if (isFlying) {
            event.setCanceled(true);
            PlayerRenderer playerRenderer = (PlayerRenderer) mc.getEntityRenderDispatcher().getRenderer(player);
            float bank = data.bankingRoll;

            for (int sideSign : new int[]{-1, 1}) {
                boolean isRight = sideSign > 0;
                float microY = Mth.sin(t * 0.55F + sideSign * 1.2F) * 0.008F;
                float microX = Mth.cos(t * 0.45F + sideSign) * 0.005F;
                float bankLift = -sideSign * (bank * 0.0035F);
                float steerPitch = Mth.sin(t * 0.40F + sideSign) * 1.4F;
                float steerYaw = sideSign * 8.0F;

                pose.pushPose();
                pose.translate(sideSign * 0.44F + microX, -0.32F + microY + bankLift, -0.18F);
                pose.mulPose(Axis.ZP.rotationDegrees(bank * 0.42F - sideSign * 8.0F));
                pose.mulPose(Axis.YP.rotationDegrees(steerYaw));
                pose.mulPose(Axis.XP.rotationDegrees(-88.0F + steerPitch));
                pose.scale(0.90F, 0.90F, 0.90F);

                renderSkinnedHandWithAura(playerRenderer, player, pose, buffer, light, isRight, t, 0.45F, data.monsterActive);
                pose.popPose();
            }
            return;
        }

        // 1. CUSTOM ANIMATED DUAL-HAND CHOREOGRAPHY (All Attacks, Charge, Tendril & Clean Non-Clipping Monster Form!)
        if (hasCustomHands) {
            event.setCanceled(true);
            PlayerRenderer playerRenderer = (PlayerRenderer) mc.getEntityRenderDispatcher().getRenderer(player);

            float chargeFrac = Mth.clamp(data.leftChargeTicks / 12.0F, 0.0F, 1.0F);
            float castProg = localCastTicks > 0
                    ? Mth.clamp(1.0F - ((localCastTicks - pt) / (float) localCastDuration), 0.0F, 1.0F)
                    : 0.0F;
            boolean monster = data.monsterActive;

            // Default clean low combat stance: shoulder tucked at z=-0.14, fist reaching cleanly forward to z=-0.78!
            // Zero view obstruction, zero camera clipping!
            float rx = monster ? 0.52F : 0.48F;
            float ry = monster ? -0.46F : -0.44F;
            float rz = -0.14F;
            float rPitch = -74.0F;
            float rYaw = 12.0F;
            float rRoll = -10.0F;

            float lx = monster ? -0.52F : -0.54F;
            float ly = monster ? -0.46F : -0.52F;
            float lz = -0.14F;
            float lPitch = -74.0F;
            float lYaw = -12.0F;
            float lRoll = 10.0F;

            float idleSway = Mth.sin(t * 0.16F) * 0.016F;
            ry += idleSway;
            ly -= idleSway * 0.85F;

            boolean renderLeftHand = monster || localCastTicks > 0 || chargeFrac > 0.05F || rightHolding || data.tendrilActive;

            // Active Right-Click Tendril reaching grip pose
            if (rightHolding || data.tendrilActive) {
                float gripPulse = Mth.sin(t * 0.32F) * 0.015F;
                rx = 0.36F;
                ry = -0.32F + gripPulse;
                rz = -0.22F;
                rPitch = -86.0F + Mth.sin(t * 0.25F) * 3.0F;
                rYaw = 8.0F;
                rRoll = -14.0F;

                lx = -0.54F;
                ly = -0.52F;
                lz = -0.10F;
                lPitch = -64.0F;
                lYaw = -18.0F;
                lRoll = 16.0F;
            }

            // Left-Click Hold Charging Crescent Slash (coils back & gathers pure-white gale energy!)
            if (chargeFrac > 0.01F && localCastTicks == 0) {
                float shake = chargeFrac > 0.75F ? Mth.sin(t * 2.2F) * 0.014F : 0.0F;
                rx = Mth.lerp(chargeFrac, rx, 0.68F) + shake;
                ry = Mth.lerp(chargeFrac, ry, -0.28F) + shake * 0.6F;
                rz = Mth.lerp(chargeFrac, rz, -0.02F);
                rPitch = Mth.lerp(chargeFrac, rPitch, -58.0F);
                rYaw = Mth.lerp(chargeFrac, rYaw, -36.0F);
                rRoll = Mth.lerp(chargeFrac, rRoll, -32.0F);

                lx = Mth.lerp(chargeFrac, lx, -0.42F);
                ly = Mth.lerp(chargeFrac, ly, -0.38F);
                lz = Mth.lerp(chargeFrac, lz, -0.22F);
                lPitch = Mth.lerp(chargeFrac, lPitch, -84.0F);
                lYaw = Mth.lerp(chargeFrac, lYaw, -14.0F);
            }

            // Active Attack Choreography (crisp eased motions on EVERY ability!)
            if (localCastTicks > 0) {
                float p = castProg;
                float snap = Mth.sin(p * Mth.PI);
                float fastOut = p < 0.35F ? (p / 0.35F) : Mth.clamp(1.0F - (p - 0.35F) / 0.65F, 0.0F, 1.0F);
                float easeOut = 1.0F - (1.0F - fastOut) * (1.0F - fastOut);

                switch (localCastType) {
                    case AirPlayerData.CAST_LANCE -> {
                        // Crisp forward palm-thrust punch with right hand, left counter-balances!
                        rx = Mth.lerp(easeOut, 0.48F, 0.20F);
                        ry = Mth.lerp(easeOut, -0.44F, -0.26F);
                        rz = Mth.lerp(easeOut, -0.14F, -0.52F);
                        rPitch = Mth.lerp(easeOut, -74.0F, -92.0F);
                        rYaw = Mth.lerp(easeOut, 12.0F, 18.0F);
                        rRoll = Mth.lerp(easeOut, -10.0F, 24.0F);

                        lx = -0.56F;
                        ly = Mth.lerp(easeOut, -0.52F, -0.60F);
                        lz = Mth.lerp(easeOut, -0.14F, 0.02F);
                        lPitch = -58.0F;
                    }
                    case AirPlayerData.CAST_CRESCENT -> {
                        // Sweeping horizontal wind-blade slash right-to-left across the screen!
                        float sweep = Mth.clamp(p * 1.45F, 0.0F, 1.0F);
                        float easeSweep = 1.0F - (1.0F - sweep) * (1.0F - sweep);
                        float settle = p > 0.72F ? (p - 0.72F) / 0.28F : 0.0F;
                        rx = Mth.lerp(settle, Mth.lerp(easeSweep, 0.68F, -0.26F), 0.48F);
                        ry = Mth.lerp(settle, -0.26F - Mth.sin(easeSweep * Mth.PI) * 0.12F, -0.44F);
                        rz = Mth.lerp(settle, -0.28F - Mth.sin(easeSweep * Mth.PI) * 0.22F, -0.14F);
                        rPitch = Mth.lerp(settle, -88.0F, -74.0F);
                        rYaw = Mth.lerp(settle, Mth.lerp(easeSweep, -44.0F, 58.0F), 12.0F);
                        rRoll = Mth.lerp(settle, Mth.lerp(easeSweep, -42.0F, 48.0F), -10.0F);

                        lx = -0.56F;
                        ly = -0.54F;
                        lz = -0.04F;
                        lPitch = -56.0F;
                    }
                    case AirPlayerData.CAST_Q_SURGE -> {
                        // Both hands slam inward to chest then thrust powerfully wide & forward as the Wind Monster surges out!
                        if (p < 0.28F) {
                            float k = p / 0.28F;
                            rx = Mth.lerp(k, 0.50F, 0.22F);
                            lx = -rx;
                            ry = Mth.lerp(k, -0.45F, -0.32F);
                            ly = ry;
                            rz = Mth.lerp(k, -0.14F, -0.04F);
                            lz = rz;
                            rYaw = Mth.lerp(k, 12.0F, 34.0F);
                            lYaw = -rYaw;
                            rPitch = -76.0F;
                            lPitch = -76.0F;
                        } else {
                            float k = (p - 0.28F) / 0.72F;
                            float thrust = Mth.sin(k * Mth.PI);
                            rx = Mth.lerp(thrust, 0.50F, 0.42F);
                            lx = -rx;
                            ry = Mth.lerp(thrust, -0.45F, -0.24F);
                            ly = ry;
                            rz = Mth.lerp(thrust, -0.14F, -0.56F);
                            lz = rz;
                            rPitch = Mth.lerp(thrust, -74.0F, -94.0F);
                            lPitch = rPitch;
                            rYaw = Mth.lerp(thrust, 12.0F, -18.0F);
                            lYaw = -rYaw;
                            rRoll = Mth.lerp(thrust, -10.0F, 28.0F);
                            lRoll = -rRoll;
                        }
                    }
                    case AirPlayerData.CAST_Z_BLINK -> {
                        // High-speed wind-step: both hands sweep sharply backward as you blink forward!
                        rx = 0.56F + snap * 0.14F;
                        lx = -rx;
                        ry = -0.46F - snap * 0.14F;
                        ly = ry;
                        rz = -0.14F + snap * 0.26F;
                        lz = rz;
                        rPitch = -74.0F + snap * 32.0F;
                        lPitch = rPitch;
                        rYaw = 12.0F - snap * 24.0F;
                        lYaw = -rYaw;
                    }
                    case AirPlayerData.CAST_X_CYCLONE -> {
                        // Both hands coil low inward then heave violently UPWARD launching mobs sky-high!
                        if (p < 0.36F) {
                            float k = p / 0.36F;
                            rx = Mth.lerp(k, 0.50F, 0.26F);
                            lx = -rx;
                            ry = Mth.lerp(k, -0.46F, -0.64F);
                            ly = ry;
                            rz = -0.18F;
                            lz = -0.18F;
                            rPitch = -98.0F;
                            lPitch = -98.0F;
                        } else {
                            float k = (p - 0.36F) / 0.64F;
                            float heave = Mth.sin(k * Mth.PI);
                            rx = Mth.lerp(heave, 0.50F, 0.40F);
                            lx = -rx;
                            ry = Mth.lerp(heave, -0.46F, -0.12F);
                            ly = ry;
                            rz = Mth.lerp(heave, -0.14F, -0.34F);
                            lz = rz;
                            rPitch = Mth.lerp(heave, -74.0F, -36.0F);
                            lPitch = rPitch;
                            rRoll = Mth.lerp(heave, -10.0F, 24.0F);
                            lRoll = -rRoll;
                        }
                    }
                    case AirPlayerData.CAST_C_BARRAGE -> {
                        // Rapid alternating left-right cross-slash combo!
                        float wave = Mth.sin(p * Mth.TWO_PI * 1.5F);
                        float amp = Mth.sin(p * Mth.PI);
                        rx = 0.44F + wave * 0.28F * amp;
                        lx = -0.44F + wave * 0.28F * amp;
                        ry = -0.34F + wave * 0.10F * amp;
                        ly = -0.34F - wave * 0.10F * amp;
                        rz = -0.24F - Math.abs(wave) * 0.24F * amp;
                        lz = -0.24F - Math.abs(wave) * 0.24F * amp;
                        rPitch = -86.0F;
                        lPitch = -86.0F;
                        rYaw = wave * 42.0F * amp;
                        lYaw = -wave * 42.0F * amp;
                        rRoll = -wave * 32.0F * amp;
                        lRoll = wave * 32.0F * amp;
                    }
                    case AirPlayerData.CAST_TENDRIL_THROW -> {
                        // Snappy whip-flick throw follow-through!
                        rx = Mth.lerp(easeOut, 0.44F, -0.04F);
                        ry = Mth.lerp(easeOut, -0.34F, -0.18F);
                        rz = Mth.lerp(easeOut, -0.18F, -0.52F);
                        rPitch = Mth.lerp(easeOut, -76.0F, -98.0F);
                        rYaw = Mth.lerp(easeOut, -18.0F, 42.0F);
                        rRoll = Mth.lerp(easeOut, -20.0F, 40.0F);
                    }
                    case AirPlayerData.CAST_AIR_DASH -> {
                        // Forward dash: sweep hands back; Backward dash: thrust palms forward!
                        float dir = lastDashSign;
                        rx = 0.52F + snap * 0.10F;
                        lx = -rx;
                        ry = -0.44F - dir * snap * 0.08F;
                        ly = ry;
                        rz = -0.16F + dir * snap * 0.24F;
                        lz = rz;
                        rPitch = -76.0F + dir * snap * 24.0F;
                        lPitch = rPitch;
                    }
                    default -> {
                    }
                }
            }

            float auraIntensity = Mth.clamp(chargeFrac + (localCastTicks > 0 ? 0.55F : 0.0F) + (monster ? 0.35F : 0.0F), 0.15F, 1.0F);

            // Render Right Hand (always visible)
            pose.pushPose();
            pose.translate(rx, ry, rz);
            pose.mulPose(Axis.ZP.rotationDegrees(rRoll));
            pose.mulPose(Axis.YP.rotationDegrees(rYaw));
            pose.mulPose(Axis.XP.rotationDegrees(rPitch));
            pose.scale(0.84F, 0.84F, 0.84F);
            renderSkinnedHandWithAura(playerRenderer, player, pose, buffer, light, true, t, auraIntensity, monster);
            pose.popPose();

            // Render Left Hand when casting, charging, tendril, or in Monster Form
            if (renderLeftHand) {
                pose.pushPose();
                pose.translate(lx, ly, lz);
                pose.mulPose(Axis.ZP.rotationDegrees(lRoll));
                pose.mulPose(Axis.YP.rotationDegrees(lYaw));
                pose.mulPose(Axis.XP.rotationDegrees(lPitch));
                pose.scale(0.84F, 0.84F, 0.84F);
                renderSkinnedHandWithAura(playerRenderer, player, pose, buffer, light, false, t, auraIntensity, monster);
                pose.popPose();
            }
            return;
        }

        // 2. IDLE IN NORMAL FORM: Vanilla right hand + clean see-through pure-white wind aura sheath hugging outside!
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

        pose.pushPose();
        pose.translate(f * (f2 + 0.64000005F), f3 - 0.6F + equip * -0.6F, f4 - 0.71999997F);
        pose.mulPose(Axis.YP.rotationDegrees(f * 45.0F));
        pose.mulPose(Axis.YP.rotationDegrees(f * f6 * 70.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(f * f5 * -20.0F));
        pose.translate(f * -1.0F, 3.6F, 3.5F);
        pose.mulPose(Axis.ZP.rotationDegrees(f * 120.0F));
        pose.mulPose(Axis.XP.rotationDegrees(200.0F));
        pose.mulPose(Axis.YP.rotationDegrees(f * -135.0F));
        pose.translate(f * 5.6F, 0.0F, 0.0F);

        float armCenterX = isRight ? (-6.0F / 16.0F) : (6.0F / 16.0F);
        pose.translate(armCenterX, 6.0F / 16.0F, 0.0F);

        VertexConsumer innerVc = buffer.getBuffer(RenderType.breezeWind(
                AirEntityRenderers.WIND_FLOW_TEX,
                (t * 0.025F) % 1.0F,
                (-t * 0.075F) % 1.0F
        ));
        AirEntityRenderers.drawGlowingBox(pose, innerVc,
                2.85F / 16.0F, 6.78F / 16.0F, 2.85F / 16.0F,
                250, 252, 255, 112);

        VertexConsumer outerVc = buffer.getBuffer(RenderType.breezeWind(
                AirEntityRenderers.WIND_FLOW_TEX,
                (-t * 0.02F) % 1.0F,
                (-t * 0.11F) % 1.0F
        ));
        float breathe = 1.0F + Mth.sin(t * 0.16F) * 0.025F;
        AirEntityRenderers.drawGlowingBox(pose, outerVc,
                (3.25F / 16.0F) * breathe, (7.12F / 16.0F) * breathe, (3.25F / 16.0F) * breathe,
                240, 244, 252, 54);

        pose.popPose();
    }

    /**
     * Renders the player's actual skinned arm centered at X=0 (shoulder at Y=0, fist at Y=+12/16),
     * wrapped cleanly OUTSIDE with a see-through pure-white wind aura sheath (clears outer skin sleeves!).
     * In Monster Form, also fits sleek, non-clipping translucent spectral wind talons directly off the fingertips!
     */
    private static void renderSkinnedHandWithAura(
            PlayerRenderer playerRenderer,
            AbstractClientPlayer player,
            PoseStack pose,
            MultiBufferSource buffer,
            int light,
            boolean isRight,
            float t,
            float intensity,
            boolean monsterClaws
    ) {
        // Center PlayerModel arm horizontally at X=0 so caller translations are exact screen-space pivots
        pose.pushPose();
        pose.translate(isRight ? (6.0F / 16.0F) : (-6.0F / 16.0F), 0.0F, 0.0F);

        // Pass 1: Actual player skinned hand
        if (isRight) {
            playerRenderer.renderRightHand(pose, buffer, light, player);
        } else {
            playerRenderer.renderLeftHand(pose, buffer, light, player);
        }

        // Pass 2: Sleek see-through wind aura sheath + optional Monster Form fingertip wind-claws (single VertexConsumer!)
        pose.pushPose();
        float armCx = isRight ? (-6.0F / 16.0F) : (6.0F / 16.0F);
        pose.translate(armCx, 6.0F / 16.0F, 0.0F);

        int alpha = (int) Mth.clamp(112 + intensity * 100, 96, 220);
        VertexConsumer auraVc = buffer.getBuffer(RenderType.breezeWind(
                AirEntityRenderers.WIND_FLOW_TEX,
                (t * (0.035F + intensity * 0.05F)) % 1.0F,
                (-t * (0.12F + intensity * 0.14F)) % 1.0F
        ));
        AirEntityRenderers.drawGlowingBox(pose, auraVc,
                2.85F / 16.0F, 6.78F / 16.0F, 2.85F / 16.0F,
                250, 252, 255, alpha);

        // Sleek Monster Form translucent spectral wind talons extending smoothly off your fingertips!
        if (monsterClaws) {
            for (int c = -1; c <= 1; c++) {
                float cx = c * (1.25F / 16.0F);
                float clawLen = (c == 0 ? 3.5F : 2.8F) / 16.0F;
                pose.pushPose();
                pose.translate(cx, (6.7F / 16.0F) + clawLen * 0.5F, -0.015F);
                pose.mulPose(Axis.XP.rotationDegrees(-12.0F));
                pose.mulPose(Axis.ZP.rotationDegrees(c * -7.0F));
                AirEntityRenderers.drawGlowingBox(pose, auraVc,
                        0.36F / 16.0F, clawLen * 0.55F, 0.36F / 16.0F,
                        255, 255, 255, 205);
                pose.popPose();
            }
        }
        pose.popPose();
        pose.popPose();
    }

    private static void resetLocalInputs() {
        prevJumpDown = false;
        jumpHoldAirTicks = 0;
        hoveringNow = false;
        leftHolding = false;
        leftHoldTicks = 0;
        rightHolding = false;
        smoothedBank = 0.0F;
        localCastType = AirPlayerData.CAST_NONE;
        localCastTicks = 0;
        clearTipHistory();
    }
}
