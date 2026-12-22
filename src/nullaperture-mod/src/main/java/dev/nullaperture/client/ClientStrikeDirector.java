package dev.nullaperture.client;

import dev.nullaperture.ModRegistries;
import dev.nullaperture.network.ModNetwork;
import dev.nullaperture.strike.StrikeSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Client-side cinema director handling:
 * - Creeping letterbox bars & HUD auto-hide
 * - Oppressive containment drone & hard cut to DEAD SILENCE during Act 3 vacuum
 * - Distance-delayed shockwave boom, camera shake, and exposure flash (matching 64 blocks/sec voxel ring!)
 */
public final class ClientStrikeDirector {
    public static final double SHOCKWAVE_SPEED_BPT = 3.4; // 68 blocks/sec

    public static final class ShockwaveRing {
        public final Vec3 origin;
        public float radius = 0.0f;
        public int age = 0;
        public final int maxAge = 95;
        public boolean hitLocalPlayer = false;
        public final boolean applyKnockback;

        public ShockwaveRing(Vec3 origin, boolean applyKnockback) {
            this.origin = origin;
            this.applyKnockback = applyKnockback;
        }
    }

    private static boolean strikeActive = false;
    private static int activeStrikeTicks = 0;
    private static String phaseLabel = "STANDBY";
    private static float letterboxTarget = 0.0f;
    private static float letterboxProgress = 0.0f;
    private static float prevLetterboxProgress = 0.0f;

    private static float vacuumDarkness = 0.0f;
    private static float vacuumDarknessTarget = 0.0f;
    private static float exposureFlash = 0.0f;

    private static float shakeIntensity = 0.0f;
    private static float shakeTime = 0.0f;

    private static SoundInstance activeDroneSound = null;
    private static final List<ShockwaveRing> shockwaves = new ArrayList<>();

    private ClientStrikeDirector() {}

    public static void onServerCue(ModNetwork.StrikeCuePayload p) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 pos = new Vec3(p.x(), p.y(), p.z());

        switch (p.cue()) {
            case ModNetwork.CUE_START -> {
                strikeActive = true;
                activeStrikeTicks = 0;
                phaseLabel = "ORBITAL DEPLOYMENT";
                letterboxTarget = p.cinemaMode() ? 1.0f : 0.0f;
                vacuumDarknessTarget = 0.0f;
            }
            case ModNetwork.CUE_SEISMIC -> {
                phaseLabel = "SEISMIC FRACTURE";
                // Subtle low earth tremor as glowing fault cracks spider-web across the valley
                shakeIntensity = Math.max(shakeIntensity, 0.55f);
            }
            case ModNetwork.CUE_DRONE -> {
                phaseLabel = "TECTONIC SHEAR // CONTAINMENT";
                stopDrone(mc);
                activeDroneSound = SimpleSoundInstance.forUI(ModRegistries.SOUND_CONTAINMENT_DRONE.get(), 1.0f, 0.72f);
                mc.getSoundManager().play(activeDroneSound);
            }
            case ModNetwork.CUE_VACUUM_SILENCE -> {
                phaseLabel = "VACUUM LOCK // SILENCE";
                stopDrone(mc);
                mc.getSoundManager().play(SimpleSoundInstance.forUI(ModRegistries.SOUND_VACUUM_DRAIN.get(), 1.0f, 0.85f));
                vacuumDarknessTarget = 1.0f;
            }
            case ModNetwork.CUE_DETONATE -> {
                phaseLabel = "PHASE COLLAPSE";
                vacuumDarknessTarget = 0.0f;
                shockwaves.add(new ShockwaveRing(pos, p.knockback()));
            }
            case ModNetwork.CUE_FALLOUT -> {
                phaseLabel = "PYROCLASTIC FALLOUT";
                mc.getSoundManager().play(SimpleSoundInstance.forUI(ModRegistries.SOUND_FALLOUT_RUMBLE.get(), 1.0f, 0.62f));
            }
            case ModNetwork.CUE_END -> {
                strikeActive = false;
                letterboxTarget = 0.0f;
                vacuumDarknessTarget = 0.0f;
                phaseLabel = "STANDBY";
                stopDrone(mc);
            }
            case ModNetwork.CUE_STOP_ALL -> {
                resetAll();
            }
            default -> {}
        }
    }

    public static void resetAll() {
        Minecraft mc = Minecraft.getInstance();
        stopDrone(mc);
        strikeActive = false;
        activeStrikeTicks = 0;
        phaseLabel = "STANDBY";
        letterboxTarget = 0.0f;
        letterboxProgress = 0.0f;
        prevLetterboxProgress = 0.0f;
        vacuumDarkness = 0.0f;
        vacuumDarknessTarget = 0.0f;
        exposureFlash = 0.0f;
        shakeIntensity = 0.0f;
        shockwaves.clear();
    }

    private static void stopDrone(Minecraft mc) {
        if (activeDroneSound != null) {
            mc.getSoundManager().stop(activeDroneSound);
            activeDroneSound = null;
        }
    }

    public static void tickClient() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            if (strikeActive) resetAll();
            return;
        }

        prevLetterboxProgress = letterboxProgress;
        if (strikeActive) {
            activeStrikeTicks++;
            letterboxTarget = StrikeSettings.cinemaMode ? (activeStrikeTicks > 665 ? 0.0f : 1.0f) : 0.0f;
            if (activeStrikeTicks > 750) {
                strikeActive = false;
                letterboxTarget = 0.0f;
                vacuumDarknessTarget = 0.0f;
            }
        }

        // Smooth creeping letterbox transition (slow eerie dread creep!)
        letterboxProgress += (letterboxTarget - letterboxProgress) * 0.065f;
        if (Math.abs(letterboxTarget - letterboxProgress) < 0.002f) {
            letterboxProgress = letterboxTarget;
        }

        vacuumDarkness += (vacuumDarknessTarget - vacuumDarkness) * 0.09f;
        exposureFlash = Math.max(0.0f, exposureFlash - 0.065f);

        if (shakeIntensity > 0.001f) {
            shakeTime += 1.0f;
            shakeIntensity *= 0.90f;
            if (shakeIntensity < 0.01f) shakeIntensity = 0.0f;
        }

        // Advance expanding voxel shockwaves and trigger exact distance-delayed boom + shake when ring crosses player!
        Vec3 playerPos = mc.player.position();
        Iterator<ShockwaveRing> it = shockwaves.iterator();
        while (it.hasNext()) {
            ShockwaveRing ring = it.next();
            ring.age++;
            ring.radius += (float) SHOCKWAVE_SPEED_BPT;

            if (!ring.hitLocalPlayer) {
                double dist = playerPos.distanceTo(ring.origin);
                if (ring.radius >= dist) {
                    ring.hitLocalPlayer = true;
                    onShockwaveArrivedAtPlayer(mc, dist, ring.applyKnockback);
                }
            }
            if (ring.age >= ring.maxAge) {
                it.remove();
            }
        }
    }

    private static void onShockwaveArrivedAtPlayer(Minecraft mc, double dist, boolean applyKnockback) {
        float atten = (float) Mth.clamp(1.15 - dist / 240.0, 0.22, 1.0);
        // Play the seismic shockwave boom at the exact moment the visible voxel ring reaches the player!
        mc.getSoundManager().play(SimpleSoundInstance.forUI(ModRegistries.SOUND_DETONATION_BOOM.get(),
                0.96f - atten * 0.06f, atten));

        // Heavy low-frequency camera shake + crisp brief exposure flash
        shakeIntensity = Math.max(shakeIntensity, (applyKnockback ? 3.4f : 1.6f) * atten);
        exposureFlash = Math.max(exposureFlash, 0.72f * atten);
    }

    public static float getLetterboxProgress(float partialTick) {
        return Mth.lerp(partialTick, prevLetterboxProgress, letterboxProgress);
    }

    public static boolean shouldHideVanillaHud() {
        return StrikeSettings.cinemaMode && letterboxProgress > 0.12f;
    }

    public static boolean isStrikeActive() { return strikeActive; }
    public static String getPhaseLabel() { return phaseLabel; }
    public static float getVacuumDarkness() { return vacuumDarkness; }
    public static float getExposureFlash() { return exposureFlash; }
    public static float getShakeIntensity() { return shakeIntensity; }
    public static float getShakeTime() { return shakeTime; }
    public static List<ShockwaveRing> getShockwaves() { return shockwaves; }
}
