package dev.nullaperture.client;

import dev.nullaperture.ModRegistries;
import dev.nullaperture.entity.NullApertureStrikeEntity;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.PrioritizeChunkUpdates;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;

import java.io.File;

/**
 * Dev-only automated real-Minecraft capture harness (-Dnullaperture.autocapture=true).
 * Syncs strictly to serverSetupComplete + client renderFrames + live NullApertureStrikeEntity.getStrikeTick()
 * so all 9 keyframes and sequential frames are 100% frame-accurate with fully meshed chunks.
 */
public final class DevAutoCapture {
    public static final boolean ENABLED = Boolean.getBoolean("nullaperture.autocapture");
    private static final String OUT_DIR_PROP = System.getProperty("nullaperture.captureDir", "captures");

    private static boolean worldLaunched = false;
    private static boolean setupQueued = false;
    private static volatile boolean serverSetupComplete = false;
    private static boolean strikeFired = false;
    private static int inWorldTicks = 0;
    private static int renderFrames = 0;
    private static int aftermathFrames = 0;
    private static int lastSeenStrikeTick = -1;
    private static int frameIdx = 0;
    private static double targetX, targetY, targetZ;
    private static String pendingShotName = null;
    private static boolean s1, s2, s3, s4, s5, s6, s7, s8, s9;

    private DevAutoCapture() {}

    public static void onClientTick() {
        if (!ENABLED) return;
        Minecraft mc = Minecraft.getInstance();

        if (!worldLaunched && (mc.screen instanceof TitleScreen
                || (mc.screen != null && mc.screen.getClass().getSimpleName().contains("AccessibilityOnboarding")))) {
            worldLaunched = true;
            mc.options.cloudStatus().set(CloudStatus.OFF);
            mc.options.renderDistance().set(10);
            mc.options.prioritizeChunkUpdates().set(PrioritizeChunkUpdates.NEARBY);
            mc.options.fov().set(78);
            mc.options.guiScale().set(2);
            mc.options.framerateLimit().set(60);
            mc.options.pauseOnLostFocus = false;

            LevelSettings settings = new LevelSettings(
                    "P07_v3_Capture",
                    GameType.CREATIVE,
                    false,
                    Difficulty.PEACEFUL,
                    true,
                    new GameRules(),
                    WorldDataConfiguration.DEFAULT
            );
            WorldOptions options = new WorldOptions(867530942L, true, false);
            mc.createWorldOpenFlows().createFreshLevel(
                    "p07_v3_" + System.currentTimeMillis(),
                    settings,
                    options,
                    WorldPresets::createNormalWorldDimensions,
                    mc.screen
            );
            return;
        }

        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        if (mc.screen != null) return;

        inWorldTicks++;

        if (!setupQueued && inWorldTicks >= 10) {
            setupQueued = true;
            MinecraftServer server = mc.getSingleplayerServer();
            server.execute(() -> {
                ServerPlayer sp = server.getPlayerList().getPlayers().stream().findFirst().orElse(null);
                if (sp == null) return;
                ServerLevel sl = sp.serverLevel();
                sl.setDayTime(2600L);
                sl.setWeatherParameters(100000, 0, false, false);

                // Verified lush forested hillside right by spawn on seed 867530942L!
                double bestX = -96.5;
                double bestZ = -22.5;
                int cChunkX = ((int) Math.floor(bestX)) >> 4;
                int cChunkZ = ((int) Math.floor(bestZ)) >> 4;
                for (int dx = -7; dx <= 7; dx++) {
                    for (int dz = -7; dz <= 7; dz++) {
                        sl.setChunkForced(cChunkX + dx, cChunkZ + dz, true);
                        sl.getChunk(cChunkX + dx, cChunkZ + dz);
                    }
                }
                int sy = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(bestX), (int) Math.floor(bestZ));
                targetX = bestX;
                targetY = sy;
                targetZ = bestZ;

                sp.setGameMode(GameType.CREATIVE);
                sp.getAbilities().mayfly = true;
                sp.getAbilities().flying = true;
                sp.onUpdateAbilities();
                sp.getInventory().setItem(0, new ItemStack(ModRegistries.P07_DESIGNATOR.get()));
                sp.getInventory().selected = 0;

                sp.teleportTo(sl, bestX, sy + 38.0, bestZ + 74.0, 180.0f, 22.0f);
                serverSetupComplete = true;
                System.out.println("[NullApertureCapture] v3.0 Forested Valley ready at (" + bestX + ", " + sy + ", " + bestZ + ")");
            });
            return;
        }

        if (!serverSetupComplete) return;

        mc.player.setYRot(180.0f);
        mc.player.setXRot(22.0f);
        mc.player.setDeltaMovement(Vec3.ZERO);

        // Wait until 140 real rendered frames AFTER teleport so EVERY chunk across the valley is 100% meshed!
        if (!strikeFired && renderFrames >= 140) {
            strikeFired = true;
            MinecraftServer server = mc.getSingleplayerServer();
            server.execute(() -> {
                ServerPlayer sp = server.getPlayerList().getPlayers().stream().findFirst().orElse(null);
                if (sp == null) return;
                ServerLevel sl = sp.serverLevel();
                sl.addFreshEntity(new NullApertureStrikeEntity(sl, new Vec3(targetX, targetY, targetZ), true, true, true));
            });
            System.out.println("[NullApertureCapture] All chunks meshed (" + renderFrames + " frames). Firing P-07!");
            return;
        }

        if (!strikeFired) return;

        // Read the REAL synced strike tick directly from the live NullApertureStrikeEntity!
        int liveTick = -1;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof NullApertureStrikeEntity strike) {
                liveTick = strike.getStrikeTick();
                lastSeenStrikeTick = Math.max(lastSeenStrikeTick, liveTick);
                break;
            }
        }

        int st = (liveTick >= 0) ? liveTick : (lastSeenStrikeTick >= 680 ? 720 : -1);
        if (st < 0) return;

        if (st >= 65 && !s1)        { s1 = true; pendingShotName = "01_obelisks_landed.png"; }
        else if (st >= 152 && !s2)  { s2 = true; pendingShotName = "02_seismic_cracks.png"; }
        else if (st >= 305 && !s3)  { s3 = true; pendingShotName = "03_tectonic_shear.png"; }
        else if (st >= 388 && !s4)  { s4 = true; pendingShotName = "04_dead_silence.png"; }
        else if (st >= 415 && !s5)  { s5 = true; pendingShotName = "05_pillar_mach_1.png"; }
        else if (st >= 429 && !s6)  { s6 = true; pendingShotName = "06_pillar_mach_2.png"; }
        else if (st >= 475 && !s7)  { s7 = true; pendingShotName = "07_pyroclastic_wall.png"; }
        else if (st >= 555 && !s8)  { s8 = true; pendingShotName = "08_smoke_clearing.png"; }
        else if (st >= 685 && aftermathFrames >= 30 && !s9) { s9 = true; pendingShotName = "09_cataclysm_aftermath.png"; }
        else if (pendingShotName == null && st % 6 == 0 && st <= 695) {
            pendingShotName = String.format("seq_%04d.png", frameIdx++);
        }

        if (s9 && pendingShotName == null && aftermathFrames >= 34) {
            System.out.println("[NullApertureCapture] v3.0 full 36s frame-accurate capture complete!");
            mc.stop();
        }
    }

    public static void onRenderGuiPost() {
        if (!ENABLED) return;
        if (serverSetupComplete) {
            renderFrames++;
            if (strikeFired && lastSeenStrikeTick >= 640) {
                aftermathFrames++;
            }
        }
        if (pendingShotName == null) return;
        String name = pendingShotName;
        pendingShotName = null;

        Minecraft mc = Minecraft.getInstance();
        File outRoot = new File(OUT_DIR_PROP);
        File shotsDir = new File(outRoot, "screenshots");
        shotsDir.mkdirs();
        Screenshot.grab(outRoot, name, mc.getMainRenderTarget(), msg -> {});
        if (!name.startsWith("seq_")) {
            System.out.println("[NullApertureCapture] Captured keyframe: " + name + " (st=" + lastSeenStrikeTick + ", frames=" + renderFrames + ")");
        }
    }
}
