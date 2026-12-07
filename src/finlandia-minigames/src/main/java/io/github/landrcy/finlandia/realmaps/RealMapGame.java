package io.github.landrcy.finlandia.realmaps;

import io.github.landrcy.finlandia.FinlandiaMod;
import io.github.landrcy.finlandia.core.PlayerStateStore;
import io.github.landrcy.finlandia.core.SoundHelper;
import io.github.landrcy.finlandia.games.FinlandiaGame;
import io.github.landrcy.finlandia.network.ServerHudSyncPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * {@link FinlandiaGame} host for an authentic, community-created Minecraft minigame map
 * running natively inside its own isolated custom dimension ({@link RealMapSpec#dimension()}).
 *
 * <p>All gameplay mechanics, command blocks, shops, datapacks, structures, and custom items
 * run 100% natively inside the imported real map. When zero players are in the dimension,
 * its tick function pauses completely so it has zero impact on Hub or Bed Wars.</p>
 */
public final class RealMapGame implements FinlandiaGame {

    private final RealMapSpec spec;
    private final PlayerStateStore sharedStates;
    private final Set<UUID> participants = new LinkedHashSet<>();

    public RealMapGame(RealMapSpec spec, PlayerStateStore sharedStates) {
        this.spec = spec;
        this.sharedStates = sharedStates;
    }

    public RealMapSpec spec() {
        return spec;
    }

    @Override
    public String id() {
        return spec.id();
    }

    @Override
    public String displayName() {
        return spec.displayName();
    }

    @Override
    public String shortDescription() {
        return spec.shortDescription();
    }

    @Override
    public List<String> menuLore() {
        return spec.menuLore();
    }

    @Override
    public Item menuIcon() {
        return spec.menuIcon();
    }

    @Override
    public boolean join(ServerPlayer player, MinecraftServer server) {
        ServerLevel targetLevel = server.getLevel(spec.dimension());
        if (targetLevel == null) {
            player.sendSystemMessage(Component.literal("Dimension " + spec.dimension().identifier()
                    + " is not available in this world save. Create a new world to play real imported maps!")
                    .withStyle(ChatFormatting.RED));
            return false;
        }

        sharedStates.captureIfAbsent(player);
        participants.add(player.getUUID());

        // Clear player cleanly and tag them for this map's dimension-scoped datapack & command blocks
        player.getInventory().clearContent();
        player.removeAllEffects();
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.setExperienceLevels(0);
        player.setExperiencePoints(0);
        player.setGameMode(spec.defaultGameMode());
        player.addTag(spec.playerTag());

        Vec3 sp = spec.spawnPos();
        player.teleportTo(targetLevel, sp.x, sp.y, sp.z, Set.of(), spec.spawnYaw(), spec.spawnPitch(), true);

        // Run the real map's own join function if present (e.g. mw:event/player_joined, general:join_game, island_fall:intro)
        if (spec.joinFunction() != null) {
            server.getFunctions().get(spec.joinFunction()).ifPresent(fn -> {
                CommandSourceStack src = server.getFunctions().getGameLoopSender()
                        .withLevel(targetLevel)
                        .withEntity(player)
                        .withPosition(sp);
                server.getFunctions().execute(fn, src);
            });
        }

        SoundHelper.play(player, SoundEvents.ENDERMAN_TELEPORT, 0.85f, 1.15f);
        player.sendSystemMessage(Component.literal("Warped to authentic map ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(spec.displayName()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.literal(" (" + spec.authorBadge() + ")! Use ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal("/hub").withStyle(ChatFormatting.AQUA))
                .append(Component.literal(" or ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal("/menu").withStyle(ChatFormatting.AQUA))
                .append(Component.literal(" anytime to return.").withStyle(ChatFormatting.GRAY)));
        return true;
    }

    @Override
    public void leave(ServerPlayer player, MinecraftServer server, boolean silent) {
        participants.remove(player.getUUID());
        player.removeTag(spec.playerTag());
        server.getScoreboard().removePlayerFromTeam(player.getScoreboardName());
        player.removeAllEffects();
        server.getCustomBossEvents().getEvents().forEach(bossbar -> bossbar.removePlayer(player));
        resetAttribute(player, net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, 20.0);
        resetAttribute(player, net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.1);
        resetAttribute(player, net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY, 0.08);
        resetAttribute(player, net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH, 0.42);
        resetAttribute(player, net.minecraft.world.entity.ai.attributes.Attributes.SCALE, 1.0);
        sharedStates.restore(player, server);
        if (!silent) {
            player.sendSystemMessage(Component.literal("Left " + spec.displayName() + ".")
                    .withStyle(ChatFormatting.YELLOW));
        }
    }

    private static void resetAttribute(
            ServerPlayer player,
            net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr,
            double defaultValue
    ) {
        var inst = player.getAttribute(attr);
        if (inst != null) {
            inst.removeModifiers();
            inst.setBaseValue(defaultValue);
        }
    }

    @Override
    public boolean startFromLobby(ServerPlayer starter, MinecraftServer server) {
        starter.sendSystemMessage(Component.literal("Use the in-map lobby buttons/NPCs inside "
                + spec.displayName() + " to start the match!").withStyle(ChatFormatting.YELLOW));
        return true;
    }

    @Override
    public void openLobbyConfig(ServerPlayer player) {
        player.sendSystemMessage(Component.literal("Configure match settings directly inside "
                + spec.displayName() + "'s authentic map lobby!").withStyle(ChatFormatting.AQUA));
    }

    @Override
    public void tick(MinecraftServer server) {
        if (participants.isEmpty()) {
            return;
        }
        ServerLevel level = server.getLevel(spec.dimension());
        if (level == null) {
            participants.clear();
            return;
        }

        // Remove disconnected players or players who manually left the dimension
        participants.removeIf(uuid -> {
            ServerPlayer sp = server.getPlayerList().getPlayer(uuid);
            if (sp == null) {
                return true;
            }
            if (sp.level() != level) {
                sp.removeTag(spec.playerTag());
                return true;
            }
            sp.addTag(spec.playerTag());
            return false;
        });

        // Tick the real map's native datapack function ONLY while players are present in this dimension
        if (!participants.isEmpty() && spec.tickFunction() != null) {
            server.getFunctions().get(spec.tickFunction()).ifPresent(fn -> {
                CommandSourceStack src = server.getFunctions().getGameLoopSender()
                        .withLevel(level)
                        .withPosition(spec.spawnPos());
                server.getFunctions().execute(fn, src);
            });
        }
    }

    @Override
    public void forceStop(MinecraftServer server) {
        for (UUID uuid : List.copyOf(participants)) {
            ServerPlayer sp = server.getPlayerList().getPlayer(uuid);
            if (sp != null) {
                leave(sp, server, true);
            }
        }
        participants.clear();
    }

    @Override
    public boolean isParticipant(UUID playerId) {
        return participants.contains(playerId);
    }

    @Override
    public int getParticipantCount() {
        return participants.size();
    }

    @Override
    public boolean isActive() {
        return !participants.isEmpty();
    }

    @Override
    public String getStatusBadge() {
        return participants.isEmpty() ? "REAL MAP READY" : "IN MAP (" + participants.size() + ")";
    }

    @Override
    public ServerHudSyncPayload buildHudPayload(ServerPlayer player, int totalOnline) {
        return new ServerHudSyncPayload(
                FinlandiaMod.SERVER_NAME,
                FinlandiaMod.getModVersion(),
                totalOnline,
                spec.displayName(),
                spec.authorBadge(),
                "Use /hub or /menu to leave",
                0,
                0,
                0,
                0,
                List.of(),
                List.of(
                        "Map: " + spec.displayName(),
                        "In Map: " + participants.size() + " player" + (participants.size() == 1 ? "" : "s"),
                        "Type: Authentic Map (26.3)"
                )
        );
    }

    // --- Pass all gameplay hooks natively to the authentic map ---

    @Override
    public InteractionResult onUseItem(ServerPlayer player, InteractionHand hand) {
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult onUseEntity(ServerPlayer player, Entity target) {
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult onAttackEntity(ServerPlayer player, Entity target) {
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult onUseBlock(ServerPlayer player, InteractionHand hand, BlockHitResult hit) {
        return InteractionResult.PASS;
    }

    @Override
    public boolean onBeforeBlockBreak(ServerPlayer player, BlockPos pos) {
        return true;
    }

    @Override
    public boolean onAllowDamage(ServerPlayer victim, DamageSource source, float amount) {
        return true;
    }
}
