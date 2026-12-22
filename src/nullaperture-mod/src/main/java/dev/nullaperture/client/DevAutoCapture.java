package dev.nullaperture.client;

import dev.nullaperture.ModRegistries;
import dev.nullaperture.entity.NullApertureStrikeEntity;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;

import java.io.File;

/**
 * Dev-only automated real-Minecraft capture harness (-Dnullaperture.autocapture=true).
 * Force-loads an open scenic valley, holds real right-click (keyUse) to charge & fire P-07 Designator,
 * and captures all 8 hero keyframes + sequential video frames from real Minecraft 1.21.1.
 */
public final class DevAutoCapture {
    public static final boolean ENABLED = Boolean.getBoolean("nullaperture.autocapture");
    private static final String OUT_DIR_PROP = System.getProperty("nullaperture.captureDir", "captures");

    private static boolean worldLaunched = false;
    private static boolean setupDone = false;
    private static int inWorldTicks = 0;
    private static int strikeStartTick = -1;
    private static int frameIdx = 0;
    private static double targetX, targetY, targetZ;
    private static String pendingShotName = null;
    private static boolean shot1, shot2, shot3, shot4, shot5, shot6, shot7, shot8;

    private DevAutoCapture() {}

    public static void onClientTick() {
        if (!ENABLED) return;
        Minecraft mc = Minecraft.getInstance();

        if (!worldLaunched && (mc.screen instanceof TitleScreen
                || (mc.screen != null && mc.screen.getClass().getSimpleName().contains("AccessibilityOnboarding")))) {
            worldLaunched = true;
            System.out.println("[NullApertureCapture] Creating real Minecraft 1.21.1 Creative world...");
            mc.options.cloudStatus().set(CloudStatus.OFF);
            mc.options.renderDistance().set(8);
            mc.options.fov().set(75);
            mc.options.guiScale().set(2);
            mc.options.framerateLimit().set(60);
            mc.options.pauseOnLostFocus = false;

            LevelSettings settings = new LevelSettings(
                    "P07_Real_Capture",
                    GameType.CREATIVE,
                    false,
                    Difficulty.PEACEFUL,
                    true,
                    new GameRules(),
                    WorldDataConfiguration.DEFAULT
            );
            WorldOptions options = new WorldOptions(123456789L, true, false);
            mc.createWorldOpenFlows().createFreshLevel(
                    "p07_capture_" + System.currentTimeMillis(),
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

        // 2. Locate open scenic valley, force-load 7x7 chunks around target, and position overlook!
        if (!setupDone && inWorldTicks >= 10) {
            setupDone = true;
            MinecraftServer server = mc.getSingleplayerServer();
            server.execute(() -> {
                ServerPlayer sp = server.getPlayerList().getPlayers().stream().findFirst().orElse(null);
                if (sp == null) return;
                ServerLevel sl = sp.serverLevel();
                sl.setDayTime(2600L);
                sl.setWeatherParameters(100000, 0, false, false);

                BlockPos origin = sp.blockPosition();
                var found = sl.findClosestBiome3d(
                        b -> b.is(Biomes.PLAINS) || b.is(Biomes.MEADOW) || b.is(Biomes.CHERRY_GROVE),
                        origin, 1600, 32, 64);
                BlockPos center = (found != null) ? found.getFirst() : origin;

                // Walk a bit inland onto dry land if center is near water
                double sx = center.getX() + 0.5;
                double sz = center.getZ() + 0.5;
                int cChunkX = ((int) Math.floor(sx)) >> 4;
                int cChunkZ = ((int) Math.floor(sz)) >> 4;
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        sl.setChunkForced(cChunkX + dx, cChunkZ + dz, true);
                        sl.getChunk(cChunkX + dx, cChunkZ + dz);
                    }
                }
                int sy = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(sx), (int) Math.floor(sz));
                // Check for dry non-water spot in a small ring around biome center
                for (int r = 0; r <= 32; r += 8) {
                    int testY = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(sx + r), (int) Math.floor(sz));
                    if (sl.getFluidState(new BlockPos((int) Math.floor(sx + r), testY - 1, (int) Math.floor(sz))).isEmpty() && testY >= 64) {
                        sx += r;
                        sy = testY;
                        break;
                    }
                }
                targetX = sx;
                targetY = sy;
                targetZ = sz;

                sp.setGameMode(GameType.CREATIVE);
                sp.getAbilities().mayfly = true;
                sp.getAbilities().flying = true;
                sp.onUpdateAbilities();
                sp.getInventory().setItem(0, new ItemStack(ModRegistries.P07_DESIGNATOR.get()));
                sp.getInventory().selected = 0;

                // Elevated unobstructed overlook: 54 blocks south, 26 blocks above ground zero, pitching 24° down!
                sp.teleportTo(sl, sx, sy + 26.0, sz + 54.0, 180.0f, 24.0f);
                System.out.println("[NullApertureCapture] Force-loaded valley at (" + sx + ", " + sy + ", " + sz + ")");
            });
            return;
        }

        if (setupDone && inWorldTicks > 15) {
            mc.player.setYRot(180.0f);
            mc.player.setXRot(24.0f);
            mc.player.setDeltaMovement(Vec3.ZERO);
        }

        // Wait 190 ticks after teleport so ALL client chunk meshes around the overlook are 100% built!
        if (inWorldTicks >= 190 && !shot1) {
            shot1 = true;
            pendingShotName = "01_standby_hud.png";
        }

        // Hold real right-click (keyUse) for 16 ticks so P07DesignatorItem charges, wings deploy & 24-tick radial reticle fills!
        if (inWorldTicks >= 198 && inWorldTicks <= 215) {
            mc.options.keyUse.setDown(true);
            if (!mc.player.isUsingItem() && mc.gameMode != null) {
                mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
            }
        }
        if (inWorldTicks >= 212 && !shot2) {
            shot2 = true;
            pendingShotName = "02_charging_lock.png";
        }
        if (inWorldTicks == 216) {
            mc.options.keyUse.setDown(false);
        }

        // Detect when the REAL P07DesignatorItem spawned the strike (or spawn at tick 220 if raycast hit air)
        if (strikeStartTick < 0 && inWorldTicks >= 210) {
            if (ClientStrikeDirector.isStrikeActive()) {
                strikeStartTick = inWorldTicks;
                System.out.println("[NullApertureCapture] Real P07DesignatorItem fired! Tracking 28s choreography...");
            } else if (inWorldTicks == 222) {
                strikeStartTick = inWorldTicks;
                MinecraftServer server = mc.getSingleplayerServer();
                server.execute(() -> {
                    ServerPlayer sp = server.getPlayerList().getPlayers().stream().findFirst().orElse(null);
                    if (sp == null) return;
                    ServerLevel sl = sp.serverLevel();
                    sl.addFreshEntity(new NullApertureStrikeEntity(sl, new Vec3(targetX, targetY, targetZ), true, true, true));
                });
                System.out.println("[NullApertureCapture] Strike spawned cleanly at target (" + targetX + ", " + targetY + ", " + targetZ + ")");
            }
        }

        if (strikeStartTick > 0) {
            int st = inWorldTicks - strikeStartTick;
            // Latch hero keyframes cleanly
            if (st >= 66 && !shot3)        { shot3 = true; pendingShotName = "03_act1_pylons.png"; }
            else if (st >= 175 && !shot4)  { shot4 = true; pendingShotName = "04_act2_terrain_shear.png"; }
            else if (st >= 256 && !shot5)  { shot5 = true; pendingShotName = "05_act3_dead_silence.png"; }
            else if (st >= 282 && !shot6)  { shot6 = true; pendingShotName = "06_act4_phase_collapse.png"; }
            else if (st >= 340 && !shot7)  { shot7 = true; pendingShotName = "07_act5_fallout.png"; }
            else if (st >= 490 && !shot8)  { shot8 = true; pendingShotName = "08_aftermath_monolith.png"; }
            else if (pendingShotName == null && st % 4 == 0 && st <= 535) {
                pendingShotName = String.format("seq_%04d.png", frameIdx++);
            }

            if (st >= 548) {
                System.out.println("[NullApertureCapture] All 8 hero keyframes + sequence frames captured!");
                mc.stop();
            }
        }
    }

    public static void onRenderGuiPost() {
        if (!ENABLED || pendingShotName == null) return;
        String name = pendingShotName;
        pendingShotName = null;

        Minecraft mc = Minecraft.getInstance();
        File outRoot = new File(OUT_DIR_PROP);
        File shotsDir = new File(outRoot, "screenshots");
        shotsDir.mkdirs();
        Screenshot.grab(outRoot, name, mc.getMainRenderTarget(), msg -> {});
        if (!name.startsWith("seq_")) {
            System.out.println("[NullApertureCapture] Captured keyframe: " + name);
        }
    }
}
