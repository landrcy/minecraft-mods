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
    public static final int ACTION_AIR_JUMP = 1;
    public static final int ACTION_START_HOVER = 2;
    public static final int ACTION_LAUNCH_ROCKET = 3;
    public static final int ACTION_STOP_FLIGHT = 4;
    public static final int ACTION_FIRE_LANCE = 5;
    public static final int ACTION_FIRE_SLICE = 6;
    public static final int ACTION_SET_CHARGE = 7;
    public static final int ACTION_START_TENDRIL = 8;
    public static final int ACTION_UPDATE_TENDRIL_LENGTH = 9;
    public static final int ACTION_RELEASE_TENDRIL = 10;
    public static final int ACTION_THROW_GRABBED = 11;
    public static final int ACTION_TOGGLE_MONSTER = 12;
    public static final int ACTION_UPDATE_BANKING = 13;
    public static final int ACTION_Q_MONSTER_SURGE = 14;
    public static final int ACTION_Z_GALE_BLINK = 15;
    public static final int ACTION_X_CYCLONE_PULL = 16;
    public static final int ACTION_C_TEMPEST_BARRAGE = 17;
    public static final int ACTION_AIR_DASH = 18;

    private ModNetworking() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(AirSteppersMod.MOD_ID).versioned("3");
        registrar.playToServer(C2SAirActionPayload.TYPE, C2SAirActionPayload.STREAM_CODEC, ModNetworking::handleClientAction);
        registrar.playToClient(S2CSyncAirStatePayload.TYPE, S2CSyncAirStatePayload.STREAM_CODEC, ModNetworking::handleSyncState);
    }

    public static void sendToServer(int action, float value) {
        PacketDistributor.sendToServer(new C2SAirActionPayload(action, value, 0.0F, 0.0F, 0.0F));
    }

    public static void sendToServer(int action, float value, float vx, float vy, float vz) {
        PacketDistributor.sendToServer(new C2SAirActionPayload(action, value, vx, vy, vz));
    }

    public static void syncToTrackingAndSelf(ServerPlayer player) {
        AirPlayerData data = player.getData(ModAttachments.AIR_DATA);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, S2CSyncAirStatePayload.from(player.getId(), data));
    }

    public static void syncToPlayer(ServerPlayer viewer, ServerPlayer subject) {
        AirPlayerData data = subject.getData(ModAttachments.AIR_DATA);
        PacketDistributor.sendToPlayer(viewer, S2CSyncAirStatePayload.from(subject.getId(), data));
    }

    private static void handleClientAction(C2SAirActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer sp) {
                AirMovementHandler.handleClientAction(sp, payload.action(), payload.value(), payload.vx(), payload.vy(), payload.vz());
            }
        });
    }

    private static void handleSyncState(S2CSyncAirStatePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player local = context.player();
            if (local == null || local.level() == null) return;
            Entity target = local.level().getEntity(payload.entityId());
            if (target instanceof Player p) {
                payload.applyTo(p.getData(ModAttachments.AIR_DATA));
            }
        });
    }

    public record C2SAirActionPayload(int action, float value, float vx, float vy, float vz) implements CustomPacketPayload {
        public static final Type<C2SAirActionPayload> TYPE = new Type<>(AirSteppersMod.id("air_action"));
        public static final StreamCodec<FriendlyByteBuf, C2SAirActionPayload> STREAM_CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.action);
                    buf.writeFloat(p.value);
                    buf.writeFloat(p.vx);
                    buf.writeFloat(p.vy);
                    buf.writeFloat(p.vz);
                },
                buf -> new C2SAirActionPayload(buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record S2CSyncAirStatePayload(
            int entityId,
            int flightState,
            boolean monsterActive,
            float monsterEnergy,
            int ghostEmergeTicks,
            int qSurgeTicks,
            int castAnimType,
            int castAnimTicks,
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
        public static final Type<S2CSyncAirStatePayload> TYPE = new Type<>(AirSteppersMod.id("sync_air_state"));

        public static final StreamCodec<FriendlyByteBuf, S2CSyncAirStatePayload> STREAM_CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.entityId);
                    buf.writeByte(p.flightState);
                    buf.writeBoolean(p.monsterActive);
                    buf.writeFloat(p.monsterEnergy);
                    buf.writeVarInt(p.ghostEmergeTicks);
                    buf.writeVarInt(p.qSurgeTicks);
                    buf.writeVarInt(p.castAnimType);
                    buf.writeVarInt(p.castAnimTicks);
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
                        buf.readVarInt(), buf.readByte(), buf.readBoolean(), buf.readFloat(),
                        buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                        buf.readVarInt(), buf.readBoolean(), buf.readFloat(), buf.readVarInt(),
                        buf.readVarInt(), buf.readFloat(), buf.readVarInt(),
                        buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat()
                )
        );

        public static S2CSyncAirStatePayload from(int entityId, AirPlayerData d) {
            return new S2CSyncAirStatePayload(
                    entityId, d.flightState, d.monsterActive, d.monsterEnergy,
                    d.ghostEmergeTicks, d.qSurgeTicks, d.castAnimType, d.castAnimTicks,
                    d.leftChargeTicks, d.tendrilActive, d.tendrilLength, d.grabbedEntityId,
                    d.chokeTicks, d.soulHandProgress, d.grabbedBlockStateId,
                    d.tendrilTipX, d.tendrilTipY, d.tendrilTipZ, d.bankingRoll
            );
        }

        public void applyTo(AirPlayerData d) {
            d.flightState = flightState;
            d.monsterActive = monsterActive;
            d.monsterEnergy = monsterEnergy;
            d.ghostEmergeTicks = ghostEmergeTicks;
            d.qSurgeTicks = qSurgeTicks;
            d.castAnimType = castAnimType;
            d.castAnimTicks = castAnimTicks;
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
