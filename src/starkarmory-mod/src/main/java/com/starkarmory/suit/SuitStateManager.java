package com.starkarmory.suit;

import com.starkarmory.network.ModNetworking;
import com.starkarmory.network.SuitSyncPacket;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe manager for server-authoritative SuitStates and client-side render cache.
 */
public final class SuitStateManager {
    private static final Map<UUID, SuitState> SERVER_STATES = new ConcurrentHashMap<>();
    private static final Int2ObjectMap<SuitState> CLIENT_STATES = new Int2ObjectOpenHashMap<>();

    private SuitStateManager() {}

    public static SuitState getServer(Player player) {
        return SERVER_STATES.computeIfAbsent(player.getUUID(), k -> new SuitState());
    }

    public static void removeServer(UUID uuid) {
        SERVER_STATES.remove(uuid);
    }

    public static void syncToTracking(ServerPlayer player) {
        SuitState state = getServer(player);
        state.dirty = false;
        state.syncCooldown = 0;
        ModNetworking.sendToTrackingAndSelf(player, new SuitSyncPacket(player.getId(), state));
    }

    public static void syncToViewer(ServerPlayer subject, ServerPlayer viewer) {
        SuitState state = getServer(subject);
        ModNetworking.sendToPlayer(viewer, new SuitSyncPacket(subject.getId(), state));
    }

    public static void putClient(int entityId, SuitState incoming) {
        synchronized (CLIENT_STATES) {
            SuitState cur = CLIENT_STATES.get(entityId);
            if (cur == null) {
                cur = new SuitState();
                CLIENT_STATES.put(entityId, cur);
            }
            cur.copyFrom(incoming);
        }
    }

    public static SuitState getClient(int entityId) {
        synchronized (CLIENT_STATES) {
            return CLIENT_STATES.get(entityId);
        }
    }

    public static void clearClient() {
        synchronized (CLIENT_STATES) {
            CLIENT_STATES.clear();
        }
    }
}
