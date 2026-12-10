package com.starkarmory.network;

import com.starkarmory.suit.SuitState;
import com.starkarmory.suit.SuitStateManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraftforge.event.network.CustomPayloadEvent;

/**
 * Server -> Client state sync packet broadcasting any player's active SuitState to tracking clients.
 */
public record SuitSyncPacket(int entityId, SuitState state) {
    public static final StreamCodec<RegistryFriendlyByteBuf, SuitSyncPacket> STREAM_CODEC = StreamCodec.of(
            (buf, pkt) -> {
                buf.writeVarInt(pkt.entityId);
                pkt.state.write(buf);
            },
            buf -> new SuitSyncPacket(buf.readVarInt(), SuitState.read(buf))
    );

    public static void handle(SuitSyncPacket pkt, CustomPayloadEvent.Context ctx) {
        SuitStateManager.putClient(pkt.entityId, pkt.state);
    }
}
