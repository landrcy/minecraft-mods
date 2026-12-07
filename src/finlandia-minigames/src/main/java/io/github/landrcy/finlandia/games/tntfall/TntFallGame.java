package io.github.landrcy.finlandia.games.tntfall;

import io.github.landrcy.finlandia.FinlandiaMod;
import io.github.landrcy.finlandia.core.FinlandiaWorlds;
import io.github.landrcy.finlandia.core.PlayerStateStore;
import io.github.landrcy.finlandia.core.SoundHelper;
import io.github.landrcy.finlandia.games.FinlandiaGame;
import io.github.landrcy.finlandia.hub.HubItems;
import io.github.landrcy.finlandia.network.ServerHudSyncPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * <b>TNT Fall</b> — Void 4-layer crumbling TNT floors + escalating waves of raining TNT from the sky,
 * plus Double-Jump Feathers for mid-air clutches!
 */
public final class TntFallGame implements FinlandiaGame {

    private static final int LAYERS = 4;
    private static final int LAYER_SPACING = 8;
    private static final int RADIUS = 13;

    private final PlayerStateStore playerStates;
    private final Set<UUID> participants = new LinkedHashSet<>();
    private final Set<UUID> alive = new LinkedHashSet<>();
    private final Map<BlockPos, Integer> crumblingBlocks = new HashMap<>();
    private final List<UUID> fallingTnts = new ArrayList<>();

    private boolean active = false;
    private boolean ending = false;
    private int endingSeconds = 0;
    private int elapsedSeconds = 0;
    private long tickCount = 0L;

    public TntFallGame(PlayerStateStore playerStates) {
        this.playerStates = playerStates;
    }

    @Override
    public String id() {
        return "tntfall";
    }

    @Override
    public String displayName() {
        return "TNT Fall";
    }

    @Override
    public String shortDescription() {
        return "Crumbling floors + raining TNT waves over the void!";
    }

    @Override
    public List<String> menuLore() {
        return List.of(
                "4 stacked crumbling layers suspended in pure Void",
                "Escalating waves of falling TNT rain from the sky!",
                "Includes 3 Double-Jump Feathers for mid-air clutches"
        );
    }

    @Override
    public Item menuIcon() {
        return Items.TNT;
    }

    @Override
    public int getParticipantCount() {
        return participants.size();
    }

    @Override
    public String getStatusBadge() {
        return active ? "ACTIVE" : "READY";
    }

    @Override
    public boolean isParticipant(UUID uuid) {
        return participants.contains(uuid);
    }

    @Override
    public boolean isActive() {
        return active;
    }

    @Override
    public boolean join(ServerPlayer player, MinecraftServer server) {
        if (active) {
            player.sendSystemMessage(Component.literal("TNT Fall is already running!").withStyle(ChatFormatting.RED));
            return false;
        }
        ServerLevel level = FinlandiaWorlds.getVoidLevel(server);
        buildTower(level);

        playerStates.captureIfAbsent(player);
        playerStates.prepareClean(player, GameType.ADVENTURE);
        BlockPos c = FinlandiaWorlds.TNT_FALL_CENTER;
        player.teleportTo(level, c.getX() + 0.5, c.getY() + 1.0, c.getZ() + 0.5, Set.of(), 0.0f, 0.0f, true);

        participants.add(player.getUUID());
        HubItems.giveWaitingLobbyHotbar(player, "TNT Fall", null);
        SoundHelper.play(player, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f, 1.2f);
        player.sendSystemMessage(Component.literal("Joined TNT Fall! Right-click the ")
                .withStyle(ChatFormatting.GOLD)
                .append(Component.literal("★ Start TNT Fall").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD))
                .append(Component.literal(" star when ready!").withStyle(ChatFormatting.GOLD)));
        return true;
    }

    @Override
    public void leave(ServerPlayer player, MinecraftServer server, boolean silent) {
        if (!participants.remove(player.getUUID())) {
            return;
        }
        alive.remove(player.getUUID());
        playerStates.restore(player, server);
        if (active) {
            checkWinCondition(server);
        }
    }

    @Override
    public boolean startFromLobby(ServerPlayer starter, MinecraftServer server) {
        if (active || participants.isEmpty()) {
            return false;
        }
        ServerLevel level = FinlandiaWorlds.getVoidLevel(server);
        buildTower(level);

        active = true;
        ending = false;
        elapsedSeconds = 0;
        crumblingBlocks.clear();
        fallingTnts.clear();
        alive.clear();
        alive.addAll(participants);

        BlockPos c = FinlandiaWorlds.TNT_FALL_CENTER;
        for (ServerPlayer p : getOnline(server)) {
            playerStates.prepareClean(p, GameType.ADVENTURE);
            p.teleportTo(level, c.getX() + 0.5, c.getY() + 1.0, c.getZ() + 0.5, Set.of(), 0.0f, 0.0f, true);
            ItemStack feather = HubItems.tagged(Items.FEATHER, "double_jump",
                    Component.literal("Double-Jump Feather").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.AQUA).withBold(true)),
                    List.of(Component.literal("Right-click to launch upward!").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY))));
            feather.setCount(3);
            p.getInventory().setItem(0, feather);
            SoundHelper.sendTitle(
                    p,
                    Component.literal("TNT FALL").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                    Component.literal("Keep moving & dodge the falling TNT!").withStyle(ChatFormatting.YELLOW),
                    5, 45, 10
            );
            SoundHelper.play(p, SoundEvents.TNT_PRIMED, 0.9f, 1.0f);
        }
        return true;
    }

    @Override
    public void openLobbyConfig(ServerPlayer player) {}

    @Override
    public void forceStop(MinecraftServer server) {
        resetGame(server);
    }

    @Override
    public void tick(MinecraftServer server) {
        if (!active) {
            return;
        }
        tickCount++;
        ServerLevel level = FinlandiaWorlds.getVoidLevel(server);

        if (ending) {
            if (tickCount % 20L == 0L) {
                endingSeconds--;
                if (endingSeconds <= 0) {
                    resetGame(server);
                }
            }
            return;
        }

        // 1. Mark blocks under running players to crumble (9 ticks = 0.45s delay)
        BlockPos c = FinlandiaWorlds.TNT_FALL_CENTER;
        int bottomVoidY = c.getY() - (LAYERS * LAYER_SPACING) - 4;
        for (ServerPlayer p : getOnline(server)) {
            p.getFoodData().setFoodLevel(20);
            if (!alive.contains(p.getUUID())) {
                continue;
            }
            if (p.getY() < bottomVoidY) {
                eliminate(p, server);
                continue;
            }
            if (elapsedSeconds >= 2 && p.onGround()) {
                BlockPos under = BlockPos.containing(p.getX(), p.getY() - 0.2, p.getZ());
                if (isCrumbleFloor(level.getBlockState(under).getBlock())) {
                    crumblingBlocks.putIfAbsent(under.immutable(), 9);
                }
            }
        }

        // 2. Process crumbling blocks
        Iterator<Map.Entry<BlockPos, Integer>> it = crumblingBlocks.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Integer> entry = it.next();
            int rem = entry.getValue() - 1;
            if (rem <= 0) {
                BlockPos pos = entry.getKey();
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                it.remove();
            } else {
                entry.setValue(rem);
            }
        }

        // 3. Controlled detonation of raining TNT so blasts cleanly carve craters through floors
        Iterator<UUID> tntIt = fallingTnts.iterator();
        while (tntIt.hasNext()) {
            UUID id = tntIt.next();
            Entity ent = level.getEntity(id);
            if (!(ent instanceof PrimedTnt tnt) || !tnt.isAlive()) {
                tntIt.remove();
                continue;
            }
            if (tnt.getFuse() <= 2) {
                Vec3 pos = tnt.position();
                tnt.discard();
                tntIt.remove();
                carveTntCrater(level, BlockPos.containing(pos), server);
            }
        }

        // 4. Raining TNT waves from above (escalates every 15 seconds!)
        if (tickCount % 20L == 0L) {
            elapsedSeconds++;
            int wave = 1 + elapsedSeconds / 15;
            if (elapsedSeconds >= 3 && (elapsedSeconds % Math.max(1, 4 - Math.min(3, wave - 1)) == 0)) {
                int dropCount = Math.min(6, 1 + wave);
                for (int i = 0; i < dropCount; i++) {
                    double angle = level.getRandom().nextDouble() * Math.PI * 2;
                    double rad = level.getRandom().nextDouble() * (RADIUS - 1);
                    double tx = c.getX() + 0.5 + Math.cos(angle) * rad;
                    double tz = c.getZ() + 0.5 + Math.sin(angle) * rad;
                    PrimedTnt tnt = new PrimedTnt(level, tx, c.getY() + 14.0, tz, null);
                    tnt.setFuse(46);
                    tnt.addTag("finlandia_tntfall_entity");
                    level.addFreshEntity(tnt);
                    fallingTnts.add(tnt.getUUID());
                }
            }
            if (participants.size() == 1 && elapsedSeconds >= 120) {
                concludeVictory(server, "Survived 2 full minutes of TNT Fall!");
            }
        }
    }

    @Override
    public InteractionResult onUseItem(ServerPlayer player, InteractionHand hand) {
        if (!active || !alive.contains(player.getUUID())) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        if (!HubItems.getItemId(held).equals("double_jump")) {
            return InteractionResult.PASS;
        }
        held.shrink(1);
        Vec3 look = player.getLookAngle();
        player.setDeltaMovement(look.x * 0.65, 1.05, look.z * 0.65);
        player.needsSync = true;
        SoundHelper.play(player, SoundEvents.BAT_TAKEOFF, 0.9f, 1.3f);
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean onAllowDamage(ServerPlayer victim, DamageSource source, float amount) {
        return false; // No PvP/explosion deaths — void elimination only!
    }

    @Override
    public ServerHudSyncPayload buildHudPayload(ServerPlayer viewer, int totalOnline) {
        List<String> lines = new ArrayList<>();
        if (!active) {
            lines.add("§aRight-click ★ Start Star!");
            lines.add("§74 Crumbling Void Layers");
            return ServerHudSyncPayload.minigame(FinlandiaMod.SERVER_NAME, FinlandiaMod.getModVersion(),
                    totalOnline, "TNT FALL", "Waiting (" + participants.size() + ")", lines);
        }
        int wave = 1 + elapsedSeconds / 15;
        lines.add("§cTNT Wave: §e" + wave);
        lines.add("§7Alive: §a" + alive.size() + "§8/§f" + participants.size());
        lines.add("§7Survived: §b" + String.format("%d:%02d", elapsedSeconds / 60, elapsedSeconds % 60));
        return ServerHudSyncPayload.minigame(FinlandiaMod.SERVER_NAME, FinlandiaMod.getModVersion(),
                totalOnline, "TNT FALL", "RUN!", lines);
    }

    private void carveTntCrater(ServerLevel level, BlockPos center, MinecraftServer server) {
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5,
                1, 0, 0, 0, 0);
        SoundHelper.playAll(getOnline(server), SoundEvents.GENERIC_EXPLODE, 0.5f, 1.1f);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 1; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (dx * dx + dy * dy + dz * dz <= 6) {
                        BlockPos bp = center.offset(dx, dy, dz);
                        Block b = level.getBlockState(bp).getBlock();
                        if (isCrumbleFloor(b) || b == Blocks.TNT) {
                            level.setBlock(bp, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                        }
                    }
                }
            }
        }
    }

    private static boolean isCrumbleFloor(Block block) {
        return block == Blocks.SAND || block == Blocks.RED_SAND || block == Blocks.GRAVEL
                || block == Blocks.SMOOTH_STONE || block == Blocks.STONE_BRICKS;
    }

    private void eliminate(ServerPlayer p, MinecraftServer server) {
        alive.remove(p.getUUID());
        playerStates.prepareClean(p, GameType.SPECTATOR);
        BlockPos c = FinlandiaWorlds.TNT_FALL_CENTER;
        p.teleportTo(FinlandiaWorlds.getVoidLevel(server), c.getX() + 0.5, c.getY() + 8.0, c.getZ() + 0.5,
                Set.of(), 0.0f, 35.0f, true);
        broadcast(server, Component.literal(p.getName().getString()).withStyle(ChatFormatting.RED)
                .append(Component.literal(" fell into the void!").withStyle(ChatFormatting.GRAY)));
        SoundHelper.play(p, SoundEvents.VILLAGER_NO, 0.9f, 0.8f);
        checkWinCondition(server);
    }

    private void checkWinCondition(MinecraftServer server) {
        if (ending) {
            return;
        }
        if (participants.size() >= 2 && alive.size() == 1) {
            ServerPlayer winner = server.getPlayerList().getPlayer(alive.iterator().next());
            concludeVictory(server, (winner != null ? winner.getName().getString() : "Survivor") + " wins TNT Fall!");
        } else if (alive.isEmpty()) {
            concludeVictory(server, "Survived " + elapsedSeconds + " seconds!");
        }
    }

    private void concludeVictory(MinecraftServer server, String summary) {
        ending = true;
        endingSeconds = 5;
        SoundHelper.sendTitleAll(
                getOnline(server),
                Component.literal("TNT FALL OVER!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                Component.literal(summary).withStyle(ChatFormatting.YELLOW),
                5, 70, 15
        );
        SoundHelper.playAll(getOnline(server), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 1.0f);
    }

    private void buildTower(ServerLevel level) {
        BlockPos c = FinlandiaWorlds.TNT_FALL_CENTER;
        Block[] layerTops = {Blocks.SAND, Blocks.GRAVEL, Blocks.RED_SAND, Blocks.SMOOTH_STONE};
        for (int layer = 0; layer < LAYERS; layer++) {
            int y = c.getY() - layer * LAYER_SPACING;
            Block topBlock = layerTops[layer % layerTops.length];
            for (int dx = -RADIUS; dx <= RADIUS; dx++) {
                for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > RADIUS + 0.3) {
                        continue;
                    }
                    BlockPos p = new BlockPos(c.getX() + dx, y, c.getZ() + dz);
                    if (d > RADIUS - 1.1) {
                        level.setBlock(p, Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    } else {
                        level.setBlock(p, topBlock.defaultBlockState(), Block.UPDATE_CLIENTS);
                        level.setBlock(p.below(), Blocks.TNT.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    private void resetGame(MinecraftServer server) {
        ServerLevel level = FinlandiaWorlds.getVoidLevel(server);
        BlockPos c = FinlandiaWorlds.TNT_FALL_CENTER;
        AABB box = new AABB(c.getX() - 20, c.getY() - 40, c.getZ() - 20, c.getX() + 20, c.getY() + 25, c.getZ() + 20);
        for (Entity e : level.getEntities((Entity) null, box, ent -> ent.entityTags().contains("finlandia_tntfall_entity"))) {
            e.discard();
        }
        buildTower(level);
        for (ServerPlayer p : getOnline(server)) {
            playerStates.restore(p, server);
        }
        participants.clear();
        alive.clear();
        crumblingBlocks.clear();
        fallingTnts.clear();
        active = false;
        ending = false;
    }

    private List<ServerPlayer> getOnline(MinecraftServer server) {
        List<ServerPlayer> list = new ArrayList<>();
        for (UUID id : participants) {
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp != null) {
                list.add(sp);
            }
        }
        return list;
    }

    private void broadcast(MinecraftServer server, Component msg) {
        for (ServerPlayer sp : getOnline(server)) {
            sp.sendSystemMessage(msg);
        }
    }
}
