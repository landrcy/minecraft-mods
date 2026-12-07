package io.github.landrcy.finlandia.games.beaconators;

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
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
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
 * <b>Beaconators</b> (Realms classic by JBip, rebuilt natively for MC 26.3):
 * <ul>
 *     <li>Expanding spiral stone arena over the void with <b>5 glowing active Beacons</b></li>
 *     <li><b>Attackers (Red)</b> must destroy all 5 Beacons before 15 minutes; <b>Defenders (Blue)</b> defend &amp; warp between live beacons via Compass!</li>
 *     <li>Coin economy + authentic Beaconators Shop Villagers (Life Extractor Bow, Fire Spell, Bridge Destroyer Scroll, Blazing Torch, Armor Sets)</li>
 * </ul>
 */
public final class BeaconatorsGame implements FinlandiaGame {

    public enum Role {
        ATTACKER("Attacker", ChatFormatting.RED, 0xDC2626),
        DEFENDER("Defender", ChatFormatting.BLUE, 0x2563EB);

        final String name;
        final ChatFormatting color;
        final int rgb;

        Role(String name, ChatFormatting color, int rgb) {
            this.name = name;
            this.color = color;
            this.rgb = rgb;
        }
    }

    private static final int MATCH_LIMIT_SECONDS = 15 * 60;

    private final PlayerStateStore playerStates;
    private final Set<UUID> participants = new LinkedHashSet<>();
    private final Map<UUID, Role> roles = new HashMap<>();
    private final Map<UUID, Integer> coins = new HashMap<>();
    private final Map<UUID, Integer> warpIndex = new HashMap<>();

    private final List<BlockPos> beaconPositions = new ArrayList<>();
    private final boolean[] beaconAlive = new boolean[5];
    private final Set<UUID> shopVillagers = new HashSet<>();
    private final List<BlockPos> destroyedBridgeBlocks = new ArrayList<>();
    private int bridgeRestoreTicks = 0;

    private boolean active = false;
    private boolean ending = false;
    private int endingSeconds = 0;
    private int elapsedSeconds = 0;
    private long tickCount = 0L;

    public BeaconatorsGame(PlayerStateStore playerStates) {
        this.playerStates = playerStates;
    }

    @Override
    public String id() {
        return "beaconators";
    }

    @Override
    public String displayName() {
        return "Beaconators";
    }

    @Override
    public String shortDescription() {
        return "Realms Attackers vs Defenders — destroy or protect 5 Beacons!";
    }

    @Override
    public List<String> menuLore() {
        return List.of(
                "Expanding Spiral Arena over pure Void with 5 real Beacons",
                "Defenders warp between active Beacons with a Compass",
                "Coin Shop: Life Extractor, Fire Spell & Bridge Destroyer!"
        );
    }

    @Override
    public Item menuIcon() {
        return Items.BEACON;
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
            player.sendSystemMessage(Component.literal("Beaconators is already active!").withStyle(ChatFormatting.RED));
            return false;
        }
        ServerLevel level = FinlandiaWorlds.getVoidLevel(server);
        buildSpiralArena(level);

        playerStates.captureIfAbsent(player);
        playerStates.prepareClean(player, GameType.ADVENTURE);
        Vec3 spawn = getAttackerSpawn();
        player.teleportTo(level, spawn.x, spawn.y, spawn.z, Set.of(), 0.0f, 0.0f, true);

        participants.add(player.getUUID());
        roles.put(player.getUUID(), participants.size() % 2 == 1 ? Role.ATTACKER : Role.DEFENDER);
        HubItems.giveWaitingLobbyHotbar(
                player,
                "Beaconators",
                HubItems.createConfigItem(Items.BEACON, "Switch Role (Attacker/Defender)", "Right-click to swap Attacker / Defender!")
        );
        SoundHelper.play(player, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f, 1.2f);
        Role r = roles.get(player.getUUID());
        player.sendSystemMessage(Component.literal("Joined Beaconators as ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(r.name).withStyle(r.color, ChatFormatting.BOLD))
                .append(Component.literal("! Right-click ★ Start when ready.").withStyle(ChatFormatting.GRAY)));
        return true;
    }

    @Override
    public void leave(ServerPlayer player, MinecraftServer server, boolean silent) {
        if (!participants.remove(player.getUUID())) {
            return;
        }
        roles.remove(player.getUUID());
        coins.remove(player.getUUID());
        warpIndex.remove(player.getUUID());
        playerStates.restore(player, server);
        if (active && participants.isEmpty()) {
            resetGame(server);
        }
    }

    @Override
    public void openLobbyConfig(ServerPlayer player) {
        Role current = roles.getOrDefault(player.getUUID(), Role.ATTACKER);
        Role next = current == Role.ATTACKER ? Role.DEFENDER : Role.ATTACKER;
        roles.put(player.getUUID(), next);
        SoundHelper.play(player, SoundEvents.UI_BUTTON_CLICK, 0.8f, 1.2f);
        player.sendSystemMessage(Component.literal("Role set to: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(next.name).withStyle(next.color, ChatFormatting.BOLD)));
    }

    @Override
    public boolean startFromLobby(ServerPlayer starter, MinecraftServer server) {
        if (active || participants.isEmpty()) {
            return false;
        }
        ServerLevel level = FinlandiaWorlds.getVoidLevel(server);
        cleanupEntities(level);
        buildSpiralArena(level);
        spawnShopVillagers(level);

        active = true;
        ending = false;
        elapsedSeconds = 0;
        for (int i = 0; i < 5; i++) {
            beaconAlive[i] = true;
        }
        coins.clear();
        warpIndex.clear();

        for (ServerPlayer p : getOnline(server)) {
            Role role = roles.computeIfAbsent(p.getUUID(), k -> Role.ATTACKER);
            coins.put(p.getUUID(), 12);
            respawnPlayer(p, role, level);
            SoundHelper.sendTitle(
                    p,
                    Component.literal("BEACONATORS").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    Component.literal(role == Role.ATTACKER ? "Destroy all 5 glowing Beacons!" : "Defend the 5 Beacons!")
                            .withStyle(role.color),
                    5, 50, 10
            );
            SoundHelper.play(p, SoundEvents.BEACON_ACTIVATE, 0.9f, 1.0f);
        }
        return true;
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

        // Restore temporarily shattered bridges after 8 seconds
        if (bridgeRestoreTicks > 0) {
            bridgeRestoreTicks--;
            if (bridgeRestoreTicks == 0) {
                for (BlockPos bp : destroyedBridgeBlocks) {
                    level.setBlock(bp, Blocks.POLISHED_ANDESITE.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                destroyedBridgeBlocks.clear();
            }
        }

        int voidY = FinlandiaWorlds.BEACONATORS_CENTER.getY() - 16;
        for (ServerPlayer p : getOnline(server)) {
            p.getFoodData().setFoodLevel(20);
            if (p.getY() < voidY) {
                respawnPlayer(p, roles.getOrDefault(p.getUUID(), Role.ATTACKER), level);
                SoundHelper.play(p, SoundEvents.PLAYER_HURT, 0.9f, 0.8f);
            }
        }

        if (tickCount % 20L == 0L) {
            elapsedSeconds++;
            // Passive coin income (+2 coins every 4 seconds)
            if (elapsedSeconds % 4 == 0) {
                for (UUID id : participants) {
                    coins.merge(id, 2, Integer::sum);
                }
            }
            if (elapsedSeconds >= MATCH_LIMIT_SECONDS) {
                concludeMatch(server, Role.DEFENDER, "Time expired — Defenders protected the Beacons!");
            }
        }
    }

    @Override
    public InteractionResult onUseEntity(ServerPlayer player, Entity target) {
        if (!active || !shopVillagers.contains(target.getUUID())) {
            return InteractionResult.PASS;
        }
        BeaconShopMenu.open(player, this);
        SoundHelper.play(player, SoundEvents.UI_BUTTON_CLICK, 0.7f, 1.2f);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult onAttackEntity(ServerPlayer player, Entity target) {
        if (shopVillagers.contains(target.getUUID())) {
            return InteractionResult.FAIL;
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult onUseItem(ServerPlayer player, InteractionHand hand) {
        if (!active) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        String id = HubItems.getItemId(held);
        ServerLevel level = FinlandiaWorlds.getVoidLevel(player.level().getServer());

        // Defender Beacon Warp Compass
        if (id.equals("beacon_warp")) {
            List<Integer> liveIndices = new ArrayList<>();
            for (int i = 0; i < beaconPositions.size(); i++) {
                if (beaconAlive[i]) {
                    liveIndices.add(i);
                }
            }
            if (liveIndices.isEmpty()) {
                return InteractionResult.FAIL;
            }
            int nextIdx = (warpIndex.getOrDefault(player.getUUID(), -1) + 1) % liveIndices.size();
            warpIndex.put(player.getUUID(), nextIdx);
            int beaconNum = liveIndices.get(nextIdx);
            BlockPos bp = beaconPositions.get(beaconNum);
            player.teleportTo(level, bp.getX() + 2.5, bp.getY() + 1.0, bp.getZ() + 0.5, Set.of(), 0.0f, 0.0f, true);
            SoundHelper.play(player, SoundEvents.ENDERMAN_TELEPORT, 0.9f, 1.3f);
            SoundHelper.sendActionBar(player, Component.literal("Warped to Beacon #" + (beaconNum + 1))
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            return InteractionResult.SUCCESS;
        }

        // Fire Spell [SPELL]
        if (id.equals("fire_spell")) {
            held.shrink(1);
            Vec3 pos = player.position();
            level.sendParticles(ParticleTypes.FLAME, pos.x, pos.y + 1.0, pos.z, 40, 2.5, 0.8, 2.5, 0.06);
            SoundHelper.playAll(getOnline(player.level().getServer()), SoundEvents.BLAZE_SHOOT, 0.9f, 0.9f);
            Role casterRole = roles.getOrDefault(player.getUUID(), Role.ATTACKER);
            for (ServerPlayer other : getOnline(player.level().getServer())) {
                if (other.getUUID().equals(player.getUUID()) || roles.get(other.getUUID()) == casterRole) {
                    continue;
                }
                if (other.position().distanceToSqr(pos) <= 5.5 * 5.5) {
                    other.igniteForSeconds(4.0f);
                    other.hurtServer(level, level.damageSources().onFire(), 6.0f);
                }
            }
            return InteractionResult.SUCCESS;
        }

        // Bridge Destroyer [SCROLL]
        if (id.equals("bridge_destroyer")) {
            held.shrink(1);
            BlockPos origin = player.blockPosition();
            int removed = 0;
            for (int dx = -6; dx <= 6; dx++) {
                for (int dy = -2; dy <= 1; dy++) {
                    for (int dz = -6; dz <= 6; dz++) {
                        BlockPos bp = origin.offset(dx, dy, dz);
                        if (level.getBlockState(bp).is(Blocks.POLISHED_ANDESITE)) {
                            level.setBlock(bp, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                            destroyedBridgeBlocks.add(bp.immutable());
                            removed++;
                        }
                    }
                }
            }
            bridgeRestoreTicks = 8 * 20;
            SoundHelper.playAll(getOnline(player.level().getServer()), SoundEvents.GENERIC_EXPLODE, 0.7f, 1.3f);
            player.sendSystemMessage(Component.literal("Bridge Destroyer shattered " + removed + " bridge blocks for 8s!")
                    .withStyle(ChatFormatting.GOLD));
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean onBeforeBlockBreak(ServerPlayer player, BlockPos pos) {
        if (!active) {
            return false;
        }
        int idx = beaconPositions.indexOf(pos);
        if (idx < 0 || !beaconAlive[idx]) {
            return false; // Only the 5 live Beacons are breakable!
        }
        Role role = roles.getOrDefault(player.getUUID(), Role.ATTACKER);
        if (role == Role.DEFENDER) {
            player.sendSystemMessage(Component.literal("You are a Defender — protect the Beacons!").withStyle(ChatFormatting.RED));
            SoundHelper.play(player, SoundEvents.VILLAGER_NO, 0.9f, 1.0f);
            return false;
        }

        // Attacker shattered a Beacon!
        beaconAlive[idx] = false;
        ServerLevel level = FinlandiaWorlds.getVoidLevel(player.level().getServer());
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        coins.merge(player.getUUID(), 15, Integer::sum);

        int remaining = countLiveBeacons();
        MinecraftServer server = player.level().getServer();
        broadcast(server, Component.literal("BEACON DESTROYED! ").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                .append(Component.literal(player.getName().getString() + " shattered Beacon #" + (idx + 1)
                        + "! (" + remaining + "/5 remaining)").withStyle(ChatFormatting.YELLOW)));
        SoundHelper.sendTitleAll(
                getOnline(server),
                Component.literal("BEACON #" + (idx + 1) + " SHATTERED!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                Component.literal(remaining + " Beacons remaining").withStyle(ChatFormatting.AQUA),
                5, 45, 10
        );
        SoundHelper.playAll(getOnline(server), SoundEvents.WITHER_DEATH, 0.7f, 1.1f);

        if (remaining <= 0) {
            concludeMatch(server, Role.ATTACKER, "All 5 Beacons were destroyed!");
        }
        return false;
    }

    @Override
    public boolean onAllowDamage(ServerPlayer victim, DamageSource source, float amount) {
        if (!active) {
            return false;
        }
        if (source.getEntity() instanceof ServerPlayer attacker) {
            if (roles.get(attacker.getUUID()) == roles.get(victim.getUUID())) {
                return false;
            }
            if (amount >= victim.getHealth()) {
                coins.merge(attacker.getUUID(), 8, Integer::sum);
                SoundHelper.play(attacker, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.9f, 1.6f);
                SoundHelper.sendActionBar(attacker, Component.literal("+8 Coins (Kill!)").withStyle(ChatFormatting.GOLD));
            }
        }
        if (amount >= victim.getHealth()) {
            respawnPlayer(victim, roles.getOrDefault(victim.getUUID(), Role.ATTACKER),
                    FinlandiaWorlds.getVoidLevel(victim.level().getServer()));
            return false;
        }
        return true;
    }

    @Override
    public ServerHudSyncPayload buildHudPayload(ServerPlayer viewer, int totalOnline) {
        Role role = roles.getOrDefault(viewer.getUUID(), Role.ATTACKER);
        List<String> lines = new ArrayList<>();
        if (!active) {
            lines.add("§7Role: " + (role == Role.ATTACKER ? "§cAttacker" : "§9Defender"));
            lines.add("§aRight-click ★ Start Star!");
            return ServerHudSyncPayload.minigame(FinlandiaMod.SERVER_NAME, FinlandiaMod.getModVersion(),
                    totalOnline, "BEACONATORS", "Waiting (" + participants.size() + ")", lines);
        }
        int left = Math.max(0, MATCH_LIMIT_SECONDS - elapsedSeconds);
        lines.add("§bBeacons Alive: §e" + countLiveBeacons() + "§8/§e5");
        lines.add("§6Coins: §e" + coins.getOrDefault(viewer.getUUID(), 0));
        lines.add("§7Role: " + (role == Role.ATTACKER ? "§cAttacker" : "§9Defender"));
        return ServerHudSyncPayload.minigame(FinlandiaMod.SERVER_NAME, FinlandiaMod.getModVersion(),
                totalOnline, "BEACONATORS", String.format("%d:%02d", left / 60, left % 60), lines);
    }

    private void respawnPlayer(ServerPlayer p, Role role, ServerLevel level) {
        playerStates.prepareClean(p, GameType.SURVIVAL);
        Vec3 sp = role == Role.ATTACKER ? getAttackerSpawn() : getDefenderSpawn();
        p.teleportTo(level, sp.x, sp.y, sp.z, Set.of(), 0.0f, 0.0f, true);

        ItemStack sword = unbreakable(Items.STONE_SWORD);
        p.getInventory().setItem(0, sword);
        if (role == Role.ATTACKER) {
            p.getInventory().setItem(1, unbreakable(Items.IRON_PICKAXE));
        } else {
            p.getInventory().setItem(1, HubItems.tagged(Items.COMPASS, "beacon_warp",
                    Component.literal("Beacon Teleporter").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.AQUA).withBold(true)),
                    List.of(Component.literal("Right-click to warp to any live Beacon!").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY)))));
        }
        equipColoredArmor(p, role.rgb);
    }

    private void equipColoredArmor(ServerPlayer p, int rgb) {
        p.setItemSlot(EquipmentSlot.HEAD, dyed(Items.LEATHER_HELMET, rgb));
        p.setItemSlot(EquipmentSlot.CHEST, dyed(Items.LEATHER_CHESTPLATE, rgb));
        p.setItemSlot(EquipmentSlot.LEGS, dyed(Items.LEATHER_LEGGINGS, rgb));
        p.setItemSlot(EquipmentSlot.FEET, dyed(Items.LEATHER_BOOTS, rgb));
    }

    private void buildSpiralArena(ServerLevel level) {
        beaconPositions.clear();
        BlockPos c = FinlandiaWorlds.BEACONATORS_CENTER;

        // 5 spiral islands ascending gently around center with 5 real Iron-Pyramid Beacons!
        int[][] islands = {
                {0, 0, -24},
                {24, 2, -8},
                {16, 4, 22},
                {-16, 6, 22},
                {-24, 8, -8}
        };
        Block[] accents = {
                Blocks.STONE_BRICKS, Blocks.SMOOTH_SANDSTONE, Blocks.PACKED_ICE,
                Blocks.NETHER_BRICKS, Blocks.POLISHED_DEEPSLATE
        };

        // Attacker spawn hub at South-West (-32, 0, -28)
        buildIsland(level, c.offset(-26, 0, -26), 6, Blocks.STONE_BRICKS, Blocks.WOOL.red());
        // Defender spawn hub at Center (0, 6, 0)
        buildIsland(level, c.offset(0, 6, 0), 6, Blocks.SMOOTH_STONE, Blocks.WOOL.blue());

        // Connect Attacker Hub -> Island 0 -> 1 -> 2 -> 3 -> 4 with Polished Andesite bridges!
        buildBridge(level, c.offset(-26, 0, -26), c.offset(islands[0][0], islands[0][1], islands[0][2]));
        for (int i = 0; i < islands.length; i++) {
            BlockPos ic = c.offset(islands[i][0], islands[i][1], islands[i][2]);
            buildIsland(level, ic, 6, accents[i], Blocks.POLISHED_DEEPSLATE);

            // 3x3 Iron Block pyramid + active Beacon on top!
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    level.setBlock(ic.offset(dx, 0, dz), Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
            BlockPos beaconPos = ic.above(1);
            level.setBlock(beaconPos, Blocks.BEACON.defaultBlockState(), Block.UPDATE_CLIENTS);
            beaconPositions.add(beaconPos.immutable());

            if (i + 1 < islands.length) {
                BlockPos next = c.offset(islands[i + 1][0], islands[i + 1][1], islands[i + 1][2]);
                buildBridge(level, ic, next);
            }
        }
    }

    private void buildIsland(ServerLevel level, BlockPos center, int radius, Block top, Block trim) {
        for (int dy = -2; dy <= 0; dy++) {
            int r = Math.max(2, radius + dy);
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > r + 0.3) {
                        continue;
                    }
                    Block b = dy == 0 ? (d > r - 1.1 ? trim : top) : Blocks.COBBLESTONE;
                    level.setBlock(center.offset(dx, dy, dz), b.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private void buildBridge(ServerLevel level, BlockPos from, BlockPos to) {
        int steps = Math.max(1, (int) Math.ceil(Math.sqrt(from.distSqr(to))));
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            int x = (int) Math.round(from.getX() + (to.getX() - from.getX()) * t);
            int y = (int) Math.round(from.getY() + (to.getY() - from.getY()) * t);
            int z = (int) Math.round(from.getZ() + (to.getZ() - from.getZ()) * t);
            for (int ox = -1; ox <= 1; ox++) {
                for (int oz = -1; oz <= 1; oz++) {
                    BlockPos bp = new BlockPos(x + ox, y, z + oz);
                    if (level.getBlockState(bp).isAir()) {
                        level.setBlock(bp, Blocks.POLISHED_ANDESITE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    private void spawnShopVillagers(ServerLevel level) {
        spawnNpc(level, getAttackerSpawn().add(3.0, 0.0, 0.0), "ATTACKER SHOP");
        spawnNpc(level, getDefenderSpawn().add(3.0, 0.0, 0.0), "DEFENDER SHOP");
    }

    private void spawnNpc(ServerLevel level, Vec3 pos, String title) {
        Villager v = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
        if (v != null) {
            v.setPos(pos.x, pos.y, pos.z);
            v.setNoAi(true);
            v.setPermanentlyInvulnerable(true);
            v.setSilent(true);
            v.addTag("finlandia_beacon_entity");
            level.addFreshEntity(v);
            shopVillagers.add(v.getUUID());
        }
        Display.TextDisplay holo = EntityTypes.TEXT_DISPLAY.create(level, EntitySpawnReason.COMMAND);
        if (holo != null) {
            holo.setPos(pos.x, pos.y + 2.25, pos.z);
            holo.setBillboardConstraints(Display.BillboardConstraints.CENTER);
            holo.setNoGravity(true);
            holo.setPermanentlyInvulnerable(true);
            holo.setText(Component.literal(title).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .append(Component.literal("\n"))
                    .append(Component.literal("RIGHT CLICK (COINS)").withStyle(ChatFormatting.YELLOW)));
            holo.addTag("finlandia_beacon_entity");
            level.addFreshEntity(holo);
        }
    }

    private Vec3 getAttackerSpawn() {
        BlockPos c = FinlandiaWorlds.BEACONATORS_CENTER;
        return new Vec3(c.getX() - 25.5, c.getY() + 1.0, c.getZ() - 25.5);
    }

    private Vec3 getDefenderSpawn() {
        BlockPos c = FinlandiaWorlds.BEACONATORS_CENTER;
        return new Vec3(c.getX() + 0.5, c.getY() + 7.0, c.getZ() + 0.5);
    }

    private int countLiveBeacons() {
        int n = 0;
        for (boolean b : beaconAlive) {
            if (b) {
                n++;
            }
        }
        return n;
    }

    private void concludeMatch(MinecraftServer server, Role winner, String summary) {
        if (ending) {
            return;
        }
        ending = true;
        endingSeconds = 6;
        SoundHelper.sendTitleAll(
                getOnline(server),
                Component.literal(winner.name.toUpperCase() + "S WIN!").withStyle(winner.color, ChatFormatting.BOLD),
                Component.literal(summary).withStyle(ChatFormatting.YELLOW),
                5, 80, 15
        );
        SoundHelper.playAll(getOnline(server), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
    }

    private void resetGame(MinecraftServer server) {
        ServerLevel level = FinlandiaWorlds.getVoidLevel(server);
        cleanupEntities(level);
        for (ServerPlayer p : getOnline(server)) {
            playerStates.restore(p, server);
        }
        participants.clear();
        roles.clear();
        coins.clear();
        warpIndex.clear();
        destroyedBridgeBlocks.clear();
        active = false;
        ending = false;
    }

    private void cleanupEntities(ServerLevel level) {
        BlockPos c = FinlandiaWorlds.BEACONATORS_CENTER;
        AABB box = new AABB(c.getX() - 45, c.getY() - 10, c.getZ() - 45, c.getX() + 45, c.getY() + 25, c.getZ() + 45);
        for (Entity e : level.getEntities((Entity) null, box, ent -> ent.entityTags().contains("finlandia_beacon_entity"))) {
            e.discard();
        }
        shopVillagers.clear();
    }

    int getCoins(UUID id) {
        return coins.getOrDefault(id, 0);
    }

    boolean spendCoins(UUID id, int cost) {
        int cur = coins.getOrDefault(id, 0);
        if (cur < cost) {
            return false;
        }
        coins.put(id, cur - cost);
        return true;
    }

    private static ItemStack unbreakable(Item item) {
        ItemStack s = new ItemStack(item);
        s.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        return s;
    }

    private static ItemStack dyed(Item item, int rgb) {
        ItemStack s = unbreakable(item);
        s.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb));
        return s;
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

    // --- Authentic Beaconators Coin Shop GUI ---

    private static final class BeaconShopMenu extends ChestMenu {
        private final SimpleContainer container;
        private final ServerPlayer viewer;
        private final BeaconatorsGame game;

        private BeaconShopMenu(int id, Inventory inv, SimpleContainer container, ServerPlayer viewer, BeaconatorsGame game) {
            super(MenuType.GENERIC_9x3, id, inv, container, 3);
            this.container = container;
            this.viewer = viewer;
            this.game = game;
            populate();
        }

        static void open(ServerPlayer player, BeaconatorsGame game) {
            player.openMenu(new SimpleMenuProvider(
                    (syncId, inv, p) -> new BeaconShopMenu(syncId, inv, new SimpleContainer(27), player, game),
                    Component.literal("Beaconators Coin Shop").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
            ));
        }

        private void populate() {
            container.clearContent();
            int c = game.getCoins(viewer.getUUID());
            put(10, Items.BOW, "Life Extractor Lv.1", 7, c, "Bow + 12 Arrows");
            put(11, Items.BOW, "Life Extractor Lv.2 (Punch I)", 11, c, "Power II + Punch I Bow + 16 Arrows");
            put(12, Items.BLAZE_POWDER, "Fire Spell [SPELL] x3", 7, c, "Right-click to ignite & blast nearby foes!");
            put(13, Items.PAPER, "Bridge Destroyer [SCROLL]", 15, c, "Temporarily shatters nearby stone bridges!");
            put(14, Items.IRON_SWORD, "Blazing Torch Sword", 7, c, "Sharpness I + Fire Aspect I");
            put(15, Items.DIAMOND_PICKAXE, "Beacon Breaker Pickaxe", 10, c, "Efficiency III Diamond Pickaxe");
            put(16, Items.IRON_CHESTPLATE, "Iron Armor Set", 12, c, "Full Iron Armor protection");
            put(22, Items.GOLDEN_APPLE, "Golden Apple", 5, c, "Instant PvP healing");
            broadcastChanges();
        }

        private void put(int slot, Item icon, String name, int cost, int have, String desc) {
            boolean afford = have >= cost;
            ItemStack s = new ItemStack(icon);
            s.set(DataComponents.CUSTOM_NAME, Component.literal(name)
                    .withStyle(st -> st.withItalic(false).withColor(afford ? ChatFormatting.GREEN : ChatFormatting.RED)));
            s.set(DataComponents.LORE, new ItemLore(List.of(
                    Component.literal(desc).withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GRAY)),
                    Component.literal("Cost: " + cost + " Coins (Have: " + have + ")")
                            .withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GOLD))
            )));
            container.setItem(slot, s);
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
                    if (buy(7)) {
                        viewer.getInventory().add(unbreakable(Items.BOW));
                        viewer.getInventory().add(new ItemStack(Items.ARROW, 12));
                    }
                }
                case 11 -> {
                    if (buy(11)) {
                        ItemStack bow = unbreakable(Items.BOW);
                        BedWarsShopCatalog.tryEnchant(viewer, bow, Enchantments.POWER, 2);
                        BedWarsShopCatalog.tryEnchant(viewer, bow, Enchantments.PUNCH, 1);
                        viewer.getInventory().add(bow);
                        viewer.getInventory().add(new ItemStack(Items.ARROW, 16));
                    }
                }
                case 12 -> {
                    if (buy(7)) {
                        ItemStack spell = HubItems.tagged(Items.BLAZE_POWDER, "fire_spell",
                                Component.literal("Fire Spell [SPELL]").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GOLD)),
                                List.of(Component.literal("Right-click to unleash flame ring!").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY))));
                        spell.setCount(3);
                        viewer.getInventory().add(spell);
                    }
                }
                case 13 -> {
                    if (buy(15)) {
                        ItemStack scroll = HubItems.tagged(Items.PAPER, "bridge_destroyer",
                                Component.literal("Bridge Destroyer [SCROLL]").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.RED)),
                                List.of(Component.literal("Right-click to shatter stone bridges for 8s!").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY))));
                        viewer.getInventory().add(scroll);
                    }
                }
                case 14 -> {
                    if (buy(7)) {
                        ItemStack sw = unbreakable(Items.IRON_SWORD);
                        BedWarsShopCatalog.tryEnchant(viewer, sw, Enchantments.SHARPNESS, 1);
                        BedWarsShopCatalog.tryEnchant(viewer, sw, Enchantments.FIRE_ASPECT, 1);
                        viewer.getInventory().add(sw);
                    }
                }
                case 15 -> {
                    if (buy(10)) {
                        ItemStack pick = unbreakable(Items.DIAMOND_PICKAXE);
                        BedWarsShopCatalog.tryEnchant(viewer, pick, Enchantments.EFFICIENCY, 3);
                        viewer.getInventory().add(pick);
                    }
                }
                case 16 -> {
                    if (buy(12)) {
                        viewer.setItemSlot(EquipmentSlot.HEAD, unbreakable(Items.IRON_HELMET));
                        viewer.setItemSlot(EquipmentSlot.CHEST, unbreakable(Items.IRON_CHESTPLATE));
                        viewer.setItemSlot(EquipmentSlot.LEGS, unbreakable(Items.IRON_LEGGINGS));
                        viewer.setItemSlot(EquipmentSlot.FEET, unbreakable(Items.IRON_BOOTS));
                    }
                }
                case 22 -> {
                    if (buy(5)) {
                        viewer.getInventory().add(new ItemStack(Items.GOLDEN_APPLE, 1));
                    }
                }
                default -> {}
            }
            populate();
        }

        private boolean buy(int cost) {
            if (!game.spendCoins(viewer.getUUID(), cost)) {
                SoundHelper.play(viewer, SoundEvents.VILLAGER_NO, 0.9f, 1.0f);
                return false;
            }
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
