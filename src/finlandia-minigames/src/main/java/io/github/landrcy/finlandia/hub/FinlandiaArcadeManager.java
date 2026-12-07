package io.github.landrcy.finlandia.hub;

import io.github.landrcy.finlandia.FinlandiaMod;
import io.github.landrcy.finlandia.bedwars.BedWarsArcadeAdapter;
import io.github.landrcy.finlandia.bedwars.BedWarsManager;
import io.github.landrcy.finlandia.core.FinlandiaWorlds;
import io.github.landrcy.finlandia.core.PlayerStateStore;
import io.github.landrcy.finlandia.core.SoundHelper;
import io.github.landrcy.finlandia.games.FinlandiaGame;
import io.github.landrcy.finlandia.network.ServerHudSyncPayload;
import io.github.landrcy.finlandia.realmaps.RealMapGame;
import io.github.landrcy.finlandia.realmaps.RealMapSpec;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Master controller for the • finlandia • Void Hub, Nether Star Game Selector,
 * custom Void Bed Wars, and the 4 authentic imported Realms/Community minigame maps.
 */
public final class FinlandiaArcadeManager {

    private final PlayerStateStore sharedStates = new PlayerStateStore();
    private final BedWarsManager bedWarsManager = new BedWarsManager();
    private final Map<String, FinlandiaGame> games = new LinkedHashMap<>();
    private final Map<UUID, FinlandiaGame> playerGames = new LinkedHashMap<>();
    private long serverTick = 0L;

    public FinlandiaArcadeManager() {
        registerGame(new BedWarsArcadeAdapter(bedWarsManager));
        for (RealMapSpec spec : RealMapSpec.ALL) {
            registerGame(new RealMapGame(spec, sharedStates));
        }
    }

    private void registerGame(FinlandiaGame game) {
        games.put(game.id().toLowerCase(Locale.ROOT), game);
    }

    public BedWarsManager getBedWarsManager() {
        return bedWarsManager;
    }

    public List<FinlandiaGame> getGames() {
        return Collections.unmodifiableList(new ArrayList<>(games.values()));
    }

    public Optional<FinlandiaGame> getGame(String id) {
        if (id == null) {
            return Optional.empty();
        }
        String key = id.trim().toLowerCase(Locale.ROOT);
        if ("tntfall".equals(key)) {
            key = "islandfall";
        }
        return Optional.ofNullable(games.get(key));
    }

    public Set<String> getGameIds() {
        return Collections.unmodifiableSet(games.keySet());
    }

    // --- Hub & Joining ---

    public void onPlayerConnect(ServerPlayer player, MinecraftServer server) {
        ensurePlayerHasMenuStar(player);
        syncHudToAll(server);
        player.sendSystemMessage(Component.literal("Welcome to ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal("• " + FinlandiaMod.SERVER_NAME + " •").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.literal(" v" + FinlandiaMod.getModVersion() + "! Right-click your ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal("★ Game Selector").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
                .append(Component.literal(" star or use ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal("/hub").withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(".").withStyle(ChatFormatting.GRAY)));
    }

    public void sendToHub(ServerPlayer player, MinecraftServer server) {
        leaveCurrentGame(player, server, true);
        ServerLevel voidLevel = FinlandiaWorlds.getVoidLevel(server);
        HubBuilder.ensureHubBuilt(voidLevel);

        Vec3 hubSpawn = HubBuilder.getSpawnPos();
        player.setGameMode(GameType.ADVENTURE);
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.teleportTo(voidLevel, hubSpawn.x, hubSpawn.y, hubSpawn.z, Set.of(), 180.0f, 0.0f, true);
        ensurePlayerHasMenuStar(player);

        SoundHelper.sendTitle(
                player,
                Component.literal("• " + FinlandiaMod.SERVER_NAME + " •").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                Component.literal("Right-click the ★ Nether Star to choose a game!").withStyle(ChatFormatting.AQUA),
                5, 45, 10
        );
        SoundHelper.play(player, SoundEvents.ENDERMAN_TELEPORT, 0.8f, 1.2f);
        syncHudToAll(server);
    }

    public boolean joinGame(ServerPlayer player, String gameId, MinecraftServer server) {
        Optional<FinlandiaGame> targetOpt = getGame(gameId);
        if (targetOpt.isEmpty()) {
            player.sendSystemMessage(Component.literal("Unknown minigame: " + gameId).withStyle(ChatFormatting.RED));
            return false;
        }
        // Automatically exit any prior game cleanly before warping into the new one
        leaveCurrentGame(player, server, true);

        FinlandiaGame target = targetOpt.get();
        if (target.join(player, server)) {
            playerGames.put(player.getUUID(), target);
            syncHudToAll(server);
            return true;
        }
        return false;
    }

    public void leaveCurrentGame(ServerPlayer player, MinecraftServer server, boolean silent) {
        FinlandiaGame game = playerGames.remove(player.getUUID());
        if (game != null) {
            game.leave(player, server, silent);
            ensurePlayerHasMenuStar(player);
            syncHudToAll(server);
            return;
        }
        // Also handle players who joined a custom named /bw arena directly
        if (bedWarsManager.leaveArena(player, silent)) {
            ensurePlayerHasMenuStar(player);
            syncHudToAll(server);
        } else if (!silent) {
            player.sendSystemMessage(Component.literal("You are not currently in a minigame.").withStyle(ChatFormatting.GRAY));
        }
    }

    public void ensurePlayerHasMenuStar(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (HubItems.ID_GAME_MENU.equals(HubItems.getItemId(player.getInventory().getItem(i)))) {
                return;
            }
        }
        if (player.getInventory().getItem(4).isEmpty()) {
            player.getInventory().setItem(4, HubItems.createGameMenuStar());
        } else {
            player.getInventory().add(HubItems.createGameMenuStar());
        }
        player.containerMenu.broadcastChanges();
    }

    // --- Server Tick & Live Right-Side HUD Sync ---

    public void tickServer(MinecraftServer server) {
        serverTick++;
        for (FinlandiaGame game : games.values()) {
            game.tick(server);
        }
        // Clean out player mappings after games reset
        playerGames.entrySet().removeIf(e -> !e.getValue().isParticipant(e.getKey()));

        // Keep players standing on the Finlandia Void Hub safe from falling into the void
        ServerLevel voidLevel = server.getLevel(FinlandiaWorlds.VOID_DIMENSION);
        if (voidLevel != null) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (player.level() == voidLevel && !isInAnyGame(player.getUUID())) {
                    player.getFoodData().setFoodLevel(20);
                    if (player.getY() < FinlandiaWorlds.HUB_CENTER.getY() - 18) {
                        Vec3 hubSpawn = HubBuilder.getSpawnPos();
                        player.teleportTo(voidLevel, hubSpawn.x, hubSpawn.y, hubSpawn.z, Set.of(), 180.0f, 0.0f, true);
                    }
                }
            }
        }

        if (serverTick % 20L == 0L) {
            syncHudToAll(server);
        }
    }

    public void syncHudToAll(MinecraftServer server) {
        if (server == null) {
            return;
        }
        int totalOnline = server.getPlayerList().getPlayerCount();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!ServerPlayNetworking.canSend(player, ServerHudSyncPayload.TYPE)) {
                continue;
            }
            FinlandiaGame game = resolveGameFor(player.getUUID());
            ServerHudSyncPayload payload = game != null
                    ? game.buildHudPayload(player, totalOnline)
                    : ServerHudSyncPayload.lobby(FinlandiaMod.SERVER_NAME, FinlandiaMod.getModVersion(), totalOnline);
            ServerPlayNetworking.send(player, payload);
        }
    }

    // --- Event Routing ---

    public InteractionResult onUseItem(ServerPlayer player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        String hubItem = HubItems.getItemId(held);
        MinecraftServer server = player.level().getServer();

        if (!hubItem.isEmpty()) {
            switch (hubItem) {
                case HubItems.ID_GAME_MENU -> {
                    GameSelectorMenu.open(player, this);
                    SoundHelper.play(player, SoundEvents.UI_BUTTON_CLICK, 0.8f, 1.3f);
                    return InteractionResult.SUCCESS;
                }
                case HubItems.ID_START_GAME -> {
                    FinlandiaGame game = resolveGameFor(player.getUUID());
                    if (game != null && game.startFromLobby(player, server)) {
                        syncHudToAll(server);
                    } else {
                        player.sendSystemMessage(Component.literal("Match is already running!")
                                .withStyle(ChatFormatting.YELLOW));
                    }
                    return InteractionResult.SUCCESS;
                }
                case HubItems.ID_MAP_SIZE -> {
                    FinlandiaGame game = resolveGameFor(player.getUUID());
                    if (game != null) {
                        game.openMapSizeMenu(player, server);
                        SoundHelper.play(player, SoundEvents.UI_BUTTON_CLICK, 0.8f, 1.25f);
                    }
                    return InteractionResult.SUCCESS;
                }
                case HubItems.ID_GAME_CONFIG -> {
                    FinlandiaGame game = resolveGameFor(player.getUUID());
                    if (game != null) {
                        game.openLobbyConfig(player);
                        syncHudToAll(server);
                    }
                    return InteractionResult.SUCCESS;
                }
                case HubItems.ID_RETURN_HUB -> {
                    sendToHub(player, server);
                    return InteractionResult.SUCCESS;
                }
                default -> {}
            }
        }

        FinlandiaGame game = resolveGameFor(player.getUUID());
        return game != null ? game.onUseItem(player, hand) : InteractionResult.PASS;
    }

    public InteractionResult onUseEntity(ServerPlayer player, Entity target) {
        FinlandiaGame game = resolveGameFor(player.getUUID());
        if (game != null) {
            return game.onUseEntity(player, target);
        }
        return bedWarsManager.onUseEntity(player, target);
    }

    public InteractionResult onAttackEntity(ServerPlayer player, Entity target) {
        FinlandiaGame game = resolveGameFor(player.getUUID());
        if (game != null) {
            return game.onAttackEntity(player, target);
        }
        return bedWarsManager.onAttackEntity(player, target);
    }

    public InteractionResult onUseBlock(ServerPlayer player, InteractionHand hand, BlockHitResult hit) {
        String hubItem = HubItems.getItemId(player.getItemInHand(hand));
        if (!hubItem.isEmpty()) {
            return onUseItem(player, hand);
        }
        FinlandiaGame game = resolveGameFor(player.getUUID());
        if (game != null) {
            return game.onUseBlock(player, hand, hit);
        }
        if (isInVoidHub(player)) {
            return InteractionResult.FAIL;
        }
        return InteractionResult.PASS;
    }

    public boolean onBeforeBlockBreak(ServerPlayer player, BlockPos pos) {
        FinlandiaGame game = resolveGameFor(player.getUUID());
        if (game != null) {
            return game.onBeforeBlockBreak(player, pos);
        }
        return !isInVoidHub(player);
    }

    public boolean onAllowDamage(ServerPlayer victim, DamageSource source, float amount) {
        FinlandiaGame game = resolveGameFor(victim.getUUID());
        if (game != null) {
            return game.onAllowDamage(victim, source, amount);
        }
        return !isInVoidHub(victim);
    }

    public boolean onAllowDeath(ServerPlayer victim, DamageSource source, float damageAmount) {
        FinlandiaGame game = resolveGameFor(victim.getUUID());
        if (game != null) {
            return game.onAllowDeath(victim, source, damageAmount);
        }
        return true;
    }

    public void onAfterRespawn(ServerPlayer oldPlayer, ServerPlayer newPlayer, boolean alive, MinecraftServer server) {
        FinlandiaGame game = resolveGameFor(newPlayer.getUUID());
        if (game != null) {
            game.onAfterRespawn(oldPlayer, newPlayer, alive, server);
        }
        syncHudToAll(server);
    }

    public void onLivingDeath(LivingEntity entity, DamageSource source, MinecraftServer server) {
        for (FinlandiaGame game : games.values()) {
            if (game.isActive()) {
                game.onLivingDeath(entity, source, server);
            }
        }
    }

    public void shutdownAll(MinecraftServer server) {
        for (FinlandiaGame game : games.values()) {
            game.forceStop(server);
        }
        bedWarsManager.shutdownAll();
        playerGames.clear();
        HubBuilder.markNeedsRebuild();
    }

    private FinlandiaGame resolveGameFor(UUID playerId) {
        FinlandiaGame tracked = playerGames.get(playerId);
        if (tracked != null && tracked.isParticipant(playerId)) {
            return tracked;
        }
        if (bedWarsManager.getPlayerSession(playerId).isPresent()) {
            return games.get("bedwars");
        }
        return null;
    }

    private boolean isInAnyGame(UUID playerId) {
        return resolveGameFor(playerId) != null;
    }

    private boolean isInVoidHub(ServerPlayer player) {
        return player.level().dimension().equals(FinlandiaWorlds.VOID_DIMENSION)
                && !isInAnyGame(player.getUUID());
    }
}
