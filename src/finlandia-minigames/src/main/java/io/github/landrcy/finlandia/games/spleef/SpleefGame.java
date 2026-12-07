package io.github.landrcy.finlandia.games.spleef;

import io.github.landrcy.finlandia.FinlandiaMod;
import io.github.landrcy.finlandia.bedwars.BedWarsShopCatalog;
import io.github.landrcy.finlandia.core.FinlandiaWorlds;
import io.github.landrcy.finlandia.core.PlayerStateStore;
import io.github.landrcy.finlandia.core.SoundHelper;
import io.github.landrcy.finlandia.games.FinlandiaGame;
import io.github.landrcy.finlandia.hub.HubItems;
import io.github.landrcy.finlandia.network.ServerHudSyncPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * <b>Spleef</b> — Classic 3-layer circular Snow Spleef over the pure void with Efficiency V Shovels
 * and snow-breaking Snowballs!
 */
public final class SpleefGame implements FinlandiaGame {

    private static final int RADIUS = 12;
    private static final int LAYERS = 3;
    private static final int SPACING = 7;

    private final PlayerStateStore playerStates;
    private final Set<UUID> participants = new LinkedHashSet<>();
    private final Set<UUID> alive = new LinkedHashSet<>();

    private boolean active = false;
    private boolean ending = false;
    private int endingSeconds = 0;
    private int elapsedSeconds = 0;
    private long tickCount = 0L;

    public SpleefGame(PlayerStateStore playerStates) {
        this.playerStates = playerStates;
    }

    @Override
    public String id() {
        return "spleef";
    }

    @Override
    public String displayName() {
        return "Spleef Arena";
    }

    @Override
    public String shortDescription() {
        return "Classic 3-layer void snow spleef with Shovels & Snowballs!";
    }

    @Override
    public List<String> menuLore() {
        return List.of(
                "3 floating Snow rings suspended over pure Void",
                "Efficiency V Diamond Shovel + snow-breaking Snowballs",
                "Dig under opponents — last player standing wins!"
        );
    }

    @Override
    public Item menuIcon() {
        return Items.DIAMOND_SHOVEL;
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
            player.sendSystemMessage(Component.literal("Spleef is already running!").withStyle(ChatFormatting.RED));
            return false;
        }
        ServerLevel level = FinlandiaWorlds.getVoidLevel(server);
        buildLayers(level);

        playerStates.captureIfAbsent(player);
        playerStates.prepareClean(player, GameType.ADVENTURE);
        BlockPos c = FinlandiaWorlds.SPLEEF_CENTER;
        player.teleportTo(level, c.getX() + 0.5, c.getY() + 1.0, c.getZ() + 0.5, Set.of(), 0.0f, 0.0f, true);

        participants.add(player.getUUID());
        HubItems.giveWaitingLobbyHotbar(player, "Spleef", null);
        SoundHelper.play(player, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f, 1.2f);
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
            checkWin(server);
        }
    }

    @Override
    public boolean startFromLobby(ServerPlayer starter, MinecraftServer server) {
        if (active || participants.isEmpty()) {
            return false;
        }
        ServerLevel level = FinlandiaWorlds.getVoidLevel(server);
        buildLayers(level);

        active = true;
        ending = false;
        elapsedSeconds = 0;
        alive.clear();
        alive.addAll(participants);

        BlockPos c = FinlandiaWorlds.SPLEEF_CENTER;
        for (ServerPlayer p : getOnline(server)) {
            playerStates.prepareClean(p, GameType.SURVIVAL);
            p.teleportTo(level, c.getX() + 0.5, c.getY() + 1.0, c.getZ() + 0.5, Set.of(), 0.0f, 0.0f, true);
            ItemStack shovel = new ItemStack(Items.DIAMOND_SHOVEL);
            shovel.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
            BedWarsShopCatalog.tryEnchant(p, shovel, Enchantments.EFFICIENCY, 5);
            p.getInventory().setItem(0, shovel);
            p.getInventory().setItem(1, new ItemStack(Items.SNOWBALL, 8));
            SoundHelper.sendTitle(
                    p,
                    Component.literal("SPLEEF!").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    Component.literal("Dig out the snow under your rivals!").withStyle(ChatFormatting.WHITE),
                    5, 40, 10
            );
            SoundHelper.play(p, SoundEvents.PLAYER_LEVELUP, 0.9f, 1.2f);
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
        if (ending) {
            if (tickCount % 20L == 0L) {
                endingSeconds--;
                if (endingSeconds <= 0) {
                    resetGame(server);
                }
            }
            return;
        }
        if (tickCount % 20L == 0L) {
            elapsedSeconds++;
            if (elapsedSeconds % 5 == 0) {
                for (ServerPlayer p : getOnline(server)) {
                    if (alive.contains(p.getUUID())) {
                        p.getInventory().add(new ItemStack(Items.SNOWBALL, 2));
                    }
                }
            }
        }

        BlockPos c = FinlandiaWorlds.SPLEEF_CENTER;
        int voidY = c.getY() - (LAYERS * SPACING) - 4;
        for (ServerPlayer p : getOnline(server)) {
            p.getFoodData().setFoodLevel(20);
            if (alive.contains(p.getUUID()) && p.getY() < voidY) {
                alive.remove(p.getUUID());
                playerStates.prepareClean(p, GameType.SPECTATOR);
                p.teleportTo(FinlandiaWorlds.getVoidLevel(server), c.getX() + 0.5, c.getY() + 8.0, c.getZ() + 0.5,
                        Set.of(), 0.0f, 35.0f, true);
                SoundHelper.play(p, SoundEvents.VILLAGER_NO, 0.8f, 0.9f);
                checkWin(server);
            }
        }
    }

    @Override
    public InteractionResult onUseItem(ServerPlayer player, InteractionHand hand) {
        if (!active || !alive.contains(player.getUUID())) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        if (!held.is(Items.SNOWBALL)) {
            return InteractionResult.PASS;
        }
        held.shrink(1);
        ServerLevel level = FinlandiaWorlds.getVoidLevel(player.level().getServer());
        Snowball ball = new Snowball(level, player, new ItemStack(Items.SNOWBALL)) {
            @Override
            protected void onHit(HitResult hitResult) {
                if (!this.level().isClientSide() && hitResult instanceof BlockHitResult bhr) {
                    BlockPos bp = bhr.getBlockPos();
                    if (this.level().getBlockState(bp).is(Blocks.SNOW_BLOCK)) {
                        this.level().setBlock(bp, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
                super.onHit(hitResult);
            }
        };
        ball.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, 1.5f, 1.0f);
        level.addFreshEntity(ball);
        SoundHelper.play(player, SoundEvents.SNOWBALL_THROW, 0.8f, 1.0f);
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean onBeforeBlockBreak(ServerPlayer player, BlockPos pos) {
        if (!active || !alive.contains(player.getUUID())) {
            return false;
        }
        ServerLevel level = FinlandiaWorlds.getVoidLevel(player.level().getServer());
        if (level.getBlockState(pos).is(Blocks.SNOW_BLOCK)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            return false; // Instant clean break without snow item spam
        }
        return false;
    }

    @Override
    public boolean onAllowDamage(ServerPlayer victim, DamageSource source, float amount) {
        return false;
    }

    @Override
    public ServerHudSyncPayload buildHudPayload(ServerPlayer viewer, int totalOnline) {
        List<String> lines = new ArrayList<>();
        if (!active) {
            lines.add("§aRight-click ★ Start Star!");
            return ServerHudSyncPayload.minigame(FinlandiaMod.SERVER_NAME, FinlandiaMod.getModVersion(),
                    totalOnline, "SPLEEF", "Waiting (" + participants.size() + ")", lines);
        }
        lines.add("§7Alive: §a" + alive.size() + "§8/§f" + participants.size());
        lines.add("§7Time: §b" + String.format("%d:%02d", elapsedSeconds / 60, elapsedSeconds % 60));
        return ServerHudSyncPayload.minigame(FinlandiaMod.SERVER_NAME, FinlandiaMod.getModVersion(),
                totalOnline, "SPLEEF", "DIG!", lines);
    }

    private void checkWin(MinecraftServer server) {
        if (ending) {
            return;
        }
        if (participants.size() >= 2 && alive.size() == 1) {
            ServerPlayer winner = server.getPlayerList().getPlayer(alive.iterator().next());
            ending = true;
            endingSeconds = 5;
            SoundHelper.sendTitleAll(
                    getOnline(server),
                    Component.literal("VICTORY!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.literal((winner != null ? winner.getName().getString() : "Winner") + " wins Spleef!").withStyle(ChatFormatting.AQUA),
                    5, 70, 15
            );
            SoundHelper.playAll(getOnline(server), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 1.0f);
        } else if (alive.isEmpty()) {
            resetGame(server);
        }
    }

    private void buildLayers(ServerLevel level) {
        BlockPos c = FinlandiaWorlds.SPLEEF_CENTER;
        for (int layer = 0; layer < LAYERS; layer++) {
            int y = c.getY() - layer * SPACING;
            for (int dx = -RADIUS; dx <= RADIUS; dx++) {
                for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > RADIUS + 0.3) {
                        continue;
                    }
                    Block b = d > RADIUS - 1.1 ? Blocks.STONE_BRICKS : Blocks.SNOW_BLOCK;
                    level.setBlock(new BlockPos(c.getX() + dx, y, c.getZ() + dz), b.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private void resetGame(MinecraftServer server) {
        buildLayers(FinlandiaWorlds.getVoidLevel(server));
        for (ServerPlayer p : getOnline(server)) {
            playerStates.restore(p, server);
        }
        participants.clear();
        alive.clear();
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
}
