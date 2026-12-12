package com.starkarmory.client;

import com.starkarmory.network.ModNetworking;
import com.starkarmory.network.SuitActionPacket;
import com.starkarmory.suit.SuitState;
import com.starkarmory.suit.SuitStateManager;
import com.starkarmory.suit.SuitType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;

/**
 * Handles all Fisk's Superheroes Iron Man client controls:
 * - [R] Aim Repulsor / Crab Cannon / Charge Mark 85 Continuous Beam (+ Right-Click to fire!)
 * - [C] Nano Blade / [Shift+C] Nano Shield (Mark 50) or Cycle Holo Shield / Blade (Mark 85)
 * - [G] Toggle Hover Mode
 * - [V] Nanite Suit-Up (Mark 50/85) or Sentry Mode Eject (Mark 46)
 * - [X] Toggle Helmet Faceplate & Visor
 * - Double-Tap Space: Launch Controlled Flight / Enter Dive when Sprint-Boosting
 * - Double-Tap A / D while Flying: Acrobatic Barrel Roll left/right
 * - Shift while Flying: Stop Controlled Flight
 */
public final class StarkInputController {
    private static boolean prevJumpDown = false;
    private static boolean prevLeftDown = false;
    private static boolean prevRightDown = false;
    private static long lastJumpPressMs = 0L;
    private static long lastLeftPressMs = 0L;
    private static long lastRightPressMs = 0L;

    private static boolean sentAiming = false;
    private static boolean sentBoosting = false;
    private static boolean sentBlocking = false;

    private static final long DOUBLE_TAP_WINDOW_MS = 280L;

    private StarkInputController() {}

    public static void register() {
        TickEvent.ClientTickEvent.Post.BUS.addListener(StarkInputController::onClientTick);
        InputEvent.InteractionKeyMappingTriggered.UseItem.BUS.addListener(StarkInputController::onUseItem);
    }

    private static void onClientTick(TickEvent.ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.gui.screen() != null) {
            releaseHeldStates();
            return;
        }

        SuitType equipped = SuitType.detectEquipped(player);
        if (equipped == SuitType.NONE) {
            drainClicks();
            releaseHeldStates();
            return;
        }

        SuitState state = SuitStateManager.getClient(player.getId());
        boolean suitActive = state != null && state.isSuitActive();

        while (StarkKeyMappings.KEY_TRANSFORM.consumeClick()) {
            ModNetworking.sendToServer(new SuitActionPacket(SuitActionPacket.Action.TOGGLE_TRANSFORM, false));
        }

        if (!suitActive) {
            drainNonTransformClicks();
            releaseHeldStates();
            return;
        }

        while (StarkKeyMappings.KEY_MASK.consumeClick()) {
            ModNetworking.sendToServer(new SuitActionPacket(SuitActionPacket.Action.TOGGLE_MASK, false));
        }

        while (StarkKeyMappings.KEY_HOVER.consumeClick()) {
            ModNetworking.sendToServer(new SuitActionPacket(SuitActionPacket.Action.TOGGLE_HOVER, false));
        }

        while (StarkKeyMappings.KEY_SECONDARY.consumeClick()) {
            boolean sneaking = player.isShiftKeyDown();
            ModNetworking.sendToServer(new SuitActionPacket(SuitActionPacket.Action.SECONDARY_WEAPON, sneaking));
        }

        boolean aimHeld = StarkKeyMappings.KEY_PRIMARY.isDown();
        if (aimHeld != sentAiming) {
            sentAiming = aimHeld;
            ModNetworking.sendToServer(new SuitActionPacket(SuitActionPacket.Action.SET_AIMING, aimHeld));
        }

        boolean shieldReady = state.weaponMode == SuitState.WEAPON_SHIELD && !aimHeld;
        boolean blockHeld = shieldReady && mc.options.keyUse.isDown();
        if (blockHeld != sentBlocking) {
            sentBlocking = blockHeld;
            ModNetworking.sendToServer(new SuitActionPacket(SuitActionPacket.Action.SET_BLOCKING, blockHeld));
        }

        long now = System.currentTimeMillis();
        boolean jumpDown = mc.options.keyJump.isDown();
        boolean leftDown = mc.options.keyLeft.isDown();
        boolean rightDown = mc.options.keyRight.isDown();
        boolean shiftDown = mc.options.keyShift.isDown();
        boolean sprintDown = mc.options.keySprint.isDown() || player.isSprinting();

        if (jumpDown && !prevJumpDown) {
            if (now - lastJumpPressMs <= DOUBLE_TAP_WINDOW_MS) {
                lastJumpPressMs = 0L;
                if (state.flying && state.boosting) {
                    ModNetworking.sendToServer(new SuitActionPacket(SuitActionPacket.Action.FLIGHT_DIVE, true));
                } else if (!state.flying) {
                    ModNetworking.sendToServer(new SuitActionPacket(SuitActionPacket.Action.FLIGHT_START, true));
                } else {
                    ModNetworking.sendToServer(new SuitActionPacket(SuitActionPacket.Action.FLIGHT_STOP, false));
                }
            } else {
                lastJumpPressMs = now;
            }
        }
        prevJumpDown = jumpDown;

        if (shiftDown && (state.flying || state.diving)) {
            ModNetworking.sendToServer(new SuitActionPacket(SuitActionPacket.Action.FLIGHT_STOP, false));
        }

        boolean boostWanted = state.flying && sprintDown;
        if (boostWanted != sentBoosting) {
            sentBoosting = boostWanted;
            ModNetworking.sendToServer(new SuitActionPacket(SuitActionPacket.Action.FLIGHT_BOOST, boostWanted));
        }

        if (state.flying) {
            if (leftDown && !prevLeftDown) {
                if (now - lastLeftPressMs <= DOUBLE_TAP_WINDOW_MS) {
                    lastLeftPressMs = 0L;
                    ModNetworking.sendToServer(new SuitActionPacket(SuitActionPacket.Action.BARREL_ROLL_LEFT, true));
                } else {
                    lastLeftPressMs = now;
                }
            }
            if (rightDown && !prevRightDown) {
                if (now - lastRightPressMs <= DOUBLE_TAP_WINDOW_MS) {
                    lastRightPressMs = 0L;
                    ModNetworking.sendToServer(new SuitActionPacket(SuitActionPacket.Action.BARREL_ROLL_RIGHT, true));
                } else {
                    lastRightPressMs = now;
                }
            }
        }
        prevLeftDown = leftDown;
        prevRightDown = rightDown;
    }

    private static boolean onUseItem(InputEvent.InteractionKeyMappingTriggered.UseItem event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return false;
        SuitState state = SuitStateManager.getClient(player.getId());
        if (state == null || !state.isSuitActive()) return false;

        if (StarkKeyMappings.KEY_PRIMARY.isDown() && (state.suit == SuitType.MARK46 || state.suit == SuitType.MARK50)) {
            ModNetworking.sendToServer(new SuitActionPacket(SuitActionPacket.Action.FIRE_PRIMARY, true));
            event.setSwingHand(false);
            return true;
        }
        return false;
    }

    private static void releaseHeldStates() {
        if (sentAiming) {
            sentAiming = false;
            ModNetworking.sendToServer(new SuitActionPacket(SuitActionPacket.Action.SET_AIMING, false));
        }
        if (sentBoosting) {
            sentBoosting = false;
            ModNetworking.sendToServer(new SuitActionPacket(SuitActionPacket.Action.FLIGHT_BOOST, false));
        }
        if (sentBlocking) {
            sentBlocking = false;
            ModNetworking.sendToServer(new SuitActionPacket(SuitActionPacket.Action.SET_BLOCKING, false));
        }
    }

    private static void drainClicks() {
        while (StarkKeyMappings.KEY_TRANSFORM.consumeClick()) {}
        drainNonTransformClicks();
    }

    private static void drainNonTransformClicks() {
        while (StarkKeyMappings.KEY_MASK.consumeClick()) {}
        while (StarkKeyMappings.KEY_HOVER.consumeClick()) {}
        while (StarkKeyMappings.KEY_SECONDARY.consumeClick()) {}
    }
}
