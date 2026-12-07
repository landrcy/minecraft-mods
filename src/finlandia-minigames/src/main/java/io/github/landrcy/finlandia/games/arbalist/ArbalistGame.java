package io.github.landrcy.finlandia.games.arbalist;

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
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.entity.monster.illager.Vindicator;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * <b>Dungeon of the Arbalist</b> (Realms classic by Command Realm, rebuilt natively for MC 26.3):
 * <ul>
 *     <li>3x3 stone-brick dungeon rooms around a Central Boss Sanctum in the void dimension</li>
 *     <li>Start with a Crossbow, slay dungeon mobs for Gold Coins, purchase locked Iron Bar doors</li>
 *     <li>Upgrade your Crossbow (Quick Charge I-III, Multishot, Piercing IV) &amp; buy Boosters at the Forge Villager</li>
 *     <li>Downed teammates become Ghosts that can be revived by walking close to them</li>
 *     <li>Unlock the Center Boss Sanctum, defeat the Dungeon Boss, and enter the Escape Portal to win!</li>
 * </ul>
 */
public final class ArbalistGame implements FinlandiaGame {

    private static final int ROOM_STRIDE = 12; // 3x3 grid of 11x11 rooms + 1-block walls

    private record DoorDef(String id, int roomA, int roomB, List<BlockPos> barPositions, BlockPos labelPos, int cost) {}

    private static final class PlayerStats {
        int coins = 15;
        int quickCharge = 0; // 0..3
        boolean multishot = false;
        boolean piercing = false;
        int armorTier = 0; // 0=leather, 1=iron, 2=diamond
        int healthBoost = 0; // 0..2
        boolean speedBoost = false;
        boolean ghost = false;
        int kills = 0;
    }

    private final PlayerStateStore playerStates;
    private final Set<UUID> participants = new LinkedHashSet<>();
    private final Map<UUID, PlayerStats> statsMap = new HashMap<>();

    private boolean active = false;
    private boolean ending = false;
    private int endingSeconds = 0;
    private long tickCount = 0L;
    private int elapsedSeconds = 0;

    private final Set<Integer> unlockedRooms = new HashSet<>();
    private final Map<String, DoorDef> doors = new HashMap<>();
    private final Set<String> openedDoors = new HashSet<>();
    private final Map<String, UUID> doorLabels = new HashMap<>();
    private final Set<UUID> managedEntities = new HashSet<>();
    private UUID forgeVillagerUuid;
    private UUID bossUuid;
    private boolean bossSpawned = false;
    private boolean bossDefeated = false;
    private BlockPos escapePortalPos;

    public ArbalistGame(PlayerStateStore playerStates) {
        this.playerStates = playerStates;
    }

    @Override
    public String id() {
        return "arbalist";
    }

    @Override
    public String displayName() {
        return "Dungeon of the Arbalist";
    }

    @Override
    public String shortDescription() {
        return "Realms roguelike crossbow dungeon crawler!";
    }

    @Override
    public List<String> menuLore() {
        return List.of(
                "Co-op PvE (1-16 players)",
                "Buy doors, upgrade Crossbows & Boosters",
                "Revive Ghost allies & slay the Center Boss!"
        );
    }

    @Override
    public Item menuIcon() {
        return Items.CROSSBOW;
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
            player.sendSystemMessage(Component.literal("A Dungeon of the Arbalist run is already in progress!")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        ServerLevel level = FinlandiaWorlds.getVoidLevel(server);
        ensureDungeonBuilt(level);

        playerStates.captureIfAbsent(player);
        playerStates.prepareClean(player, GameType.ADVENTURE);
        Vec3 spawn = getRoomCenter(0); // Bottom-left entry hall (room 0)
        player.teleportTo(level, spawn.x, spawn.y + 1.0, spawn.z, Set.of(), 0.0f, 0.0f, true);

        participants.add(player.getUUID());
        HubItems.giveWaitingLobbyHotbar(player, "Arbalist", null);
        SoundHelper.play(player, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f, 1.2f);
        player.sendSystemMessage(Component.literal("Joined Dungeon of the Arbalist! Right-click the ")
                .withStyle(ChatFormatting.GOLD)
                .append(Component.literal("★ Start Arbalist").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD))
                .append(Component.literal(" star when ready!").withStyle(ChatFormatting.GOLD)));
        return true;
    }

    @Override
    public void leave(ServerPlayer player, MinecraftServer server, boolean silent) {
        if (!participants.remove(player.getUUID())) {
            return;
        }
        statsMap.remove(player.getUUID());
        AttributeInstance maxHp = player.getAttribute(Attributes.MAX_HEALTH);
        if (maxHp != null) {
            maxHp.setBaseValue(20.0);
        }
        playerStates.restore(player, server);
        if (active && participants.isEmpty()) {
            resetGame(server);
        }
    }

    @Override
    public boolean startFromLobby(ServerPlayer starter, MinecraftServer server) {
        if (active || participants.isEmpty()) {
            return false;
        }
        ServerLevel level = FinlandiaWorlds.getVoidLevel(server);
        cleanupEntities(level);
        buildDungeonStructure(level);

        active = true;
        ending = false;
        elapsedSeconds = 0;
        bossSpawned = false;
        bossDefeated = false;
        bossUuid = null;
        unlockedRooms.clear();
        openedDoors.clear();
        unlockedRooms.add(0); // Entry room unlocked

        spawnForgeVillager(level);
        spawnDoorLabels(level);

        statsMap.clear();
        for (ServerPlayer p : getOnline(server)) {
            PlayerStats st = new PlayerStats();
            statsMap.put(p.getUUID(), st);
            playerStates.prepareClean(p, GameType.ADVENTURE);
            Vec3 spawn = getRoomCenter(0);
            p.teleportTo(level, spawn.x, spawn.y + 1.0, spawn.z, Set.of(), 0.0f, 0.0f, true);
            equipArbalistKit(p, st);

            SoundHelper.sendTitle(
                    p,
                    Component.literal("DUNGEON OF THE ARBALIST").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.literal("Slay mobs, buy doors & defeat the Center Boss!").withStyle(ChatFormatting.YELLOW),
                    5, 50, 10
            );
            SoundHelper.play(p, SoundEvents.PLAYER_LEVELUP, 0.9f, 1.0f);
        }

        spawnRoomWave(level, 0, 3);
        return true;
    }

    @Override
    public void openLobbyConfig(ServerPlayer player) {
        player.sendSystemMessage(Component.literal("Tip: Upgrade your crossbow at the Arbalist Forge Villager once the dungeon starts!")
                .withStyle(ChatFormatting.AQUA));
    }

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

        // Keep players fed, replenish arrows if empty, check ghost revives & escape portal
        for (ServerPlayer p : getOnline(server)) {
            p.getFoodData().setFoodLevel(20);
            PlayerStats st = statsMap.get(p.getUUID());
            if (st == null) {
                continue;
            }
            if (st.speedBoost && tickCount % 40L == 0L) {
                p.addEffect(new MobEffectInstance(MobEffects.SPEED, 80, 0, true, false));
            }
            if (!st.ghost && tickCount % 60L == 0L) {
                // Keep arrows stocked so Arbalists never run dry
                int arrows = countItem(p, Items.ARROW);
                if (arrows < 32) {
                    p.getInventory().add(new ItemStack(Items.ARROW, 16));
                }
            }

            // Ghost revive: standing within 2.5 blocks of a ghost teammate revives them!
            if (!st.ghost && tickCount % 10L == 0L) {
                for (ServerPlayer other : getOnline(server)) {
                    PlayerStats otherSt = statsMap.get(other.getUUID());
                    if (otherSt != null && otherSt.ghost && p.position().distanceToSqr(other.position()) <= 2.5 * 2.5) {
                        otherSt.ghost = false;
                        other.setGameMode(GameType.ADVENTURE);
                        other.setHealth(other.getMaxHealth() * 0.7f);
                        other.teleportTo(level, p.getX(), p.getY(), p.getZ(), Set.of(), p.getYRot(), p.getXRot(), true);
                        equipArbalistKit(other, otherSt);
                        broadcast(server, Component.literal(p.getName().getString()).withStyle(ChatFormatting.GREEN)
                                .append(Component.literal(" revived ").withStyle(ChatFormatting.GRAY))
                                .append(Component.literal(other.getName().getString()).withStyle(ChatFormatting.AQUA))
                                .append(Component.literal("!").withStyle(ChatFormatting.GRAY)));
                        SoundHelper.play(other, SoundEvents.TOTEM_USE, 0.7f, 1.3f);
                    }
                }
            }

            // Escape Portal win detection once Boss is defeated!
            if (bossDefeated && !st.ghost && escapePortalPos != null) {
                if (p.blockPosition().distSqr(escapePortalPos) <= 4.0) {
                    concludeVictory(server, p);
                    return;
                }
            }
        }

        // Periodic dungeon spawns every 10 seconds (capped so dungeon never lags)
        if (tickCount % 20L == 0L) {
            elapsedSeconds++;
            if (elapsedSeconds % 10 == 0 && countAliveDungeonMobs(level) < 14) {
                for (int room : unlockedRooms) {
                    if (room != 4) { // Non-boss rooms spawn regular dungeon waves
                        spawnRoomWave(level, room, 2);
                    }
                }
            }
            if (bossDefeated && escapePortalPos != null) {
                level.sendParticles(ParticleTypes.PORTAL,
                        escapePortalPos.getX() + 0.5, escapePortalPos.getY() + 1.0, escapePortalPos.getZ() + 0.5,
                        18, 0.6, 0.8, 0.6, 0.08);
            }
        }
    }

    @Override
    public InteractionResult onUseEntity(ServerPlayer player, Entity target) {
        if (!active || forgeVillagerUuid == null || !target.getUUID().equals(forgeVillagerUuid)) {
            return InteractionResult.PASS;
        }
        PlayerStats st = statsMap.get(player.getUUID());
        if (st == null || st.ghost) {
            return InteractionResult.FAIL;
        }
        ArbalistShopMenu.open(player, this, st);
        SoundHelper.play(player, SoundEvents.UI_BUTTON_CLICK, 0.7f, 1.2f);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult onAttackEntity(ServerPlayer player, Entity target) {
        if (forgeVillagerUuid != null && target.getUUID().equals(forgeVillagerUuid)) {
            return InteractionResult.FAIL;
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult onUseBlock(ServerPlayer player, InteractionHand hand, BlockHitResult hit) {
        if (!active || hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        PlayerStats st = statsMap.get(player.getUUID());
        if (st == null || st.ghost) {
            return InteractionResult.FAIL;
        }

        BlockPos clicked = hit.getBlockPos();
        for (DoorDef door : doors.values()) {
            if (openedDoors.contains(door.id())) {
                continue;
            }
            if (door.barPositions().contains(clicked)) {
                if (st.coins < door.cost()) {
                    player.sendSystemMessage(Component.literal("Locked Door costs " + door.cost()
                            + " Gold Coins! (You have " + st.coins + ")").withStyle(ChatFormatting.RED));
                    SoundHelper.play(player, SoundEvents.VILLAGER_NO, 0.9f, 1.0f);
                    return InteractionResult.FAIL;
                }
                st.coins -= door.cost();
                openDoor(player, door, player.level().getServer());
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean onAllowDamage(ServerPlayer victim, DamageSource source, float amount) {
        if (!active) {
            return false;
        }
        if (source.getEntity() instanceof ServerPlayer) {
            return false; // Co-op PvE: no friendly fire!
        }
        PlayerStats st = statsMap.get(victim.getUUID());
        if (st == null || st.ghost) {
            return false;
        }
        if (amount >= victim.getHealth()) {
            st.ghost = true;
            victim.setGameMode(GameType.SPECTATOR);
            victim.setHealth(victim.getMaxHealth());
            SoundHelper.sendTitle(
                    victim,
                    Component.literal("YOU ARE A GHOST!").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    Component.literal("Stay near a teammate to be revived!").withStyle(ChatFormatting.GRAY),
                    5, 60, 10
            );
            SoundHelper.play(victim, SoundEvents.WITHER_HURT, 0.8f, 0.8f);
            checkAllGhostsDefeat(victim.level().getServer());
            return false;
        }
        return true;
    }

    @Override
    public void onLivingDeath(LivingEntity entity, DamageSource source, MinecraftServer server) {
        if (!active || !managedEntities.contains(entity.getUUID())) {
            return;
        }
        managedEntities.remove(entity.getUUID());

        ServerPlayer killer = source.getEntity() instanceof ServerPlayer sp ? sp : null;
        if (bossUuid != null && entity.getUUID().equals(bossUuid)) {
            bossDefeated = true;
            bossUuid = null;
            ServerLevel level = FinlandiaWorlds.getVoidLevel(server);
            // Light up the Escape Portal in the Boss Sanctum!
            if (escapePortalPos != null) {
                level.setBlock(escapePortalPos.below(), Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(escapePortalPos, Blocks.BEACON.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(escapePortalPos.above(), Blocks.GLASS.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            broadcast(server, Component.literal("BOSS DEFEATED! ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .append(Component.literal("Step onto the glowing Escape Portal Beacon in the Center Room to win!")
                            .withStyle(ChatFormatting.GREEN)));
            SoundHelper.sendTitleAll(
                    getOnline(server),
                    Component.literal("BOSS DEFEATED!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.literal("Enter the Escape Portal in the Center Room!").withStyle(ChatFormatting.AQUA),
                    5, 65, 15
            );
            SoundHelper.playAll(getOnline(server), SoundEvents.ENDER_DRAGON_DEATH, 0.7f, 1.1f);
            return;
        }

        // Standard dungeon mob kill -> reward coins!
        int reward = (entity instanceof Vindicator || entity instanceof Pillager) ? 15 : 10;
        if (killer != null) {
            PlayerStats st = statsMap.get(killer.getUUID());
            if (st != null) {
                st.coins += reward;
                st.kills++;
                SoundHelper.play(killer, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f, 1.6f);
                SoundHelper.sendActionBar(killer, Component.literal("+" + reward + " Gold Coins! (Total: " + st.coins + ")")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            }
        }
    }

    @Override
    public ServerHudSyncPayload buildHudPayload(ServerPlayer viewer, int totalOnline) {
        PlayerStats st = statsMap.get(viewer.getUUID());
        List<String> lines = new ArrayList<>();
        if (!active) {
            lines.add("§aRight-click ★ Start Star!");
            lines.add("§7Co-op Crossbow Dungeon");
            return ServerHudSyncPayload.minigame(FinlandiaMod.SERVER_NAME, FinlandiaMod.getModVersion(),
                    totalOnline, "ARBALIST", "Waiting (" + participants.size() + ")", lines);
        }

        lines.add("§6Coins: §e" + (st != null ? st.coins : 0));
        lines.add("§7Rooms: §b" + unlockedRooms.size() + "§8/§b9");
        if (bossDefeated) {
            lines.add("§a✔ Boss Slain — Escape!");
        } else if (bossSpawned) {
            lines.add("§c⚔ BOSS ACTIVE (Center)");
        } else {
            lines.add("§7Goal: §fUnlock Center Room");
        }
        lines.add("§7Kills: §a" + (st != null ? st.kills : 0));
        if (st != null && st.ghost) {
            lines.add("§bGHOST — Wait for revive!");
        }
        return ServerHudSyncPayload.minigame(FinlandiaMod.SERVER_NAME, FinlandiaMod.getModVersion(),
                totalOnline, "ARBALIST", formatClock(elapsedSeconds), lines);
    }

    // --- Dungeon Generation & Doors ---

    private void openDoor(ServerPlayer opener, DoorDef door, MinecraftServer server) {
        ServerLevel level = FinlandiaWorlds.getVoidLevel(server);
        openedDoors.add(door.id());
        for (BlockPos bp : door.barPositions()) {
            level.setBlock(bp, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        UUID labelId = doorLabels.remove(door.id());
        if (labelId != null) {
            Entity e = level.getEntity(labelId);
            if (e != null) {
                e.discard();
            }
        }

        boolean newlyUnlockedA = unlockedRooms.add(door.roomA());
        boolean newlyUnlockedB = unlockedRooms.add(door.roomB());
        int targetRoom = newlyUnlockedB ? door.roomB() : (newlyUnlockedA ? door.roomA() : door.roomB());

        SoundHelper.playAll(getOnline(server), SoundEvents.IRON_DOOR_OPEN, 1.0f, 0.8f);
        broadcast(server, Component.literal(opener.getName().getString()).withStyle(ChatFormatting.AQUA)
                .append(Component.literal(" unlocked a Dungeon Door! ").withStyle(ChatFormatting.YELLOW))
                .append(Component.literal("(" + unlockedRooms.size() + "/9 rooms)").withStyle(ChatFormatting.GOLD)));

        // Treasure bonus for exploring a new side room
        if ((newlyUnlockedA || newlyUnlockedB) && targetRoom != 4) {
            PlayerStats st = statsMap.get(opener.getUUID());
            if (st != null) {
                st.coins += 12;
                opener.sendSystemMessage(Component.literal("Room Treasure Found: +12 Gold Coins!").withStyle(ChatFormatting.GOLD));
            }
            spawnRoomWave(level, targetRoom, 4);
        }

        // Entering the Center Boss Sanctum (room 4) spawns the Boss!
        if (targetRoom == 4 && !bossSpawned) {
            spawnDungeonBoss(level, server);
        }
    }

    private void spawnDungeonBoss(ServerLevel level, MinecraftServer server) {
        bossSpawned = true;
        Vec3 c = getRoomCenter(4);
        Ravager boss = EntityTypes.RAVAGER.create(level, EntitySpawnReason.COMMAND);
        if (boss != null) {
            boss.setPos(c.x, c.y + 1.0, c.z);
            boss.setCustomName(Component.literal("☠ ARBALIST OVERLORD ☠").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
            boss.setCustomNameVisible(true);
            AttributeInstance hp = boss.getAttribute(Attributes.MAX_HEALTH);
            if (hp != null) {
                hp.setBaseValue(160.0 + participants.size() * 40.0);
                boss.setHealth((float) hp.getBaseValue());
            }
            boss.addTag("finlandia_arbalist_entity");
            level.addFreshEntity(boss);
            bossUuid = boss.getUUID();
            managedEntities.add(boss.getUUID());
        }
        spawnRoomWave(level, 4, 3);
        SoundHelper.sendTitleAll(
                getOnline(server),
                Component.literal("BOSS AWAKENED!").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                Component.literal("Defeat the Arbalist Overlord!").withStyle(ChatFormatting.RED),
                5, 55, 10
        );
        SoundHelper.playAll(getOnline(server), SoundEvents.WITHER_SPAWN, 0.8f, 0.9f);
    }

    private void spawnRoomWave(ServerLevel level, int roomIdx, int count) {
        Vec3 center = getRoomCenter(roomIdx);
        for (int i = 0; i < count; i++) {
            double ox = (level.getRandom().nextDouble() - 0.5) * 6.0;
            double oz = (level.getRandom().nextDouble() - 0.5) * 6.0;
            int roll = level.getRandom().nextInt(4);
            Mob mob = switch (roll) {
                case 0 -> {
                    Zombie z = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
                    if (z != null) {
                        z.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
                    }
                    yield z;
                }
                case 1 -> {
                    Skeleton s = EntityTypes.SKELETON.create(level, EntitySpawnReason.COMMAND);
                    if (s != null) {
                        s.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
                    }
                    yield s;
                }
                case 2 -> {
                    Pillager p = EntityTypes.PILLAGER.create(level, EntitySpawnReason.COMMAND);
                    if (p != null) {
                        p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
                    }
                    yield p;
                }
                default -> {
                    Vindicator v = EntityTypes.VINDICATOR.create(level, EntitySpawnReason.COMMAND);
                    if (v != null) {
                        v.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
                    }
                    yield v;
                }
            };
            if (mob != null) {
                mob.setPos(center.x + ox, center.y + 1.0, center.z + oz);
                mob.addTag("finlandia_arbalist_entity");
                level.addFreshEntity(mob);
                managedEntities.add(mob.getUUID());
            }
        }
    }

    private void spawnForgeVillager(ServerLevel level) {
        Vec3 entry = getRoomCenter(0);
        Villager v = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
        if (v != null) {
            v.setPos(entry.x - 3.5, entry.y + 1.0, entry.z - 3.5);
            v.setYRot(-45.0f);
            v.setYHeadRot(-45.0f);
            v.setNoAi(true);
            v.setPermanentlyInvulnerable(true);
            v.setSilent(true);
            v.addTag("finlandia_arbalist_entity");
            level.addFreshEntity(v);
            forgeVillagerUuid = v.getUUID();
            managedEntities.add(v.getUUID());
        }
        Display.TextDisplay holo = EntityTypes.TEXT_DISPLAY.create(level, EntitySpawnReason.COMMAND);
        if (holo != null) {
            holo.setPos(entry.x - 3.5, entry.y + 3.25, entry.z - 3.5);
            holo.setBillboardConstraints(Display.BillboardConstraints.CENTER);
            holo.setNoGravity(true);
            holo.setPermanentlyInvulnerable(true);
            holo.setText(Component.literal("ARBALIST FORGE").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .append(Component.literal("\n"))
                    .append(Component.literal("UPGRADE CROSSBOW").withStyle(ChatFormatting.YELLOW)));
            holo.addTag("finlandia_arbalist_entity");
            level.addFreshEntity(holo);
            managedEntities.add(holo.getUUID());
        }
    }

    private void spawnDoorLabels(ServerLevel level) {
        doorLabels.clear();
        for (DoorDef door : doors.values()) {
            Display.TextDisplay holo = EntityTypes.TEXT_DISPLAY.create(level, EntitySpawnReason.COMMAND);
            if (holo != null) {
                holo.setPos(door.labelPos().getX() + 0.5, door.labelPos().getY() + 0.4, door.labelPos().getZ() + 0.5);
                holo.setBillboardConstraints(Display.BillboardConstraints.CENTER);
                holo.setNoGravity(true);
                holo.setPermanentlyInvulnerable(true);
                boolean isBossDoor = door.roomA() == 4 || door.roomB() == 4;
                holo.setText(Component.literal(isBossDoor ? "☠ BOSS DOOR ☠" : "LOCKED DOOR")
                        .withStyle(isBossDoor ? ChatFormatting.DARK_RED : ChatFormatting.RED, ChatFormatting.BOLD)
                        .append(Component.literal("\n"))
                        .append(Component.literal(door.cost() + " Gold Coins (Right-Click)").withStyle(ChatFormatting.GOLD)));
                holo.addTag("finlandia_arbalist_entity");
                level.addFreshEntity(holo);
                doorLabels.put(door.id(), holo.getUUID());
                managedEntities.add(holo.getUUID());
            }
        }
    }

    private void ensureDungeonBuilt(ServerLevel level) {
        if (doors.isEmpty() || level.getBlockState(FinlandiaWorlds.ARBALIST_CENTER).isAir()) {
            buildDungeonStructure(level);
        }
    }

    /**
     * Builds the 3x3 stone-brick dungeon room grid (37x7x37) with Iron Bar doors between adjacent rooms.
     */
    private void buildDungeonStructure(ServerLevel level) {
        doors.clear();
        BlockPos origin = FinlandiaWorlds.ARBALIST_CENTER; // Room 4 (center) sits around origin
        int minX = origin.getX() - 18;
        int minZ = origin.getZ() - 18;
        int baseY = origin.getY();

        // Build full 37x7x37 stone shell + 3x3 interior walls
        for (int dx = 0; dx <= 36; dx++) {
            for (int dz = 0; dz <= 36; dz++) {
                boolean wallX = (dx % ROOM_STRIDE == 0);
                boolean wallZ = (dz % ROOM_STRIDE == 0);
                boolean isBossFloor = dx > 12 && dx < 24 && dz > 12 && dz < 24;

                Block floorBlock = isBossFloor
                        ? ((dx + dz) % 2 == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_BRICKS)
                        : ((dx + dz) % 2 == 0 ? Blocks.STONE_BRICKS : Blocks.CRACKED_STONE_BRICKS);
                level.setBlock(new BlockPos(minX + dx, baseY, minZ + dz), floorBlock.defaultBlockState(), Block.UPDATE_CLIENTS);

                for (int dy = 1; dy <= 5; dy++) {
                    BlockPos p = new BlockPos(minX + dx, baseY + dy, minZ + dz);
                    if (wallX || wallZ) {
                        Block w = (dy == 1 || dy == 5) ? Blocks.POLISHED_DEEPSLATE : Blocks.STONE_BRICKS;
                        level.setBlock(p, w.defaultBlockState(), Block.UPDATE_CLIENTS);
                    } else {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
                // Roof with recessed sea lanterns at room centers for bright crisp dungeon lighting
                boolean lightTile = (dx % ROOM_STRIDE == 6) && (dz % ROOM_STRIDE == 6);
                level.setBlock(
                        new BlockPos(minX + dx, baseY + 6, minZ + dz),
                        (lightTile ? Blocks.SEA_LANTERN : Blocks.DEEPSLATE_BRICKS).defaultBlockState(),
                        Block.UPDATE_CLIENTS
                );
            }
        }

        // Carve & register Iron Bar locked doors between all adjacent rooms in the 3x3 grid
        for (int gx = 0; gx < 3; gx++) {
            for (int gz = 0; gz < 3; gz++) {
                int roomA = gz * 3 + gx;
                if (gx < 2) {
                    int roomB = gz * 3 + (gx + 1);
                    int wallX = minX + (gx + 1) * ROOM_STRIDE;
                    int midZ = minZ + gz * ROOM_STRIDE + 6;
                    registerDoor(level, roomA, roomB, wallX, baseY, midZ, true);
                }
                if (gz < 2) {
                    int roomB = (gz + 1) * 3 + gx;
                    int midX = minX + gx * ROOM_STRIDE + 6;
                    int wallZ = minZ + (gz + 1) * ROOM_STRIDE;
                    registerDoor(level, roomA, roomB, midX, baseY, wallZ, false);
                }
            }
        }

        // Center Escape Portal pedestal (turns into glowing Beacon when Boss dies)
        escapePortalPos = new BlockPos(origin.getX(), baseY + 1, origin.getZ());
        level.setBlock(escapePortalPos.below(), Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private void registerDoor(ServerLevel level, int roomA, int roomB, int cx, int baseY, int cz, boolean alongZ) {
        List<BlockPos> bars = new ArrayList<>();
        for (int off = -1; off <= 1; off++) {
            for (int dy = 1; dy <= 3; dy++) {
                BlockPos bp = alongZ ? new BlockPos(cx, baseY + dy, cz + off) : new BlockPos(cx + off, baseY + dy, cz);
                level.setBlock(bp, Blocks.IRON_BARS.defaultBlockState(), Block.UPDATE_CLIENTS);
                bars.add(bp);
            }
        }
        boolean isBoss = (roomA == 4 || roomB == 4);
        int cost = isBoss ? 45 : 20;
        String id = "door_" + roomA + "_" + roomB;
        doors.put(id, new DoorDef(id, roomA, roomB, bars, new BlockPos(cx, baseY + 3, cz), cost));
    }

    private Vec3 getRoomCenter(int roomIdx) {
        int gx = roomIdx % 3;
        int gz = roomIdx / 3;
        BlockPos origin = FinlandiaWorlds.ARBALIST_CENTER;
        int minX = origin.getX() - 18;
        int minZ = origin.getZ() - 18;
        return new Vec3(minX + gx * ROOM_STRIDE + 6.5, origin.getY(), minZ + gz * ROOM_STRIDE + 6.5);
    }

    void equipArbalistKit(ServerPlayer player, PlayerStats st) {
        Inventory inv = player.getInventory();
        inv.clearContent();

        ItemStack crossbow = new ItemStack(Items.CROSSBOW);
        crossbow.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        crossbow.set(DataComponents.CUSTOM_NAME, Component.literal("Arbalist Crossbow")
                .withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GOLD).withBold(true)));
        if (st.quickCharge > 0) {
            BedWarsShopCatalog.tryEnchant(player, crossbow, Enchantments.QUICK_CHARGE, st.quickCharge);
        }
        if (st.multishot) {
            BedWarsShopCatalog.tryEnchant(player, crossbow, Enchantments.MULTISHOT, 1);
        }
        if (st.piercing) {
            BedWarsShopCatalog.tryEnchant(player, crossbow, Enchantments.PIERCING, 4);
        }
        inv.setItem(0, crossbow);

        ItemStack dagger = new ItemStack(Items.STONE_SWORD);
        dagger.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        inv.setItem(1, dagger);
        inv.setItem(8, new ItemStack(Items.ARROW, 64));

        // Armor by tier
        Item helm = st.armorTier == 2 ? Items.DIAMOND_HELMET : (st.armorTier == 1 ? Items.IRON_HELMET : Items.LEATHER_HELMET);
        Item chest = st.armorTier == 2 ? Items.DIAMOND_CHESTPLATE : (st.armorTier == 1 ? Items.IRON_CHESTPLATE : Items.LEATHER_CHESTPLATE);
        Item legs = st.armorTier == 2 ? Items.DIAMOND_LEGGINGS : (st.armorTier == 1 ? Items.IRON_LEGGINGS : Items.LEATHER_LEGGINGS);
        Item boots = st.armorTier == 2 ? Items.DIAMOND_BOOTS : (st.armorTier == 1 ? Items.IRON_BOOTS : Items.LEATHER_BOOTS);
        player.setItemSlot(EquipmentSlot.HEAD, unbreakable(helm));
        player.setItemSlot(EquipmentSlot.CHEST, unbreakable(chest));
        player.setItemSlot(EquipmentSlot.LEGS, unbreakable(legs));
        player.setItemSlot(EquipmentSlot.FEET, unbreakable(boots));

        AttributeInstance maxHp = player.getAttribute(Attributes.MAX_HEALTH);
        if (maxHp != null) {
            maxHp.setBaseValue(20.0 + st.healthBoost * 4.0);
        }
        player.containerMenu.broadcastChanges();
    }

    private void checkAllGhostsDefeat(MinecraftServer server) {
        for (ServerPlayer p : getOnline(server)) {
            PlayerStats st = statsMap.get(p.getUUID());
            if (st != null && !st.ghost) {
                return;
            }
        }
        ending = true;
        endingSeconds = 5;
        SoundHelper.sendTitleAll(
                getOnline(server),
                Component.literal("DUNGEON FAILED").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                Component.literal("All Arbalists fell in battle!").withStyle(ChatFormatting.GRAY),
                5, 60, 15
        );
    }

    private void concludeVictory(MinecraftServer server, ServerPlayer escaper) {
        if (ending) {
            return;
        }
        ending = true;
        endingSeconds = 6;
        broadcast(server, Component.literal("VICTORY! ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal(escaper.getName().getString() + " escaped the Dungeon of the Arbalist in "
                        + formatClock(elapsedSeconds) + "!").withStyle(ChatFormatting.GREEN)));
        SoundHelper.sendTitleAll(
                getOnline(server),
                Component.literal("DUNGEON ESCAPED!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                Component.literal("Cleared in " + formatClock(elapsedSeconds)).withStyle(ChatFormatting.YELLOW),
                5, 80, 15
        );
        SoundHelper.playAll(getOnline(server), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
    }

    private void resetGame(MinecraftServer server) {
        ServerLevel level = FinlandiaWorlds.getVoidLevel(server);
        cleanupEntities(level);
        for (ServerPlayer p : getOnline(server)) {
            AttributeInstance maxHp = p.getAttribute(Attributes.MAX_HEALTH);
            if (maxHp != null) {
                maxHp.setBaseValue(20.0);
            }
            playerStates.restore(p, server);
        }
        participants.clear();
        statsMap.clear();
        unlockedRooms.clear();
        openedDoors.clear();
        active = false;
        ending = false;
        bossSpawned = false;
        bossDefeated = false;
        bossUuid = null;
    }

    private void cleanupEntities(ServerLevel level) {
        BlockPos c = FinlandiaWorlds.ARBALIST_CENTER;
        AABB box = new AABB(c.getX() - 25, c.getY() - 5, c.getZ() - 25, c.getX() + 25, c.getY() + 15, c.getZ() + 25);
        for (Entity e : level.getEntities((Entity) null, box, ent -> ent.entityTags().contains("finlandia_arbalist_entity"))) {
            e.discard();
        }
        managedEntities.clear();
        doorLabels.clear();
        forgeVillagerUuid = null;
    }

    private int countAliveDungeonMobs(ServerLevel level) {
        int count = 0;
        for (UUID id : managedEntities) {
            Entity e = level.getEntity(id);
            if (e instanceof Mob && e.isAlive() && !(e instanceof Villager)) {
                count++;
            }
        }
        return count;
    }

    private static int countItem(ServerPlayer player, Item item) {
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(item)) {
                total += s.getCount();
            }
        }
        return total;
    }

    private static ItemStack unbreakable(Item item) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        return stack;
    }

    private List<ServerPlayer> getOnline(MinecraftServer server) {
        List<ServerPlayer> list = new ArrayList<>();
        for (UUID uuid : participants) {
            ServerPlayer sp = server.getPlayerList().getPlayer(uuid);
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

    private static String formatClock(int sec) {
        return String.format("%d:%02d", Math.max(0, sec) / 60, Math.max(0, sec) % 60);
    }

    // --- Custom Arbalist Forge Upgrade Villager GUI ---

    private static final class ArbalistShopMenu extends ChestMenu {
        private final SimpleContainer container;
        private final ServerPlayer viewer;
        private final ArbalistGame game;
        private final PlayerStats st;

        private ArbalistShopMenu(int id, Inventory inv, SimpleContainer container, ServerPlayer viewer, ArbalistGame game, PlayerStats st) {
            super(MenuType.GENERIC_9x3, id, inv, container, 3);
            this.container = container;
            this.viewer = viewer;
            this.game = game;
            this.st = st;
            populate();
        }

        static void open(ServerPlayer player, ArbalistGame game, PlayerStats st) {
            player.openMenu(new SimpleMenuProvider(
                    (syncId, inv, p) -> new ArbalistShopMenu(syncId, inv, new SimpleContainer(27), player, game, st),
                    Component.literal("Arbalist Forge — Crossbow Upgrades").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
            ));
        }

        private void populate() {
            container.clearContent();
            int qcCost = st.quickCharge == 0 ? 15 : (st.quickCharge == 1 ? 30 : 50);
            putOffer(10, Items.CROSSBOW, "Quick Charge " + (st.quickCharge + 1), qcCost, st.quickCharge >= 3,
                    "Reload your crossbow blazingly fast!");
            putOffer(11, Items.SPECTRAL_ARROW, "Multishot Path", 35, st.multishot,
                    "Fire a 3-arrow volley with every shot!");
            putOffer(12, Items.TIPPED_ARROW, "Piercing IV Path", 35, st.piercing,
                    "Bolts pierce through up to 5 dungeon mobs!");
            putOffer(13, Items.IRON_CHESTPLATE, st.armorTier == 0 ? "Iron Armor" : "Diamond Armor",
                    st.armorTier == 0 ? 25 : 50, st.armorTier >= 2, "Upgrade full dungeon armor set!");
            putOffer(14, Items.GOLDEN_APPLE, "Health Boost (+2 Hearts)", 30, st.healthBoost >= 2,
                    "Permanently increase your max health!");
            putOffer(15, Items.SUGAR, "Speed Booster", 20, st.speedBoost, "Permanent Speed I in the dungeon!");
            putOffer(16, Items.GLISTERING_MELON_SLICE, "Instant Full Heal", 15, false, "Restore full health immediately!");
            broadcastChanges();
        }

        private void putOffer(int slot, Item icon, String name, int cost, boolean maxed, String desc) {
            boolean afford = !maxed && st.coins >= cost;
            ItemStack stack = new ItemStack(icon);
            stack.set(DataComponents.CUSTOM_NAME, Component.literal(name)
                    .withStyle(s -> s.withItalic(false).withColor(maxed ? ChatFormatting.GREEN : (afford ? ChatFormatting.YELLOW : ChatFormatting.RED))));
            stack.set(DataComponents.LORE, new ItemLore(List.of(
                    Component.literal(desc).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY)),
                    Component.literal(maxed ? "MAXED OUT" : "Cost: " + cost + " Gold Coins (Have: " + st.coins + ")")
                            .withStyle(s -> s.withItalic(false).withColor(maxed ? ChatFormatting.GREEN : ChatFormatting.GOLD))
            )));
            container.setItem(slot, stack);
        }

        @Override
        public void clicked(int slotId, int buttonNum, ContainerInput input, Player player) {
            if (slotId < 0 || slotId >= 27) {
                if (input == ContainerInput.QUICK_MOVE || input == ContainerInput.SWAP) {
                    broadcastChanges();
                    return;
                }
                super.clicked(slotId, buttonNum, input, player);
                return;
            }
            switch (slotId) {
                case 10 -> {
                    int cost = st.quickCharge == 0 ? 15 : (st.quickCharge == 1 ? 30 : 50);
                    if (st.quickCharge < 3 && buy(cost)) {
                        st.quickCharge++;
                        game.equipArbalistKit(viewer, st);
                    }
                }
                case 11 -> {
                    if (!st.multishot && buy(35)) {
                        st.multishot = true;
                        game.equipArbalistKit(viewer, st);
                    }
                }
                case 12 -> {
                    if (!st.piercing && buy(35)) {
                        st.piercing = true;
                        game.equipArbalistKit(viewer, st);
                    }
                }
                case 13 -> {
                    int cost = st.armorTier == 0 ? 25 : 50;
                    if (st.armorTier < 2 && buy(cost)) {
                        st.armorTier++;
                        game.equipArbalistKit(viewer, st);
                    }
                }
                case 14 -> {
                    if (st.healthBoost < 2 && buy(30)) {
                        st.healthBoost++;
                        game.equipArbalistKit(viewer, st);
                        viewer.setHealth(viewer.getMaxHealth());
                    }
                }
                case 15 -> {
                    if (!st.speedBoost && buy(20)) {
                        st.speedBoost = true;
                    }
                }
                case 16 -> {
                    if (buy(15)) {
                        viewer.setHealth(viewer.getMaxHealth());
                    }
                }
                default -> {}
            }
            populate();
        }

        private boolean buy(int cost) {
            if (st.coins < cost) {
                SoundHelper.play(viewer, SoundEvents.VILLAGER_NO, 0.9f, 1.0f);
                return false;
            }
            st.coins -= cost;
            SoundHelper.play(viewer, SoundEvents.NOTE_BLOCK_PLING, 0.9f, 2.0f);
            return true;
        }

        @Override
        public ItemStack quickMoveStack(Player player, int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public boolean stillValid(Player player) {
            return game.isActive();
        }
    }
}
