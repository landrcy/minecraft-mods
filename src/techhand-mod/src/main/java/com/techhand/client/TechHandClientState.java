package com.techhand.client;

import net.minecraft.util.Mth;

/**
 * Tracks client-side animation and display state for the Cybernetic Tech Hands.
 */
public final class TechHandClientState {
    public enum DisplayMode {
        SMART("message.techhand.mode.smart"),
        ALWAYS("message.techhand.mode.always"),
        HIDDEN("message.techhand.mode.hidden");

        private final String translationKey;

        DisplayMode(String translationKey) {
            this.translationKey = translationKey;
        }

        public String getTranslationKey() {
            return translationKey;
        }

        public DisplayMode next() {
            DisplayMode[] values = values();
            return values[(this.ordinal() + 1) % values.length];
        }
    }

    private static DisplayMode displayMode = DisplayMode.SMART;
    private static float prevCoreAngle = 0.0F;
    private static float coreAngle = 0.0F;
    private static float prevPulseTime = 0.0F;
    private static float pulseTime = 0.0F;
    private static float powerSurge = 0.0F;

    private TechHandClientState() {
    }

    public static DisplayMode getDisplayMode() {
        return displayMode;
    }

    public static DisplayMode cycleDisplayMode() {
        displayMode = displayMode.next();
        return displayMode;
    }

    public static void triggerSurge(float amount) {
        powerSurge = Math.min(1.0F, Math.max(powerSurge, amount));
    }

    public static void tick(boolean sprinting, boolean swinging) {
        prevCoreAngle = coreAngle;
        prevPulseTime = pulseTime;

        if (swinging) {
            triggerSurge(1.0F);
        } else if (sprinting) {
            triggerSurge(0.45F);
        }

        // Base angular speed in radians per tick; surges up to ~2.8x faster under load
        float angularVelocity = 0.11F + powerSurge * 0.20F;
        coreAngle += angularVelocity;
        pulseTime += 0.14F + powerSurge * 0.16F;

        // Smooth decay back toward idle core speed
        powerSurge = Math.max(0.0F, powerSurge - 0.045F);
    }

    public static float getInterpolatedCoreAngle(float partialTick) {
        return Mth.lerp(partialTick, prevCoreAngle, coreAngle);
    }

    public static float getInterpolatedPulseTime(float partialTick) {
        return Mth.lerp(partialTick, prevPulseTime, pulseTime);
    }

    public static float getPowerSurge() {
        return powerSurge;
    }
}
