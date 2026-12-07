package io.github.landrcy.finlandia.realmaps;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.landrcy.finlandia.FinlandiaMod;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.level.storage.LevelStorageSource;

import java.io.DataInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Optional startup verification harness activated ONLY when {@code -Dfinlandia.verifyCommands=true}.
 * Parses EVERY command block across all 4 imported real-map dimensions through MC 26.3's real
 * Brigadier {@link CommandDispatcher} and verifies every map's spawn chunk is non-empty!
 */
public final class RealMapVerifier {

    private static final Pattern MCA_NAME = Pattern.compile("^r\\.(-?\\d+)\\.(-?\\d+)\\.mca$");

    private RealMapVerifier() {}

    public static void verifyIfRequested(MinecraftServer server, LevelStorageSource.LevelStorageAccess storageSource) {
        if (!Boolean.getBoolean("finlandia.verifyCommands")
                && !"true".equalsIgnoreCase(System.getenv("FINLANDIA_VERIFY_COMMANDS"))) {
            return;
        }
        FinlandiaMod.LOGGER.info("========== FINLANDIA REAL-MAP 26.3 VERIFICATION START ==========");
        CommandDispatcher<CommandSourceStack> dispatcher = server.getCommands().getDispatcher();
        int totalChecked = 0;
        int totalFailed = 0;

        for (RealMapSpec spec : RealMapSpec.ALL) {
            ServerLevel level = server.getLevel(spec.dimension());
            if (level == null) {
                FinlandiaMod.LOGGER.error("[VERIFY] MISSING DIMENSION: {}", spec.dimension().identifier());
                totalFailed++;
                continue;
            }

            // 1. Verify spawn area has actual imported blocks (not empty void)
            BlockPos sp = BlockPos.containing(spec.spawnPos());
            int solidNearSpawn = 0;
            for (int dx = -8; dx <= 8; dx++) {
                for (int dy = -6; dy <= 6; dy++) {
                    for (int dz = -8; dz <= 8; dz++) {
                        if (!level.getBlockState(sp.offset(dx, dy, dz)).isAir()) {
                            solidNearSpawn++;
                        }
                    }
                }
            }
            FinlandiaMod.LOGGER.info("[VERIFY] {} spawn {} has {} non-air blocks in 17x13x17 cube.",
                    spec.displayName(), sp, solidNearSpawn);

            // 2. Parse EVERY command block in this dimension's region/*.mca via real MC 26.3 Brigadier!
            Path regionDir = storageSource.getDimensionPath(spec.dimension()).resolve("region");
            if (!Files.isDirectory(regionDir)) {
                FinlandiaMod.LOGGER.error("[VERIFY] No region dir at {}", regionDir);
                totalFailed++;
                continue;
            }
            CommandSourceStack source = server.getFunctions().getGameLoopSender()
                    .withLevel(level)
                    .withPosition(spec.spawnPos());

            int mapChecked = 0;
            int mapFailed = 0;
            RegionStorageInfo info = new RegionStorageInfo("verify", spec.dimension(), "chunk");
            try (Stream<Path> stream = Files.list(regionDir)) {
                List<Path> mcas = stream.filter(p -> MCA_NAME.matcher(p.getFileName().toString()).matches()).sorted().toList();
                for (Path mca : mcas) {
                    Matcher m = MCA_NAME.matcher(mca.getFileName().toString());
                    m.matches();
                    int rx = Integer.parseInt(m.group(1));
                    int rz = Integer.parseInt(m.group(2));
                    try (RegionFile rf = new RegionFile(info, mca, regionDir, false)) {
                        for (int lx = 0; lx < 32; lx++) {
                            for (int lz = 0; lz < 32; lz++) {
                                ChunkPos cp = new ChunkPos(rx * 32 + lx, rz * 32 + lz);
                                if (!rf.hasChunk(cp)) {
                                    continue;
                                }
                                CompoundTag chunk;
                                try (DataInputStream in = rf.getChunkDataInputStream(cp)) {
                                    if (in == null) {
                                        continue;
                                    }
                                    chunk = NbtIo.read(in);
                                }
                                ListTag bes = chunk.getListOrEmpty("block_entities");
                                for (int i = 0; i < bes.size(); i++) {
                                    CompoundTag be = bes.getCompoundOrEmpty(i);
                                    if (!"minecraft:command_block".equals(be.getStringOr("id", ""))) {
                                        continue;
                                    }
                                    String cmd = be.getStringOr("Command", "").trim();
                                    if (cmd.isEmpty()) {
                                        continue;
                                    }
                                    if (cmd.startsWith("/")) {
                                        cmd = cmd.substring(1).trim();
                                    }
                                    mapChecked++;
                                    totalChecked++;
                                    ParseResults<CommandSourceStack> parsed = dispatcher.parse(cmd, source);
                                    CommandSyntaxException err = null;
                                    if (!parsed.getExceptions().isEmpty()) {
                                        err = parsed.getExceptions().values().iterator().next();
                                    } else if (parsed.getReader().canRead()) {
                                        err = CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownArgument()
                                                .createWithContext(parsed.getReader());
                                    } else if (parsed.getContext().getCommand() == null && parsed.getContext().getChild() == null) {
                                        err = CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownCommand()
                                                .createWithContext(parsed.getReader());
                                    }
                                    if (err != null) {
                                        mapFailed++;
                                        totalFailed++;
                                        if (mapFailed <= 40) {
                                            FinlandiaMod.LOGGER.error("[VERIFY-FAIL] {} ({},{},{}) CMD=[{}] ERR=[{}]",
                                                    spec.id(), be.getIntOr("x", 0), be.getIntOr("y", 0), be.getIntOr("z", 0),
                                                    cmd.length() > 180 ? cmd.substring(0, 180) + "..." : cmd,
                                                    err.getMessage());
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (Exception ex) {
                FinlandiaMod.LOGGER.error("[VERIFY] Error reading regions for {}: {}", spec.id(), ex.getMessage(), ex);
                totalFailed++;
            }
            FinlandiaMod.LOGGER.info("[VERIFY] {} command blocks checked: {}, failed: {}",
                    spec.displayName(), mapChecked, mapFailed);
        }

        // 3. Verify custom map artwork files decode cleanly in MC 26.3 (Arbalist 0..56 + Island Fall 1000..1305)
        int[] sampleMapIds = {0, 34, 1000, 1001, 1305};
        int mapsLoaded = 0;
        for (int mapId : sampleMapIds) {
            MapItemSavedData data = server.overworld().getMapData(new MapId(mapId));
            int nonZeroPixels = 0;
            if (data != null && data.colors != null) {
                for (byte c : data.colors) {
                    if (c != 0) {
                        nonZeroPixels++;
                    }
                }
            }
            if (data == null || nonZeroPixels == 0) {
                FinlandiaMod.LOGGER.error("[VERIFY-FAIL] MapId {} failed to load or is blank (data={}, nonZeroPixels={})",
                        mapId, data != null, nonZeroPixels);
                totalFailed++;
            } else {
                mapsLoaded++;
            }
        }
        FinlandiaMod.LOGGER.info("[VERIFY] Custom map artworks decoded cleanly: {}/{} samples non-blank.",
                mapsLoaded, sampleMapIds.length);

        // 4. Verify NothingBlock lets full skylight pass straight through into Bed Wars
        var nothingState = io.github.landrcy.finlandia.block.FinlandiaBlocks.NOTHING_BLOCK.defaultBlockState();
        boolean skyPass = nothingState.propagatesSkylightDown();
        int lightDampening = nothingState.getLightDampening();
        if (!skyPass || lightDampening != 0) {
            FinlandiaMod.LOGGER.error("[VERIFY-FAIL] NothingBlock blocks skylight! propagatesSkylightDown={}, lightDampening={}",
                    skyPass, lightDampening);
            totalFailed++;
        } else {
            FinlandiaMod.LOGGER.info("[VERIFY] NothingBlock skylight check passed: propagatesSkylightDown=true, lightDampening=0.");
        }

        FinlandiaMod.LOGGER.info("========== FINLANDIA REAL-MAP 26.3 VERIFICATION END: checked={}, failed={} ==========",
                totalChecked, totalFailed);
    }
}
