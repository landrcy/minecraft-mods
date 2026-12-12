package com.starkarmory.network;

import com.starkarmory.logic.SuitActionHandler;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.network.CustomPayloadEvent;

/**
 * Client -> Server action packet for all Iron Man keybinds, flight maneuvers, and weapon fires.
 */
public record SuitActionPacket(Action action, boolean flag) {
    public enum Action {
        TOGGLE_TRANSFORM,
        TOGGLE_MASK,
        TOGGLE_HOVER,
        SET_AIMING,
        FIRE_PRIMARY,
        SECONDARY_WEAPON,
        SET_BLOCKING,
        FLIGHT_START,
        FLIGHT_STOP,
        FLIGHT_BOOST,
        FLIGHT_DIVE,
        BARREL_ROLL_LEFT,
        BARREL_ROLL_RIGHT
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, SuitActionPacket> STREAM_CODEC = StreamCodec.of(
            (buf, pkt) -> {
                buf.writeByte(pkt.action.ordinal());
                buf.writeBoolean(pkt.flag);
            },
            buf -> {
                int ord = buf.readUnsignedByte();
                Action[] vals = Action.values();
                Action a = (ord < vals.length) ? vals[ord] : Action.TOGGLE_MASK;
                return new SuitActionPacket(a, buf.readBoolean());
            }
    );

    public static void handle(SuitActionPacket pkt, CustomPayloadEvent.Context ctx) {
        ServerPlayer sender = ctx.getSender();
        if (sender != null) {
            SuitActionHandler.handleAction(sender, pkt.action, pkt.flag);
        }
    }
}
