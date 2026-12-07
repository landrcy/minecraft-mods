package io.github.landrcy.finlandia.games.missilewars;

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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
 * <b>Missile Wars</b> (Realms classic by SethBling &amp; Cubehamster, rebuilt natively for MC 26.3):
 * <ul>
 *     <li>Red vs Blue void chasm arena — launch flying Slime/Honey + TNT missiles across the void!</li>
 *     <li>Zero redstone breakage on 26.3: missiles physically advance block-by-block, carry riding players, and detonate on impact!</li>
 *     <li>Blow up the enemy team's glowing Nether Portal to win!</li>
 * </ul>
 */
public final class MissileWarsGame implements FinlandiaGame {

    public enum Side {
        RED("Red", ChatFormatting.RED, 0xDC2626, 1),   // Launches toward +Z
        BLUE("Blue", ChatFormatting.BLUE, 0x2563EB, -1); // Launches toward -Z

        final String name;
        final ChatFormatting color;
        final int rgb;
        final int dirZ;

        Side(String name, ChatFormatting color, int rgb, int dirZ) {
            this.name = name;
            this.color = color;
            this.rgb = rgb;
            this.dirZ = dirZ;
        }
    }

    private static final class ActiveMissile {
        final Side ownerSide;
        final int dirZ;
        final int moveEveryTicks;
        final int blastRadius;
        final Block bodyBlock;
        final int width;
        BlockPos nosePos;
        int ticksUntilStep;
        int stepsMoved = 0;

        ActiveMissile(Side ownerSide, BlockPos startNose, int moveEveryTicks, int blastRadius, Block bodyBlock, int width) {
            this.ownerSide = ownerSide;
            this.dirZ = ownerSide.dirZ;
            this.nosePos = startNose.immutable();
            this.moveEveryTicks = moveEveryTicks;
            this.blastRadius = blastRadius;
            this.bodyBlock = bodyBlock;
            this.width = width;
            this.ticksUntilStep = moveEveryTicks;
        }

        List<BlockPos> occupiedBlocks() {
            List<BlockPos> list = new ArrayList<>();
            for (int dx = -width; dx <= width; dx++) {
                list.add(nosePos.offset(dx, 0, 0));               // TNT warhead nose
                list.add(nosePos.offset(dx, 0, -dirZ));           // Slime/Honey body
                list.add(nosePos.offset(dx, 0, -dirZ * 2));       // Tail
            }
            return list;
        }
    }

    private final PlayerStateStore playerStates;
    private final Set<UUID> participants = new LinkedHashSet<>();
    private final Map<UUID, Side> teams = new HashMap<>();
    private final List<ActiveMissile> missiles = new ArrayList<>();

    private final List<BlockPos> redPortalBlocks = new ArrayList<>();
    private final List<BlockPos> bluePortalBlocks = new ArrayList<>();

    private boolean active = false;
    private boolean ending = false;
    private int endingSeconds = 0;
    private int elapsedSeconds = 0;
    private long tickCount = 0L;

    public MissileWarsGame(PlayerStateStore playerStates) {
        this.playerStates = playerStates;
    }

    @Override
    public String id() {
        return "missilewars";
    }

    @Override
    public String displayName() {
        return "Missile Wars";
    }

    @Override
    public String shortDescription() {
        return "Realms classic — launch flying TNT missiles to blow up the enemy portal!";
    }

    @Override
    public List<String> menuLore() {
        return List.of(
                "Tomahawk, Shieldbuster, Lightning & Juggernaut Missiles!",
                "Ride flying Slime/Honey TNT missiles across the void!",
                "First team to shatter the enemy Nether Portal wins!"
        );
    }

    @Override
    public Item menuIcon() {
        return Items.SLIME_BLOCK;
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
            player.sendSystemMessage(Component.literal("Missile Wars is already active!").withStyle(ChatFormatting.RED));
            return false;
        }
        ServerLevel level = FinlandiaWorlds.getVoidLevel(server);
        buildArena(level);

        playerStates.captureIfAbsent(player);
        playerStates.prepareClean(player, GameType.ADVENTURE);
        Side side = participants.size() % 2 == 0 ? Side.RED : Side.BLUE;
        teams.put(player.getUUID(), side);
        Vec3 sp = getSpawn(side);
        player.teleportTo(level, sp.x, sp.y, sp.z, Set.of(), side == Side.RED ? 0.0f : 180.0f, 0.0f, true);

        participants.add(player.getUUID());
        HubItems.giveWaitingLobbyHotbar(
                player,
                "Missile Wars",
                HubItems.createConfigItem(Items.WOOL.red(), "Switch Team (Red/Blue)", "Right-click to swap Red / Blue!")
        );
        SoundHelper.play(player, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f, 1.2f);
        return true;
    }

    @Override
    public void leave(ServerPlayer player, MinecraftServer server, boolean silent) {
        if (!participants.remove(player.getUUID())) {
            return;
        }
        teams.remove(player.getUUID());
        playerStates.restore(player, server);
        if (active && participants.isEmpty()) {
            resetGame(server);
        }
    }

    @Override
    public void openLobbyConfig(ServerPlayer player) {
        Side next = teams.getOrDefault(player.getUUID(), Side.RED) == Side.RED ? Side.BLUE : Side.RED;
        teams.put(player.getUUID(), next);
        SoundHelper.play(player, SoundEvents.UI_BUTTON_CLICK, 0.8f, 1.2f);
        player.sendSystemMessage(Component.literal("Missile Wars team: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(next.name).withStyle(next.color, ChatFormatting.BOLD)));
    }

    @Override
    public boolean startFromLobby(ServerPlayer starter, MinecraftServer server) {
        if (active || participants.isEmpty()) {
            return false;
        }
        ServerLevel level = FinlandiaWorlds.getVoidLevel(server);
        missiles.clear();
        buildArena(level);

        active = true;
        ending = false;
        elapsedSeconds = 0;

        for (ServerPlayer p : getOnline(server)) {
            Side side = teams.computeIfAbsent(p.getUUID(), k -> Side.RED);
            equipBaseKit(p, side, level);
            giveRandomMissileSupply(p);
            SoundHelper.sendTitle(
                    p,
                    Component.literal("MISSILE WARS").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                    Component.literal("Destroy the enemy Nether Portal!").withStyle(ChatFormatting.YELLOW),
                    5, 45, 10
            );
            SoundHelper.play(p, SoundEvents.PISTON_EXTEND, 0.9f, 1.0f);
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

        // Advance flying missiles across the void
        Iterator<ActiveMissile> it = missiles.iterator();
        while (it.hasNext()) {
            ActiveMissile m = it.next();
            m.ticksUntilStep--;
            if (m.ticksUntilStep > 0) {
                continue;
            }
            m.ticksUntilStep = m.moveEveryTicks;

            // Check if warhead was shot/broken by defenders!
            if (level.getBlockState(m.nosePos).isAir()) {
                clearMissileBlocks(level, m);
                it.remove();
                continue;
            }

            BlockPos nextNose = m.nosePos.offset(0, 0, m.dirZ);
            boolean hitSomething = false;
            for (int dx = -m.width; dx <= m.width; dx++) {
                if (!level.getBlockState(nextNose.offset(dx, 0, 0)).isAir()) {
                    hitSomething = true;
                    break;
                }
            }

            if (hitSomething || m.stepsMoved >= 72) {
                clearMissileBlocks(level, m);
                detonateMissile(level, nextNose, m.blastRadius, server);
                it.remove();
                continue;
            }

            // Carry players riding on top of the missile smoothly forward!
            for (ServerPlayer p : getOnline(server)) {
                if (Math.abs(p.getX() - (m.nosePos.getX() + 0.5)) <= m.width + 1.2
                        && Math.abs(p.getZ() - (m.nosePos.getZ() - m.dirZ + 0.5)) <= 2.2
                        && Math.abs(p.getY() - (m.nosePos.getY() + 1.0)) <= 1.2) {
                    p.teleportTo(level, p.getX(), p.getY(), p.getZ() + m.dirZ, Set.of(), p.getYRot(), p.getXRot(), false);
                }
            }

            // Erase old missile blocks and draw at next Z step
            clearMissileBlocks(level, m);
            m.nosePos = nextNose;
            m.stepsMoved++;
            placeMissileBlocks(level, m);
            level.sendParticles(ParticleTypes.SMOKE, m.nosePos.getX() + 0.5, m.nosePos.getY() + 0.5,
                    m.nosePos.getZ() - m.dirZ * 2.5, 4, 0.2, 0.2, 0.2, 0.02);
        }

        // Keep players alive & respawn if they fall into the void
        int voidY = FinlandiaWorlds.MISSILE_WARS_CENTER.getY() - 18;
        for (ServerPlayer p : getOnline(server)) {
            p.getFoodData().setFoodLevel(20);
            if (p.getY() < voidY) {
                Side side = teams.getOrDefault(p.getUUID(), Side.RED);
                equipBaseKit(p, side, level);
                SoundHelper.play(p, SoundEvents.PLAYER_HURT, 0.8f, 0.9f);
            }
        }

        // Supply drop every 8 seconds!
        if (tickCount % 20L == 0L) {
            elapsedSeconds++;
            if (elapsedSeconds % 8 == 0) {
                for (ServerPlayer p : getOnline(server)) {
                    giveRandomMissileSupply(p);
                }
            }
        }
    }

    @Override
    public InteractionResult onUseItem(ServerPlayer player, InteractionHand hand) {
        if (!active) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        String tag = HubItems.getItemId(held);
        if (tag.isEmpty()) {
            return InteractionResult.PASS;
        }
        ServerLevel level = FinlandiaWorlds.getVoidLevel(player.level().getServer());
        Side side = teams.getOrDefault(player.getUUID(), Side.RED);

        if (tag.equals("mw_shield")) {
            held.shrink(1);
            BlockPos front = player.blockPosition().offset(0, 1, side.dirZ * 3);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = -1; dy <= 2; dy++) {
                    BlockPos bp = front.offset(dx, dy, 0);
                    if (level.getBlockState(bp).isAir()) {
                        level.setBlock(bp,
                                (side == Side.RED ? Blocks.STAINED_GLASS.red() : Blocks.STAINED_GLASS.blue()).defaultBlockState(),
                                Block.UPDATE_CLIENTS);
                    }
                }
            }
            SoundHelper.play(player, SoundEvents.GLASS_PLACE, 1.0f, 1.2f);
            return InteractionResult.SUCCESS;
        }

        if (tag.startsWith("mw_missile_")) {
            held.shrink(1);
            BlockPos launchNose = player.blockPosition().offset(0, 1, side.dirZ * 4);
            ActiveMissile missile = switch (tag) {
                case "mw_missile_shieldbuster" -> new ActiveMissile(side, launchNose, 6, 4, Blocks.HONEY_BLOCK, 1);
                case "mw_missile_lightning" -> new ActiveMissile(side, launchNose, 3, 2, Blocks.SLIME_BLOCK, 0);
                case "mw_missile_juggernaut" -> new ActiveMissile(side, launchNose, 8, 5, Blocks.HONEY_BLOCK, 1);
                default -> new ActiveMissile(side, launchNose, 5, 3, Blocks.SLIME_BLOCK, 0); // Tomahawk
            };
            placeMissileBlocks(level, missile);
            missiles.add(missile);
            SoundHelper.playAll(getOnline(player.level().getServer()), SoundEvents.PISTON_EXTEND, 0.9f, 1.1f);
            SoundHelper.sendActionBar(player, Component.literal("Missile Launched!").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean onBeforeBlockBreak(ServerPlayer player, BlockPos pos) {
        return active; // Players can defuse incoming missiles or chop barriers
    }

    @Override
    public boolean onAllowDamage(ServerPlayer victim, DamageSource source, float amount) {
        if (!active) {
            return false;
        }
        if (source.getEntity() instanceof ServerPlayer attacker && teams.get(attacker.getUUID()) == teams.get(victim.getUUID())) {
            return false;
        }
        if (amount >= victim.getHealth()) {
            equipBaseKit(victim, teams.getOrDefault(victim.getUUID(), Side.RED),
                    FinlandiaWorlds.getVoidLevel(victim.level().getServer()));
            return false;
        }
        return true;
    }

    @Override
    public ServerHudSyncPayload buildHudPayload(ServerPlayer viewer, int totalOnline) {
        Side side = teams.getOrDefault(viewer.getUUID(), Side.RED);
        List<String> lines = new ArrayList<>();
        if (!active) {
            lines.add("§7Team: " + (side == Side.RED ? "§cRed" : "§9Blue"));
            lines.add("§aRight-click ★ Start Star!");
            return ServerHudSyncPayload.minigame(FinlandiaMod.SERVER_NAME, FinlandiaMod.getModVersion(),
                    totalOnline, "MISSILE WARS", "Waiting (" + participants.size() + ")", lines);
        }
        lines.add("§7Team: " + (side == Side.RED ? "§cRed" : "§9Blue"));
        lines.add("§eActive Missiles: §a" + missiles.size());
        lines.add("§7Time: §f" + String.format("%d:%02d", elapsedSeconds / 60, elapsedSeconds % 60));
        return ServerHudSyncPayload.minigame(FinlandiaMod.SERVER_NAME, FinlandiaMod.getModVersion(),
                totalOnline, "MISSILE WARS", "LAUNCH!", lines);
    }

    private void placeMissileBlocks(ServerLevel level, ActiveMissile m) {
        for (int dx = -m.width; dx <= m.width; dx++) {
            level.setBlock(m.nosePos.offset(dx, 0, 0), Blocks.TNT.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(m.nosePos.offset(dx, 0, -m.dirZ), m.bodyBlock.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(m.nosePos.offset(dx, 0, -m.dirZ * 2), Blocks.PISTON.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void clearMissileBlocks(ServerLevel level, ActiveMissile m) {
        for (BlockPos bp : m.occupiedBlocks()) {
            level.setBlock(bp, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void detonateMissile(ServerLevel level, BlockPos center, int radius, MinecraftServer server) {
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5,
                1, 0, 0, 0, 0);
        SoundHelper.playAll(getOnline(server), SoundEvents.GENERIC_EXPLODE, 0.9f, 0.95f);

        boolean redPortalHit = false;
        boolean bluePortalHit = false;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dy * dy + dz * dz > radius * radius) {
                        continue;
                    }
                    BlockPos bp = center.offset(dx, dy, dz);
                    if (redPortalBlocks.contains(bp)) {
                        redPortalHit = true;
                    }
                    if (bluePortalBlocks.contains(bp)) {
                        bluePortalHit = true;
                    }
                    Block b = level.getBlockState(bp).getBlock();
                    if (b != Blocks.AIR && b != Blocks.OBSIDIAN && b != Blocks.BEDROCK) {
                        level.setBlock(bp, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }

        if (redPortalHit) {
            concludeVictory(server, Side.BLUE, "Blue Team destroyed Red's Nether Portal!");
        } else if (bluePortalHit) {
            concludeVictory(server, Side.RED, "Red Team destroyed Blue's Nether Portal!");
        }
    }

    private void concludeVictory(MinecraftServer server, Side winner, String summary) {
        if (ending) {
            return;
        }
        ending = true;
        endingSeconds = 6;
        SoundHelper.sendTitleAll(
                getOnline(server),
                Component.literal(winner.name.toUpperCase() + " WINS!").withStyle(winner.color, ChatFormatting.BOLD),
                Component.literal(summary).withStyle(ChatFormatting.YELLOW),
                5, 80, 15
        );
        SoundHelper.playAll(getOnline(server), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
    }

    private void equipBaseKit(ServerPlayer p, Side side, ServerLevel level) {
        playerStates.prepareClean(p, GameType.SURVIVAL);
        Vec3 sp = getSpawn(side);
        p.teleportTo(level, sp.x, sp.y, sp.z, Set.of(), side == Side.RED ? 0.0f : 180.0f, 0.0f, true);

        ItemStack bow = new ItemStack(Items.BOW);
        bow.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        BedWarsShopCatalog.tryEnchant(p, bow, Enchantments.FLAME, 1);
        BedWarsShopCatalog.tryEnchant(p, bow, Enchantments.INFINITY, 1);
        p.getInventory().setItem(0, bow);
        p.getInventory().setItem(8, new ItemStack(Items.ARROW, 1));

        ItemStack helm = new ItemStack(Items.LEATHER_HELMET);
        helm.set(DataComponents.DYED_COLOR, new DyedItemColor(side.rgb));
        p.setItemSlot(EquipmentSlot.HEAD, helm);
    }

    private void giveRandomMissileSupply(ServerPlayer p) {
        int roll = p.level().getRandom().nextInt(5);
        ItemStack supply = switch (roll) {
            case 0 -> HubItems.tagged(Items.SLIME_BLOCK, "mw_missile_tomahawk",
                    Component.literal("Tomahawk Missile").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GREEN).withBold(true)),
                    List.of(Component.literal("Right-click to launch across the void!").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY))));
            case 1 -> HubItems.tagged(Items.HONEY_BLOCK, "mw_missile_shieldbuster",
                    Component.literal("Shieldbuster Missile").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GOLD).withBold(true)),
                    List.of(Component.literal("Wide heavy TNT warhead!").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY))));
            case 2 -> HubItems.tagged(Items.EMERALD_BLOCK, "mw_missile_lightning",
                    Component.literal("Lightning Missile").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.AQUA).withBold(true)),
                    List.of(Component.literal("Ultra-fast speed missile!").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY))));
            case 3 -> HubItems.tagged(Items.TNT, "mw_missile_juggernaut",
                    Component.literal("Juggernaut Missile").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.RED).withBold(true)),
                    List.of(Component.literal("Massive explosive platform!").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY))));
            default -> HubItems.tagged(Items.SNOWBALL, "mw_shield",
                    Component.literal("Barrier Shield Wall").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.YELLOW).withBold(true)),
                    List.of(Component.literal("Right-click to deploy a glass barrier!").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY))));
        };
        p.getInventory().add(supply);
        SoundHelper.play(p, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.5f, 1.4f);
    }

    private void buildArena(ServerLevel level) {
        redPortalBlocks.clear();
        bluePortalBlocks.clear();
        BlockPos c = FinlandiaWorlds.MISSILE_WARS_CENTER;

        // Clear the void chasm between Red (-30) and Blue (+30)
        for (int dx = -12; dx <= 12; dx++) {
            for (int dy = -4; dy <= 14; dy++) {
                for (int dz = -34; dz <= 34; dz++) {
                    BlockPos bp = c.offset(dx, dy, dz);
                    if (!level.getBlockState(bp).isAir()) {
                        level.setBlock(bp, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }

        // Red Base at Z = -28 (faces +Z)
        buildFortress(level, c.offset(0, 0, -28), Side.RED, redPortalBlocks);
        // Blue Base at Z = +28 (faces -Z)
        buildFortress(level, c.offset(0, 0, 28), Side.BLUE, bluePortalBlocks);
    }

    private void buildFortress(ServerLevel level, BlockPos base, Side side, List<BlockPos> portalOut) {
        Block glass = side == Side.RED ? Blocks.STAINED_GLASS.red() : Blocks.STAINED_GLASS.blue();
        // Stone launching deck
        for (int dx = -9; dx <= 9; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                level.setBlock(base.offset(dx, 0, dz), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        // Protective colored glass shield wall in front of portal
        for (int dx = -8; dx <= 8; dx++) {
            for (int dy = 1; dy <= 7; dy++) {
                level.setBlock(base.offset(dx, dy, side.dirZ * 2), glass.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        // Obsidian Nether Portal frame + purple stained-glass / portal target core behind deck
        int pz = -side.dirZ * 2;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = 1; dy <= 7; dy++) {
                boolean frame = Math.abs(dx) == 3 || dy == 1 || dy == 7;
                BlockPos bp = base.offset(dx, dy, pz);
                if (frame) {
                    level.setBlock(bp, Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS);
                } else {
                    level.setBlock(bp, Blocks.STAINED_GLASS.purple().defaultBlockState(), Block.UPDATE_CLIENTS);
                    portalOut.add(bp.immutable());
                }
            }
        }
    }

    private Vec3 getSpawn(Side side) {
        BlockPos c = FinlandiaWorlds.MISSILE_WARS_CENTER;
        return new Vec3(c.getX() + 0.5, c.getY() + 1.0, c.getZ() + (side == Side.RED ? -28.0 : 28.0));
    }

    private void resetGame(MinecraftServer server) {
        ServerLevel level = FinlandiaWorlds.getVoidLevel(server);
        missiles.clear();
        buildArena(level);
        for (ServerPlayer p : getOnline(server)) {
            playerStates.restore(p, server);
        }
        participants.clear();
        teams.clear();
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
