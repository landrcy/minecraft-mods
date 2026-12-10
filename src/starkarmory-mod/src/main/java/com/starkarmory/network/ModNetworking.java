package com.starkarmory.network;

import com.starkarmory.StarkArmoryMod;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

public final class ModNetworking {
    private static SimpleChannel CHANNEL;

    public static void register() {
        if (CHANNEL != null) return;
        CHANNEL = ChannelBuilder.named(Identifier.fromNamespaceAndPath(StarkArmoryMod.MOD_ID, "main"))
                .networkProtocolVersion(1)
                .simpleChannel()
                .play()
                .serverbound()
                .addMain(SuitActionPacket.class, SuitActionPacket.STREAM_CODEC, SuitActionPacket::handle)
                .clientbound()
                .addMain(SuitSyncPacket.class, SuitSyncPacket.STREAM_CODEC, SuitSyncPacket::handle)
                .build();
    }

    public static void sendToServer(SuitActionPacket pkt) {
        if (CHANNEL != null) {
            CHANNEL.send(pkt, PacketDistributor.SERVER.noArg());
        }
    }

    public static void sendToPlayer(ServerPlayer player, SuitSyncPacket pkt) {
        if (CHANNEL != null) {
            CHANNEL.send(pkt, PacketDistributor.PLAYER.with(player));
        }
    }

    public static void sendToTrackingAndSelf(ServerPlayer player, SuitSyncPacket pkt) {
        if (CHANNEL != null) {
            CHANNEL.send(pkt, PacketDistributor.TRACKING_ENTITY_AND_SELF.with(player));
        }
    }

    private ModNetworking() {}
}
