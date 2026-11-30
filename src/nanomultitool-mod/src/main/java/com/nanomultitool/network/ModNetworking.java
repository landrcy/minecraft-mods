package com.nanomultitool.network;

import com.nanomultitool.NanoMultiToolMod;
import com.nanomultitool.item.NanoMultiToolItem;
import com.nanomultitool.item.ToolForm;
import com.nanomultitool.registry.ModParticles;
import com.nanomultitool.registry.ModSounds;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.List;

public final class ModNetworking {
    public static final int ACT_MORPH_TARGET = 1;
    public static final int ACT_CHARGED_STRIKE = 2;

    private ModNetworking() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar reg = event.registrar(NanoMultiToolMod.MOD_ID).versioned("2");
        reg.playToServer(C2SNanoActionPayload.TYPE, C2SNanoActionPayload.STREAM_CODEC, ModNetworking::handleAction);
    }

    public static void sendAction(int action, int formId, float charge) {
        PacketDistributor.sendToServer(new C2SNanoActionPayload(action, formId, charge));
    }

    private static void handleAction(C2SNanoActionPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            ItemStack stack = player.getMainHandItem();
            if (!(stack.getItem() instanceof NanoMultiToolItem)) return;

            ToolForm form = ToolForm.byId(payload.formId());
            if (payload.action() == ACT_MORPH_TARGET) {
                NanoMultiToolItem.morphWithFeedback(player.serverLevel(), player, stack, form);
            } else if (payload.action() == ACT_CHARGED_STRIKE) {
                NanoMultiToolItem.morphWithFeedback(player.serverLevel(), player, stack, form);
                ServerLevel sl = player.serverLevel();
                boolean mega = NanoMultiToolItem.isMega(stack, form);
                float charge = Math.max(0.25F, Math.min(1.0F, payload.charge()));
                sl.playSound(null, player.blockPosition(), ModSounds.NANO_STRIKE.get(),
                        SoundSource.PLAYERS, 0.9F, mega ? 0.85F : 1.05F);

                // Charged crimson plasma arc sweep in front of the player!
                Vec3 look = player.getLookAngle().normalize();
                Vec3 strikePos = player.getEyePosition().add(look.scale(mega ? 3.2 : 2.3));
                double radius = mega ? 3.4 : 2.1;
                sl.sendParticles(ModParticles.CRIMSON_STREAK.get(), strikePos.x, strikePos.y - 0.2, strikePos.z,
                        mega ? 22 : 12, 0.9, 0.35, 0.9, 0.14);
                if (mega) {
                    sl.sendParticles(ModParticles.PLASMA_RING.get(), strikePos.x, strikePos.y - 0.2, strikePos.z,
                            1, 0, 0, 0, 0);
                }
                List<LivingEntity> mobs = sl.getEntitiesOfClass(LivingEntity.class,
                        new AABB(strikePos, strikePos).inflate(radius), e -> e != player && e.isAlive());
                float dmg = (mega ? 18.0F : 11.0F) * charge;
                for (LivingEntity mob : mobs) {
                    mob.hurt(sl.damageSources().playerAttack(player), dmg);
                    Vec3 kb = look.scale(mega ? 1.35 : 0.85);
                    mob.push(kb.x, 0.35, kb.z);
                    mob.hurtMarked = true;
                }
            }
        });
    }

    public record C2SNanoActionPayload(int action, int formId, float charge) implements CustomPacketPayload {
        public static final Type<C2SNanoActionPayload> TYPE = new Type<>(NanoMultiToolMod.id("nano_action"));
        public static final StreamCodec<FriendlyByteBuf, C2SNanoActionPayload> STREAM_CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.action);
                    buf.writeVarInt(p.formId);
                    buf.writeFloat(p.charge);
                },
                buf -> new C2SNanoActionPayload(buf.readVarInt(), buf.readVarInt(), buf.readFloat())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
