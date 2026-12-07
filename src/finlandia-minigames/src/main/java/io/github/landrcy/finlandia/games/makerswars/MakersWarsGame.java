package io.github.landrcy.finlandia.games.makerswars;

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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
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
 * <b>Makers Wars II</b> (Realms classic by MineMakers Team, rebuilt natively for MC 26.3):
 * <ul>
 *     <li>Pure-void SkyWars archipelago with 4 floating stone islands + Central Treasure Island</li>
 *     <li>Signature <b>1,000-Point Custom Kit Builder GUI</b> in the lobby — pick weapons, armor, blocks, lava, ender pearls &amp; combat mobs!</li>
 *     <li>Last survivor standing in the void wins!</li>
 * </ul>
 */
public final class MakersWarsGame implements FinlandiaGame {

    public static final int DEFAULT_BUDGET = 1000;

    public record KitItem(String id, String name, Item icon, int amount, int cost, String special) {}

    private static List<KitItem> catalogCache;

    public static List<KitItem> getCatalog() {
        if (catalogCache == null) {
            catalogCache = List.of(
                    // Weapons
                    new KitItem("iron_sword", "Iron Sword", Items.IRON_SWORD, 1, 120, ""),
                    new KitItem("diamond_sword", "Diamond Sword", Items.DIAMOND_SWORD, 1, 260, ""),
                    new KitItem("kb_stick", "Knockback II Stick", Items.STICK, 1, 160, "kb2"),
                    new KitItem("bow", "Bow (Power I) + 16 Arrows", Items.BOW, 1, 160, "bow"),
                    new KitItem("crossbow", "Quick Crossbow + 16 Arrows", Items.CROSSBOW, 1, 180, "crossbow"),
                    // Armor
                    new KitItem("iron_helm", "Iron Helmet", Items.IRON_HELMET, 1, 80, ""),
                    new KitItem("iron_chest", "Iron Chestplate", Items.IRON_CHESTPLATE, 1, 140, ""),
                    new KitItem("iron_legs", "Iron Leggings", Items.IRON_LEGGINGS, 1, 120, ""),
                    new KitItem("iron_boots", "Iron Boots", Items.IRON_BOOTS, 1, 80, ""),
                    new KitItem("dia_chest", "Diamond Chestplate", Items.DIAMOND_CHESTPLATE, 1, 260, ""),
                    new KitItem("dia_boots", "Diamond Boots", Items.DIAMOND_BOOTS, 1, 150, ""),
                    // Blocks & Mobility
                    new KitItem("stone_bricks", "32x Stone Bricks", Items.STONE_BRICKS, 32, 60, ""),
                    new KitItem("oak_planks", "32x Oak Planks", Items.OAK_PLANKS, 32, 60, ""),
                    new KitItem("ender_pearl", "Ender Pearl", Items.ENDER_PEARL, 1, 180, ""),
                    new KitItem("water", "Water Bucket", Items.WATER_BUCKET, 1, 70, ""),
                    new KitItem("lava", "Lava Bucket", Items.LAVA_BUCKET, 1, 110, ""),
                    // Utility & Mobs
                    new KitItem("gapple", "2x Golden Apple", Items.GOLDEN_APPLE, 2, 110, ""),
                    new KitItem("tnt", "2x TNT", Items.TNT, 2, 100, ""),
                    new KitItem("snowballs", "16x Snowballs", Items.SNOWBALL, 16, 60, ""),
                    new KitItem("blaze_orb", "Summon Blaze Orb", Items.BLAZE_POWDER, 1, 170, "mob_blaze"),
                    new KitItem("skeleton_orb", "Summon Skeleton Orb", Items.BONE, 1, 120, "mob_skeleton")
            );
        }
        return catalogCache;
    }

    private static final class PlayerKit {
        int remainingPoints = DEFAULT_BUDGET;
        final List<KitItem> selected = new ArrayList<>();
    }

    private final PlayerStateStore playerStates;
    private final Set<UUID> participants = new LinkedHashSet<>();
    private final Set<UUID> alive = new LinkedHashSet<>();
    private final Map<UUID, PlayerKit> kits = new HashMap<>();
    private final Set<BlockPos> placedBlocks = new HashSet<>();

    private boolean active = false;
    private boolean ending = false;
    private int endingSeconds = 0;
    private int elapsedSeconds = 0;
    private long tickCount = 0L;

    public MakersWarsGame(PlayerStateStore playerStates) {
        this.playerStates = playerStates;
    }

    @Override
    public String id() {
        return "makerswars";
    }

    @Override
    public String displayName() {
        return "Makers Wars II";
    }

    @Override
    public String shortDescription() {
        return "Realms custom-kit SkyWars in the void!";
    }

    @Override
    public List<String> menuLore() {
        return List.of(
                "Spend 1,000 Points to build your own Kit!",
                "Weapons, Armor, Lava, Ender Pearls & Mob Orbs",
                "Pure Void Sky Islands — Last Survivor Wins!"
        );
    }

    @Override
    public Item menuIcon() {
        return Items.GOLDEN_SWORD;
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
            player.sendSystemMessage(Component.literal("Makers Wars II is already active!").withStyle(ChatFormatting.RED));
            return false;
        }
        ServerLevel level = FinlandiaWorlds.getVoidLevel(server);
        buildArena(level);

        playerStates.captureIfAbsent(player);
        playerStates.prepareClean(player, GameType.ADVENTURE);
        BlockPos c = FinlandiaWorlds.MAKERS_WARS_CENTER;
        player.teleportTo(level, c.getX() + 0.5, c.getY() + 26.0, c.getZ() + 0.5, Set.of(), 0.0f, 0.0f, true);

        participants.add(player.getUUID());
        kits.put(player.getUUID(), new PlayerKit());
        HubItems.giveWaitingLobbyHotbar(
                player,
                "Makers Wars II",
                HubItems.createConfigItem(Items.CHEST, "Build Your Kit (1000 pts)", "Spend points to design your custom SkyWars loadout!")
        );
        SoundHelper.play(player, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f, 1.2f);
        player.sendSystemMessage(Component.literal("Joined Makers Wars II! Right-click the ")
                .withStyle(ChatFormatting.GOLD)
                .append(Component.literal("Kit Chest").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
                .append(Component.literal(" to spend 1,000 pts, then click ").withStyle(ChatFormatting.GOLD))
                .append(Component.literal("★ Start").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)));
        return true;
    }

    @Override
    public void leave(ServerPlayer player, MinecraftServer server, boolean silent) {
        if (!participants.remove(player.getUUID())) {
            return;
        }
        alive.remove(player.getUUID());
        kits.remove(player.getUUID());
        playerStates.restore(player, server);
        if (active) {
            checkWinCondition(server);
        }
    }

    @Override
    public void openLobbyConfig(ServerPlayer player) {
        PlayerKit kit = kits.computeIfAbsent(player.getUUID(), k -> new PlayerKit());
        KitBuilderMenu.open(player, kit);
        SoundHelper.play(player, SoundEvents.UI_BUTTON_CLICK, 0.7f, 1.2f);
    }

    @Override
    public boolean startFromLobby(ServerPlayer starter, MinecraftServer server) {
        if (active || participants.isEmpty()) {
            return false;
        }
        ServerLevel level = FinlandiaWorlds.getVoidLevel(server);
        buildArena(level);
        clearLobbyBox(level);

        active = true;
        ending = false;
        elapsedSeconds = 0;
        placedBlocks.clear();
        alive.clear();
        alive.addAll(participants);

        List<Vec3> spawns = getIslandSpawns();
        List<ServerPlayer> online = getOnline(server);
        for (int i = 0; i < online.size(); i++) {
            ServerPlayer p = online.get(i);
            playerStates.prepareClean(p, GameType.SURVIVAL);
            Vec3 sp = spawns.get(i % spawns.size());
            p.teleportTo(level, sp.x, sp.y, sp.z, Set.of(), 0.0f, 0.0f, true);
            giveBuiltKit(p, kits.getOrDefault(p.getUUID(), new PlayerKit()));
            SoundHelper.sendTitle(
                    p,
                    Component.literal("MAKERS WARS II").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.literal("Last player standing wins!").withStyle(ChatFormatting.YELLOW),
                    5, 45, 10
            );
            SoundHelper.play(p, SoundEvents.PLAYER_LEVELUP, 0.9f, 1.15f);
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
        }

        int voidY = FinlandiaWorlds.MAKERS_WARS_CENTER.getY() - 18;
        for (ServerPlayer p : getOnline(server)) {
            if (!alive.contains(p.getUUID())) {
                continue;
            }
            if (p.getY() < voidY) {
                eliminatePlayer(p, server, "fell into the void");
            }
        }
    }

    @Override
    public InteractionResult onUseBlock(ServerPlayer player, InteractionHand hand, BlockHitResult hit) {
        if (!active || !alive.contains(player.getUUID())) {
            return InteractionResult.FAIL;
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof BlockItem) {
            BlockPos placePos = player.level().getBlockState(hit.getBlockPos()).canBeReplaced()
                    ? hit.getBlockPos()
                    : hit.getBlockPos().relative(hit.getDirection());
            placedBlocks.add(placePos.immutable());
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult onUseItem(ServerPlayer player, InteractionHand hand) {
        if (!active || !alive.contains(player.getUUID())) {
            return InteractionResult.PASS;
        }
        ItemStack stack = player.getItemInHand(hand);
        String tag = HubItems.getItemId(stack);
        if (tag.equals("mob_blaze") || tag.equals("mob_skeleton")) {
            ServerLevel level = FinlandiaWorlds.getVoidLevel(player.level().getServer());
            stack.shrink(1);
            Vec3 ahead = player.position().add(player.getLookAngle().scale(2.0));
            Mob mob = tag.equals("mob_blaze")
                    ? EntityTypes.BLAZE.create(level, EntitySpawnReason.COMMAND)
                    : EntityTypes.SKELETON.create(level, EntitySpawnReason.COMMAND);
            if (mob != null) {
                mob.setPos(ahead.x, ahead.y + 0.5, ahead.z);
                mob.addTag("finlandia_mw_entity");
                level.addFreshEntity(mob);
            }
            SoundHelper.play(player, SoundEvents.EVOKER_CAST_SPELL, 0.9f, 1.2f);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean onBeforeBlockBreak(ServerPlayer player, BlockPos pos) {
        return active && alive.contains(player.getUUID());
    }

    @Override
    public boolean onAllowDamage(ServerPlayer victim, DamageSource source, float amount) {
        if (!active || !alive.contains(victim.getUUID())) {
            return false;
        }
        if (amount >= victim.getHealth()) {
            String cause = source.getEntity() instanceof ServerPlayer sp
                    ? "was eliminated by " + sp.getName().getString()
                    : "was eliminated";
            eliminatePlayer(victim, victim.level().getServer(), cause);
            return false;
        }
        return true;
    }

    @Override
    public ServerHudSyncPayload buildHudPayload(ServerPlayer viewer, int totalOnline) {
        PlayerKit kit = kits.get(viewer.getUUID());
        List<String> lines = new ArrayList<>();
        if (!active) {
            lines.add("§bKit Points Left: §e" + (kit != null ? kit.remainingPoints : DEFAULT_BUDGET));
            lines.add("§7Items Picked: §f" + (kit != null ? kit.selected.size() : 0));
            lines.add("§aRight-click ★ Start Star!");
            return ServerHudSyncPayload.minigame(FinlandiaMod.SERVER_NAME, FinlandiaMod.getModVersion(),
                    totalOnline, "MAKERS WARS II", "Kit Phase", lines);
        }
        lines.add("§7Alive: §a" + alive.size() + "§8/§f" + participants.size());
        lines.add("§7Time: §e" + String.format("%d:%02d", elapsedSeconds / 60, elapsedSeconds % 60));
        return ServerHudSyncPayload.minigame(FinlandiaMod.SERVER_NAME, FinlandiaMod.getModVersion(),
                totalOnline, "MAKERS WARS II", "FIGHT!", lines);
    }

    private void eliminatePlayer(ServerPlayer victim, MinecraftServer server, String reason) {
        alive.remove(victim.getUUID());
        playerStates.prepareClean(victim, GameType.SPECTATOR);
        BlockPos c = FinlandiaWorlds.MAKERS_WARS_CENTER;
        victim.teleportTo(FinlandiaWorlds.getVoidLevel(server), c.getX() + 0.5, c.getY() + 14.0, c.getZ() + 0.5,
                Set.of(), 0.0f, 35.0f, true);
        broadcast(server, Component.literal(victim.getName().getString()).withStyle(ChatFormatting.RED)
                .append(Component.literal(" " + reason + "!").withStyle(ChatFormatting.GRAY)));
        SoundHelper.playAll(getOnline(server), SoundEvents.LIGHTNING_BOLT_THUNDER, 0.5f, 1.2f);
        checkWinCondition(server);
    }

    private void checkWinCondition(MinecraftServer server) {
        if (ending) {
            return;
        }
        if (participants.size() >= 2 && alive.size() == 1) {
            UUID winnerId = alive.iterator().next();
            ServerPlayer winner = server.getPlayerList().getPlayer(winnerId);
            String name = winner != null ? winner.getName().getString() : "Survivor";
            ending = true;
            endingSeconds = 6;
            SoundHelper.sendTitleAll(
                    getOnline(server),
                    Component.literal("VICTORY!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.literal(name + " wins Makers Wars II!").withStyle(ChatFormatting.YELLOW),
                    5, 80, 15
            );
            SoundHelper.playAll(getOnline(server), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
        } else if (alive.isEmpty()) {
            resetGame(server);
        }
    }

    private void giveBuiltKit(ServerPlayer player, PlayerKit kit) {
        if (kit.selected.isEmpty()) {
            // Sensible starter kit if player didn't open the Kit Builder
            player.getInventory().add(new ItemStack(Items.STONE_SWORD));
            player.getInventory().add(new ItemStack(Items.STONE_BRICKS, 32));
            player.getInventory().add(new ItemStack(Items.GOLDEN_APPLE, 1));
            return;
        }
        for (KitItem item : kit.selected) {
            ItemStack stack;
            if (item.special().equals("kb2")) {
                stack = new ItemStack(Items.STICK);
                BedWarsShopCatalog.tryEnchant(player, stack, Enchantments.KNOCKBACK, 2);
            } else if (item.special().equals("bow")) {
                stack = new ItemStack(Items.BOW);
                BedWarsShopCatalog.tryEnchant(player, stack, Enchantments.POWER, 1);
                player.getInventory().add(new ItemStack(Items.ARROW, 16));
            } else if (item.special().equals("crossbow")) {
                stack = new ItemStack(Items.CROSSBOW);
                BedWarsShopCatalog.tryEnchant(player, stack, Enchantments.QUICK_CHARGE, 2);
                player.getInventory().add(new ItemStack(Items.ARROW, 16));
            } else if (item.special().startsWith("mob_")) {
                stack = HubItems.tagged(item.icon(), item.special(),
                        Component.literal(item.name()).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GOLD)),
                        List.of(Component.literal("Right-click to summon in battle!").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY))));
            } else {
                stack = new ItemStack(item.icon(), item.amount());
            }
            player.getInventory().add(stack);
        }
    }

    private void buildArena(ServerLevel level) {
        BlockPos c = FinlandiaWorlds.MAKERS_WARS_CENTER;
        // Waiting platform overhead
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                boolean rim = Math.abs(dx) == 5 || Math.abs(dz) == 5;
                level.setBlock(c.offset(dx, 25, dz),
                        (rim ? Blocks.STONE_BRICKS : Blocks.STAINED_GLASS.white()).defaultBlockState(), Block.UPDATE_CLIENTS);
                for (int dy = 1; dy <= 3; dy++) {
                    level.setBlock(c.offset(dx, 25 + dy, dz),
                            rim ? Blocks.STAINED_GLASS.lightGray().defaultBlockState() : Blocks.AIR.defaultBlockState(),
                            Block.UPDATE_CLIENTS);
                }
            }
        }

        // Central Mid Sky Island (radius 8)
        buildStoneDisk(level, c, 8, Blocks.POLISHED_ANDESITE, Blocks.STONE_BRICKS);
        level.setBlock(c.above(), Blocks.ENCHANTING_TABLE.defaultBlockState(), Block.UPDATE_CLIENTS);

        // 4 Outer Sky Islands (28 blocks N/E/S/W)
        int[][] offsets = {{0, -28}, {28, 0}, {0, 28}, {-28, 0}};
        for (int[] off : offsets) {
            buildStoneDisk(level, c.offset(off[0], 0, off[1]), 5, Blocks.SMOOTH_STONE, Blocks.STONE_BRICKS);
        }
    }

    private void clearLobbyBox(ServerLevel level) {
        BlockPos c = FinlandiaWorlds.MAKERS_WARS_CENTER;
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                for (int dy = 0; dy <= 3; dy++) {
                    level.setBlock(c.offset(dx, 25 + dy, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private void buildStoneDisk(ServerLevel level, BlockPos center, int radius, Block top, Block border) {
        for (int dy = -3; dy <= 0; dy++) {
            int r = Math.max(1, radius + dy);
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > r + 0.3) {
                        continue;
                    }
                    Block b = dy == 0 ? (d > r - 1.1 ? border : top) : (dy == -1 ? Blocks.STONE : Blocks.COBBLESTONE);
                    level.setBlock(center.offset(dx, dy, dz), b.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private List<Vec3> getIslandSpawns() {
        BlockPos c = FinlandiaWorlds.MAKERS_WARS_CENTER;
        return List.of(
                new Vec3(c.getX() + 0.5, c.getY() + 1.0, c.getZ() - 27.5),
                new Vec3(c.getX() + 28.5, c.getY() + 1.0, c.getZ() + 0.5),
                new Vec3(c.getX() + 0.5, c.getY() + 1.0, c.getZ() + 28.5),
                new Vec3(c.getX() - 27.5, c.getY() + 1.0, c.getZ() + 0.5)
        );
    }

    private void resetGame(MinecraftServer server) {
        ServerLevel level = FinlandiaWorlds.getVoidLevel(server);
        for (BlockPos bp : placedBlocks) {
            level.setBlock(bp, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        placedBlocks.clear();
        BlockPos c = FinlandiaWorlds.MAKERS_WARS_CENTER;
        AABB box = new AABB(c.getX() - 45, c.getY() - 25, c.getZ() - 45, c.getX() + 45, c.getY() + 35, c.getZ() + 45);
        for (Entity e : level.getEntities((Entity) null, box, ent -> ent.entityTags().contains("finlandia_mw_entity"))) {
            e.discard();
        }
        for (ServerPlayer p : getOnline(server)) {
            playerStates.restore(p, server);
        }
        participants.clear();
        alive.clear();
        kits.clear();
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

    // --- 1,000-Point Custom Kit Builder GUI ---

    private static final class KitBuilderMenu extends ChestMenu {
        private final SimpleContainer container;
        private final ServerPlayer viewer;
        private final PlayerKit kit;
        private final Map<Integer, KitItem> slotItems = new HashMap<>();

        private KitBuilderMenu(int id, Inventory inv, SimpleContainer container, ServerPlayer viewer, PlayerKit kit) {
            super(MenuType.GENERIC_9x6, id, inv, container, 6);
            this.container = container;
            this.viewer = viewer;
            this.kit = kit;
            populate();
        }

        static void open(ServerPlayer player, PlayerKit kit) {
            player.openMenu(new SimpleMenuProvider(
                    (syncId, inv, p) -> new KitBuilderMenu(syncId, inv, new SimpleContainer(54), player, kit),
                    Component.literal("Makers Wars II — Kit Builder").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
            ));
        }

        private void populate() {
            container.clearContent();
            slotItems.clear();

            // Header info item showing remaining points
            ItemStack pts = new ItemStack(Items.NETHER_STAR);
            pts.set(DataComponents.CUSTOM_NAME, Component.literal("Points Remaining: " + kit.remainingPoints + " / " + DEFAULT_BUDGET)
                    .withStyle(s -> s.withItalic(false).withColor(ChatFormatting.AQUA).withBold(true)));
            pts.set(DataComponents.LORE, new ItemLore(List.of(
                    Component.literal("Items in Kit: " + kit.selected.size()).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY))
            )));
            container.setItem(4, pts);

            int[] slots = {
                    10, 11, 12, 13, 14, 15, 16,
                    19, 20, 21, 22, 23, 24, 25,
                    28, 29, 30, 31, 32, 33, 34
            };
            List<KitItem> catalog = getCatalog();
            for (int i = 0; i < catalog.size() && i < slots.length; i++) {
                KitItem item = catalog.get(i);
                slotItems.put(slots[i], item);
                boolean afford = kit.remainingPoints >= item.cost();
                ItemStack icon = new ItemStack(item.icon(), Math.min(64, item.amount()));
                icon.set(DataComponents.CUSTOM_NAME, Component.literal(item.name())
                        .withStyle(s -> s.withItalic(false).withColor(afford ? ChatFormatting.GREEN : ChatFormatting.RED)));
                icon.set(DataComponents.LORE, new ItemLore(List.of(
                        Component.literal("Cost: " + item.cost() + " pts").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GOLD)),
                        Component.literal(afford ? "Click to add to kit!" : "Not enough points!")
                                .withStyle(s -> s.withItalic(false).withColor(afford ? ChatFormatting.YELLOW : ChatFormatting.RED))
                )));
                container.setItem(slots[i], icon);
            }

            // Reset Kit button
            ItemStack reset = new ItemStack(Items.BARRIER);
            reset.set(DataComponents.CUSTOM_NAME, Component.literal("Reset Kit (Refund All Points)")
                    .withStyle(s -> s.withItalic(false).withColor(ChatFormatting.RED).withBold(true)));
            container.setItem(49, reset);

            broadcastChanges();
        }

        @Override
        public void clicked(int slotId, int buttonNum, ContainerInput input, Player player) {
            if (slotId < 0 || slotId >= 54) {
                if (input == ContainerInput.QUICK_MOVE || input == ContainerInput.SWAP) {
                    broadcastChanges();
                    return;
                }
                super.clicked(slotId, buttonNum, input, player);
                return;
            }
            if (slotId == 49) {
                kit.selected.clear();
                kit.remainingPoints = DEFAULT_BUDGET;
                SoundHelper.play(viewer, SoundEvents.UI_BUTTON_CLICK, 0.8f, 0.8f);
                populate();
                return;
            }
            KitItem item = slotItems.get(slotId);
            if (item != null) {
                if (kit.remainingPoints < item.cost()) {
                    SoundHelper.play(viewer, SoundEvents.VILLAGER_NO, 0.9f, 1.0f);
                } else {
                    kit.remainingPoints -= item.cost();
                    kit.selected.add(item);
                    SoundHelper.play(viewer, SoundEvents.NOTE_BLOCK_PLING, 0.9f, 1.8f);
                }
                populate();
            }
        }

        @Override
        public ItemStack quickMoveStack(Player player, int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }
    }
}
