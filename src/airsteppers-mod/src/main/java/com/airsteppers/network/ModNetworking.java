package com.airsteppers.network;

import com.airsteppers.AirSteppersMod;
import com.airsteppers.logic.AirMovementHandler;
import com.airsteppers.logic.AirPlayerData;
import com.airsteppers.registry.ModAttachments;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetworking {
    public static final int ACTION_DOUBLE_JUMP = 1;
    public static final int ACTION_START_FLOAT = 2;
    public static final int ACTION_START_ROCKET = 3;
    public static final int ACTION_STOP_FLIGHT = 4;
    public static final int ACTION_FIRE_BLAST = 5;
    public static final int ACTION_FIRE_SLICE = 6;
    public static final int ACTION_SET_CHARGE = 7;
    public static final int ACTION_START_TENDRIL = 8;
    public static final int ACTION_UPDATE_TENDRIL_LENGTH = 9;
    public static final int ACTION_RELEASE_TENDRIL = 10;
    public static final int ACTION_THROW_GRABBED = 11;
    public static final int ACTION_TOGGLE_MONSTER = 12;
    public static final int ACTION_UPDATE_BANKING = 13;

    private ModNetworking() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(AirSteppersMod.MOD_ID).versioned("1");
        registrar.playToServer(C2SAirActionPayload.TYPE, C2SAirActionPayload.STREAM_CODEC, ModNetworking::handleClientAction);
        registrar.playToClient(S2CSyncAirStatePayload.TYPE, S2CSyncAirStatePayload.STREAM_CODEC, ModNetworking::handleSyncState);
    }

    public static void sendToServer(int action, float value) {
        PacketDistributor.sendToServer(new C2SAirActionPayload(action, value));
    }

    public static void syncToTrackingAndSelf(ServerPlayer player) {
        AirPlayerData data = player.getData(ModAttachments.AIR_DATA);
        S2CSyncAirStatePayload payload = S2CSyncAirStatePayload.from(player.getId(), data);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, payload);
    }

    public static void syncToPlayer(ServerPlayer viewer, ServerPlayer subject) {
        AirPlayerData data = subject.getData(ModAttachments.AIR_DATA);
        PacketDistributor.sendToPlayer(viewer, S2CSyncAirStatePayload.from(subject.getId(), data));
    }

    private static void handleClientAction(C2SAirActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer sp) {
                AirMovementHandler.handleClientAction(sp, payload.action(), payload.value());
            }
        });
    }

    private static void handleSyncState(S2CSyncAirStatePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player local = context.player();
            if (local == null || local.level() == null) return;
            Entity target = local.level().getEntity(payload.entityId());
            if (target instanceof Player p) {
                AirPlayerData data = p.getData(ModAttachments.AIR_DATA);
                payload.applyTo(data);
            }
        });
    }

    public record C2SAirActionPayload(int action, float value) implements CustomPacketPayload {
        public static final Type<C2SAirActionPayload> TYPE =
                new Type<>(AirSteppersMod.id("air_action"));

        public static final StreamCodec<FriendlyByteBuf, C2SAirActionPayload> STREAM_CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.action);
                    buf.writeFloat(p.value);
                },
                buf -> new C2SAirActionPayload(buf.readVarInt(), buf.readFloat())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record S2CSyncAirStatePayload(
            int entityId,
            int flightState,
            int airJumpsUsed,
            boolean monsterActive,
            float monsterEnergy,
            int leftChargeTicks,
            boolean tendrilActive,
            float tendrilLength,
            int grabbedEntityId,
            int chokeTicks,
            float soulHandProgress,
            int grabbedBlockStateId,
            double tipX,
            double tipY,
            double tipZ,
            float bankingRoll
    ) implements CustomPacketPayload {
        public static final Type<S2CSyncAirStatePayload> TYPE =
                new Type<>(AirSteppersMod.id("sync_air_state"));

        public static final StreamCodec<FriendlyByteBuf, S2CSyncAirStatePayload> STREAM_CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.entityId);
                    buf.writeByte(p.flightState);
                    buf.writeByte(p.airJumpsUsed);
                    buf.writeBoolean(p.monsterActive);
                    buf.writeFloat(p.monsterEnergy);
                    buf.writeVarInt(p.leftChargeTicks);
                    buf.writeBoolean(p.tendrilActive);
                    buf.writeFloat(p.tendrilLength);
                    buf.writeVarInt(p.grabbedEntityId);
                    buf.writeVarInt(p.chokeTicks);
                    buf.writeFloat(p.soulHandProgress);
                    buf.writeVarInt(p.grabbedBlockStateId);
                    buf.writeDouble(p.tipX);
                    buf.writeDouble(p.tipY);
                    buf.writeDouble(p.tipZ);
                    buf.writeFloat(p.bankingRoll);
                },
                buf -> new S2CSyncAirStatePayload(
                        buf.readVarInt(),
                        buf.readByte(),
                        buf.readByte(),
                        buf.readBoolean(),
                        buf.readFloat(),
                        buf.readVarInt(),
                        buf.readBoolean(),
                        buf.readFloat(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readFloat(),
                        buf.readVarInt(),
                        buf.readDouble(),
                        buf.readDouble(),
                        buf.readDouble(),
                        buf.readFloat()
                )
        );

        public static S2CSyncAirStatePayload from(int entityId, AirPlayerData d) {
            return new S2CSyncAirStatePayload(
                    entityId,
                    d.flightState,
                    d.airJumpsUsed,
                    d.monsterActive,
                    d.monsterEnergy,
                    d.leftChargeTicks,
                    d.tendrilActive,
                    d.tendrilLength,
                    d.grabbedEntityId,
                    d.chokeTicks,
                    d.soulHandProgress,
                    d.grabbedBlockStateId,
                    d.tendrilTipX,
                    d.tendrilTipY,
                    d.tendrilTipZ,
                    d.bankingRoll
            );
        }

        public void applyTo(AirPlayerData d) {
            d.flightState = flightState;
            d.airJumpsUsed = airJumpsUsed;
            d.monsterActive = monsterActive;
            d.monsterEnergy = monsterEnergy;
            d.leftChargeTicks = leftChargeTicks;
            d.tendrilActive = tendrilActive;
            d.tendrilLength = tendrilLength;
            d.grabbedEntityId = grabbedEntityId;
            d.chokeTicks = chokeTicks;
            d.soulHandProgress = soulHandProgress;
            d.grabbedBlockStateId = grabbedBlockStateId;
            d.tendrilTipX = tipX;
            d.tendrilTipY = tipY;
            d.tendrilTipZ = tipZ;
            d.bankingRoll = bankingRoll;
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
