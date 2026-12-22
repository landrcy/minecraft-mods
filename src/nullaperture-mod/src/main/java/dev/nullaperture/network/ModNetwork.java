package dev.nullaperture.network;

import dev.nullaperture.NullApertureMod;
import dev.nullaperture.client.ClientStrikeDirector;
import dev.nullaperture.strike.StrikeSettings;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetwork {
    public static final int CUE_START = 1;
    public static final int CUE_DRONE = 2;
    public static final int CUE_VACUUM_SILENCE = 3;
    public static final int CUE_DETONATE = 4;
    public static final int CUE_FALLOUT = 5;
    public static final int CUE_END = 6;
    public static final int CUE_STOP_ALL = 7;
    public static final int CUE_SETTINGS_SYNC = 8;
    public static final int CUE_SEISMIC = 9;

    private ModNetwork() {}

    public record StrikeCuePayload(
            int cue,
            int strikeEntityId,
            double x,
            double y,
            double z,
            boolean terrainDamage,
            boolean knockback,
            boolean cinemaMode
    ) implements CustomPacketPayload {
        public static final Type<StrikeCuePayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(NullApertureMod.MOD_ID, "strike_cue"));

        public static final StreamCodec<ByteBuf, StrikeCuePayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public StrikeCuePayload decode(ByteBuf buf) {
                int cue = ByteBufCodecs.VAR_INT.decode(buf);
                int id = ByteBufCodecs.VAR_INT.decode(buf);
                double x = ByteBufCodecs.DOUBLE.decode(buf);
                double y = ByteBufCodecs.DOUBLE.decode(buf);
                double z = ByteBufCodecs.DOUBLE.decode(buf);
                boolean terrain = ByteBufCodecs.BOOL.decode(buf);
                boolean kb = ByteBufCodecs.BOOL.decode(buf);
                boolean cinema = ByteBufCodecs.BOOL.decode(buf);
                return new StrikeCuePayload(cue, id, x, y, z, terrain, kb, cinema);
            }

            @Override
            public void encode(ByteBuf buf, StrikeCuePayload p) {
                ByteBufCodecs.VAR_INT.encode(buf, p.cue);
                ByteBufCodecs.VAR_INT.encode(buf, p.strikeEntityId);
                ByteBufCodecs.DOUBLE.encode(buf, p.x);
                ByteBufCodecs.DOUBLE.encode(buf, p.y);
                ByteBufCodecs.DOUBLE.encode(buf, p.z);
                ByteBufCodecs.BOOL.encode(buf, p.terrainDamage);
                ByteBufCodecs.BOOL.encode(buf, p.knockback);
                ByteBufCodecs.BOOL.encode(buf, p.cinemaMode);
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(StrikeCuePayload.TYPE, StrikeCuePayload.STREAM_CODEC, ModNetwork::handleStrikeCueClient);
    }

    private static void handleStrikeCueClient(StrikeCuePayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            StrikeSettings.terrainDamage = payload.terrainDamage();
            StrikeSettings.knockback = payload.knockback();
            StrikeSettings.cinemaMode = payload.cinemaMode();
            ClientStrikeDirector.onServerCue(payload);
        });
    }

    public static void broadcastCue(ServerLevel level, int cue, int strikeId, double x, double y, double z) {
        StrikeCuePayload payload = new StrikeCuePayload(
                cue, strikeId, x, y, z,
                StrikeSettings.terrainDamage,
                StrikeSettings.knockback,
                StrikeSettings.cinemaMode
        );
        for (ServerPlayer player : level.players()) {
            if (cue == CUE_STOP_ALL || cue == CUE_SETTINGS_SYNC || player.distanceToSqr(x, y, z) <= 512.0 * 512.0) {
                PacketDistributor.sendToPlayer(player, payload);
            }
        }
    }
}
