package io.github.landrcy.finlandia;

import io.github.landrcy.finlandia.bedwars.BedWarsManager;
import io.github.landrcy.finlandia.command.FinlandiaCommands;
import io.github.landrcy.finlandia.network.ServerHudSyncPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common/Server entrypoint for Finlandia Minigames (Minecraft 26.3 Fabric).
 */
public final class FinlandiaMod implements ModInitializer {

    public static final String MOD_ID = "finlandia";
    public static final String SERVER_NAME = "finlandia";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static final BedWarsManager BED_WARS_MANAGER = new BedWarsManager();

    public static String getModVersion() {
        return FabricLoader.getInstance()
                .getModContainer(MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString())
                .orElse("1.0.0");
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    public static BedWarsManager getBedWarsManager() {
        return BED_WARS_MANAGER;
    }

    @Override
    public void onInitialize() {
        LOGGER.info("Initializing • {} • Minigames v{}", SERVER_NAME, getModVersion());

        // 1. Register Server -> Client HUD Sync Packet
        PayloadTypeRegistry.clientboundPlay().register(ServerHudSyncPayload.TYPE, ServerHudSyncPayload.CODEC);

        // 2. Register Brigadier Commands (/bw, /finlandia)
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                FinlandiaCommands.register(dispatcher, BED_WARS_MANAGER));

        // 3. Tick Loop & Server Lifecycle
        ServerTickEvents.END_SERVER_TICK.register(BED_WARS_MANAGER::tickServer);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> BED_WARS_MANAGER.shutdownAll());

        // 4. Connection Events -> Instant HUD sync + clean BedWars leave on disconnect
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                server.execute(() -> BED_WARS_MANAGER.syncHudToAll(server)));

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            BED_WARS_MANAGER.leaveArena(handler.player, false);
            server.execute(() -> BED_WARS_MANAGER.syncHudToAll(server));
        });

        // 5. Villager Shop Interception (blocks vanilla trading menu and opens custom ChestMenu GUI)
        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (level.isClientSide() || !(player instanceof ServerPlayer sp) || hand != InteractionHand.MAIN_HAND) {
                return InteractionResult.PASS;
            }
            return BED_WARS_MANAGER.onUseEntity(sp, entity);
        });

        // 6. Protect Shop Villagers & Holograms from being attacked
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
                return InteractionResult.PASS;
            }
            return BED_WARS_MANAGER.onAttackEntity(sp, entity);
        });

        // 7. Block Placement Protection (no blocks in spawn zones, near villagers, or on generators + auto-ignite TNT)
        UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
            if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
                return InteractionResult.PASS;
            }
            return BED_WARS_MANAGER.onUseBlock(sp, hand, hitResult);
        });

        // 8. Fireball Right-Click Launch
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
                return InteractionResult.PASS;
            }
            return BED_WARS_MANAGER.onUseItem(sp, hand);
        });

        // 9. Bed Destruction & Map Block Protection
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
            if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
                return true;
            }
            return BED_WARS_MANAGER.onBeforeBlockBreak(sp, pos);
        });

        // 10. Friendly Fire Protection, Combat Credit & Seamless Hypixel Spectator Respawn
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (!(entity instanceof ServerPlayer sp)) {
                return true;
            }
            return BED_WARS_MANAGER.onAllowDamage(sp, source, amount);
        });
    }
}
