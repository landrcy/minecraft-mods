package com.airsteppers.logic;

import com.airsteppers.AirSteppersMod;
import com.airsteppers.entity.ExtractedSoulEntity;
import com.airsteppers.entity.ThrownWindBlockEntity;
import com.airsteppers.entity.WindBlastEntity;
import com.airsteppers.entity.WindSliceEntity;
import com.airsteppers.item.AirSteppersItem;
import com.airsteppers.network.ModNetworking;
import com.airsteppers.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;

/**
 * Server-authoritative simulation for Air Steppers flight, wind blasts/slices,
 * 20-block snaking wind tendril (block grab/throw & mob throat-choke soul extraction),
 * and the V-key Ethereal Wind Monster state.
 */
@EventBusSubscriber(modid = AirSteppersMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public final class AirMovementHandler {
    private AirMovementHandler() {
    }

    @SubscribeEvent
    public static void onLivingFall(LivingFallEvent event) {
        if (AirSteppersItem.isWearing(event.getEntity())) {
            event.setCanceled(true);
            event.getEntity().resetFallDistance();
        }
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            ModNetworking.syncToTrackingAndSelf(sp);
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer subject) {
            ModNetworking.syncToPlayer(viewer, subject);
        }
    }

    public static void handleClientAction(ServerPlayer player, int action, float value) {
        AirPlayerData data = player.getData(ModAttachments.AIR_DATA);
        boolean wearing = AirSteppersItem.isWearing(player);
        if (!wearing) {
            if (data.monsterActive || data.tendrilActive || data.flightState != AirPlayerData.FLIGHT_IDLE) {
                releaseTendril(player, data, false);
                data.monsterActive = false;
                data.resetCombatStates();
                ModNetworking.syncToTrackingAndSelf(player);
            }
            return;
        }

        ServerLevel level = player.serverLevel();
        switch (action) {
            case ModNetworking.ACTION_DOUBLE_JUMP -> {
                if (!player.onGround() && data.airJumpsUsed < (data.monsterActive ? 3 : 2)) {
                    data.airJumpsUsed++;
                    double boostY = data.monsterActive ? 1.12 : 0.88;
                    Vec3 cur = player.getDeltaMovement();
                    Vec3 lookHoriz = new Vec3(player.getLookAngle().x, 0, player.getLookAngle().z);
                    if (lookHoriz.lengthSqr() > 1e-4) {
                        lookHoriz = lookHoriz.normalize().scale(data.monsterActive ? 0.32 : 0.22);
                    }
                    player.setDeltaMovement(cur.x * 0.65 + lookHoriz.x, boostY, cur.z * 0.65 + lookHoriz.z);
                    player.hurtMarked = true;
                    player.resetFallDistance();
                    level.sendParticles(ParticleTypes.GUST, player.getX(), player.getY() + 0.1, player.getZ(), 1, 0, 0, 0, 0);
                    level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.1, player.getZ(), 14, 0.45, 0.1, 0.45, 0.08);
                    level.playSound(null, player.blockPosition(), SoundEvents.WIND_CHARGE_BURST.value(),
                            SoundSource.PLAYERS, 0.9F, data.monsterActive ? 0.95F : 1.18F);
                    ModNetworking.syncToTrackingAndSelf(player);
                }
            }
            case ModNetworking.ACTION_START_FLOAT -> {
                data.flightState = AirPlayerData.FLIGHT_FLOAT;
                player.resetFallDistance();
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_START_ROCKET -> {
                data.flightState = AirPlayerData.FLIGHT_ROCKET;
                player.resetFallDistance();
                Vec3 look = player.getLookAngle().normalize();
                double speed = data.monsterActive ? 2.05 : 1.50;
                player.setDeltaMovement(look.scale(speed));
                player.hurtMarked = true;
                level.sendParticles(ParticleTypes.GUST_EMITTER_LARGE, player.getX(), player.getY() + 0.8, player.getZ(), 1, 0, 0, 0, 0);
                level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.8, player.getZ(), 20, 0.5, 0.5, 0.5, 0.12);
                level.playSound(null, player.blockPosition(), SoundEvents.WIND_CHARGE_BURST.value(),
                        SoundSource.PLAYERS, 1.15F, 0.78F);
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_STOP_FLIGHT -> {
                if (data.flightState == AirPlayerData.FLIGHT_ROCKET) {
                    // Crisp air-brake stop on jump release
                    Vec3 cur = player.getDeltaMovement();
                    player.setDeltaMovement(cur.x * 0.18, Math.max(-0.08, cur.y * 0.15), cur.z * 0.18);
                    player.hurtMarked = true;
                    level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.6, player.getZ(), 10, 0.4, 0.3, 0.4, 0.06);
                    level.playSound(null, player.blockPosition(), SoundEvents.BREEZE_IDLE_AIR,
                            SoundSource.PLAYERS, 0.8F, 1.35F);
                }
                data.flightState = AirPlayerData.FLIGHT_IDLE;
                data.bankingRoll = 0.0F;
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_SET_CHARGE -> {
                data.leftChargeTicks = Mth.clamp((int) value, 0, 40);
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_FIRE_BLAST -> {
                data.leftChargeTicks = 0;
                if (player.getMainHandItem().isEmpty()) {
                    WindBlastEntity blast = new WindBlastEntity(level, player, data.monsterActive);
                    level.addFreshEntity(blast);
                    level.playSound(null, player.blockPosition(), SoundEvents.BREEZE_SHOOT,
                            SoundSource.PLAYERS, 0.9F, data.monsterActive ? 0.95F : 1.25F);
                    player.swing(player.getUsedItemHand(), true);
                }
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_FIRE_SLICE -> {
                data.leftChargeTicks = 0;
                if (player.getMainHandItem().isEmpty()) {
                    WindSliceEntity slice = new WindSliceEntity(level, player, data.monsterActive);
                    level.addFreshEntity(slice);
                    level.sendParticles(ParticleTypes.GUST, player.getX(), player.getEyeY() - 0.2, player.getZ(), 1, 0, 0, 0, 0);
                    level.playSound(null, player.blockPosition(), SoundEvents.WIND_CHARGE_BURST.value(),
                            SoundSource.PLAYERS, 1.15F, data.monsterActive ? 0.68F : 0.85F);
                    level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
                            SoundSource.PLAYERS, 1.0F, 0.72F);
                    player.swing(player.getUsedItemHand(), true);
                }
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_START_TENDRIL -> {
                if (player.getMainHandItem().isEmpty()) {
                    data.tendrilActive = true;
                    data.tendrilLength = Mth.clamp(value > 1.0F ? value : 8.0F, 3.0F, data.getMaxTendrilLength());
                    data.chokeTicks = 0;
                    data.soulHandProgress = 0.0F;
                    level.playSound(null, player.blockPosition(), SoundEvents.BREEZE_IDLE_AIR,
                            SoundSource.PLAYERS, 0.7F, 1.15F);
                    ModNetworking.syncToTrackingAndSelf(player);
                }
            }
            case ModNetworking.ACTION_UPDATE_TENDRIL_LENGTH -> {
                data.tendrilLength = Mth.clamp(value, 3.0F, data.getMaxTendrilLength());
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_RELEASE_TENDRIL -> {
                releaseTendril(player, data, false);
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_THROW_GRABBED -> {
                releaseTendril(player, data, true);
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_TOGGLE_MONSTER -> {
                if (data.monsterActive) {
                    data.monsterActive = false;
                    level.playSound(null, player.blockPosition(), SoundEvents.BREEZE_IDLE_AIR,
                            SoundSource.PLAYERS, 1.0F, 0.65F);
                } else if (data.monsterEnergy >= 18.0F) {
                    data.monsterActive = true;
                    level.sendParticles(ParticleTypes.GUST_EMITTER_LARGE, player.getX(), player.getY() + 1.2, player.getZ(), 2, 0.8, 0.8, 0.8, 0);
                    level.sendParticles(ParticleTypes.SOUL, player.getX(), player.getY() + 1.2, player.getZ(), 20, 0.9, 1.1, 0.9, 0.06);
                    level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_CHARGE,
                            SoundSource.PLAYERS, 0.65F, 1.45F);
                    level.playSound(null, player.blockPosition(), SoundEvents.WIND_CHARGE_BURST.value(),
                            SoundSource.PLAYERS, 1.2F, 0.62F);
                }
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_UPDATE_BANKING -> {
                data.bankingRoll = Mth.clamp(value, -38.0F, 38.0F);
                ModNetworking.syncToTrackingAndSelf(player);
            }
            default -> {
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || !(player instanceof ServerPlayer sp)) {
            return;
        }
        AirPlayerData data = sp.getData(ModAttachments.AIR_DATA);
        boolean wearing = AirSteppersItem.isWearing(sp);

        if (!wearing) {
            if (data.monsterActive || data.tendrilActive || data.flightState != AirPlayerData.FLIGHT_IDLE) {
                releaseTendril(sp, data, false);
                data.monsterActive = false;
                data.resetCombatStates();
                ModNetworking.syncToTrackingAndSelf(sp);
            }
            return;
        }

        boolean needsSync = false;

        if (sp.onGround()) {
            if (data.airJumpsUsed != 0 || data.flightState != AirPlayerData.FLIGHT_IDLE) {
                data.airJumpsUsed = 0;
                data.flightState = AirPlayerData.FLIGHT_IDLE;
                data.bankingRoll = 0.0F;
                needsSync = true;
            }
        }

        // Minimalist internal Wind Monster energy loop (no HUD bar)
        if (data.monsterActive) {
            data.monsterEnergy = Math.max(0.0F, data.monsterEnergy - 0.14F);
            if (sp.tickCount % 8 == 0) {
                sp.serverLevel().sendParticles(ParticleTypes.CLOUD,
                        sp.getX(), sp.getY() + 1.4, sp.getZ(), 4, 1.1, 1.3, 1.1, 0.03);
            }
            if (data.monsterEnergy <= 0.0F) {
                data.monsterActive = false;
                sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.BREEZE_IDLE_AIR,
                        SoundSource.PLAYERS, 0.9F, 0.6F);
                needsSync = true;
            }
        } else if (data.monsterEnergy < 100.0F) {
            data.monsterEnergy = Math.min(100.0F, data.monsterEnergy + 0.22F);
        }

        // Flight physics (Float -> Rocket)
        if (data.flightState == AirPlayerData.FLIGHT_FLOAT) {
            Vec3 vel = sp.getDeltaMovement();
            sp.setDeltaMovement(vel.x * 0.92, Math.max(-0.045, vel.y * 0.72 - 0.01), vel.z * 0.92);
            sp.hurtMarked = true;
            sp.resetFallDistance();
            if (sp.tickCount % 3 == 0) {
                sp.serverLevel().sendParticles(ParticleTypes.CLOUD, sp.getX(), sp.getY() + 0.1, sp.getZ(), 2, 0.35, 0.05, 0.35, 0.02);
            }
        } else if (data.flightState == AirPlayerData.FLIGHT_ROCKET) {
            Vec3 look = sp.getLookAngle().normalize();
            double speed = data.monsterActive ? 2.05 : 1.50;
            Vec3 desired = look.scale(speed);
            Vec3 smooth = sp.getDeltaMovement().lerp(desired, 0.42);
            sp.setDeltaMovement(smooth);
            sp.hurtMarked = true;
            sp.resetFallDistance();
            if (sp.tickCount % 2 == 0) {
                Vec3 tail = sp.position().add(0, 0.8, 0).subtract(look.scale(0.8));
                sp.serverLevel().sendParticles(ParticleTypes.CLOUD, tail.x, tail.y, tail.z, 3, 0.22, 0.22, 0.22, 0.04);
                if (sp.tickCount % 10 == 0) {
                    sp.serverLevel().sendParticles(ParticleTypes.GUST, tail.x, tail.y, tail.z, 1, 0, 0, 0, 0);
                }
            }
        }

        // Active 20-block Wind Tendril simulation
        if (data.soulRipCooldown > 0) {
            data.soulRipCooldown--;
        }
        if (data.tendrilActive) {
            if (!sp.getMainHandItem().isEmpty()) {
                releaseTendril(sp, data, false);
                needsSync = true;
            } else {
                tickTendril(sp, data);
                needsSync = true;
            }
        }

        if (needsSync || sp.tickCount % 20 == 0) {
            ModNetworking.syncToTrackingAndSelf(sp);
        }
    }

    private static void tickTendril(ServerPlayer player, AirPlayerData data) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        Vec3 targetTip = eye.add(look.scale(data.tendrilLength));

        // 1. If already gripping a living mob -> suspend, choke, emerge second hand down throat & rip Soul!
        if (data.grabbedEntityId != -1) {
            Entity e = level.getEntity(data.grabbedEntityId);
            if (!(e instanceof LivingEntity mob) || !mob.isAlive() || mob.distanceTo(player) > data.getMaxTendrilLength() + 6.0) {
                data.grabbedEntityId = -1;
                data.chokeTicks = 0;
                data.soulHandProgress = 0.0F;
                return;
            }

            Vec3 holdPos = targetTip.subtract(0.0, mob.getBbHeight() * 0.55, 0.0);
            Vec3 pull = holdPos.subtract(mob.position()).scale(0.45);
            mob.setDeltaMovement(pull);
            mob.hurtMarked = true;
            mob.resetFallDistance();

            Vec3 throatPos = mob.position().add(0.0, mob.getBbHeight() * 0.78, 0.0);
            data.tendrilTipX = throatPos.x;
            data.tendrilTipY = throatPos.y;
            data.tendrilTipZ = throatPos.z;
            data.chokeTicks++;

            // Choking suffocation ticks
            if (data.chokeTicks % 10 == 0) {
                mob.hurt(level.damageSources().magic(), data.monsterActive ? 3.5F : 2.0F);
                level.sendParticles(ParticleTypes.CLOUD, throatPos.x, throatPos.y, throatPos.z, 5, 0.25, 0.2, 0.25, 0.03);
            }

            // Second spectral wind hand emerges from tendril, reaches down throat & rips out the mob's Soul!
            if (data.chokeTicks >= 12 && data.soulRipCooldown <= 0) {
                float speed = data.monsterActive ? 0.055F : 0.038F;
                data.soulHandProgress = Math.min(1.0F, data.soulHandProgress + speed);
                if (data.chokeTicks % 3 == 0) {
                    level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, throatPos.x, throatPos.y, throatPos.z, 2, 0.18, 0.18, 0.18, 0.02);
                }

                if (data.soulHandProgress >= 1.0F) {
                    // SOUL EXTRACTION!
                    float soulDamage = data.monsterActive ? 28.0F : 16.0F;
                    mob.hurt(level.damageSources().indirectMagic(player, player), soulDamage);
                    ExtractedSoulEntity soul = new ExtractedSoulEntity(level, player, throatPos.add(0, 0.25, 0));
                    level.addFreshEntity(soul);
                    level.sendParticles(ParticleTypes.SOUL, throatPos.x, throatPos.y, throatPos.z, 18, 0.35, 0.4, 0.35, 0.07);
                    level.sendParticles(ParticleTypes.GUST, throatPos.x, throatPos.y, throatPos.z, 1, 0, 0, 0, 0);
                    level.playSound(null, mob.blockPosition(), SoundEvents.SOUL_ESCAPE.value(),
                            SoundSource.PLAYERS, 1.3F, 0.78F);
                    level.playSound(null, mob.blockPosition(), SoundEvents.WARDEN_HEARTBEAT,
                            SoundSource.PLAYERS, 1.0F, 1.4F);
                    data.soulHandProgress = 0.0F;
                    data.chokeTicks = 0;
                    data.soulRipCooldown = data.monsterActive ? 16 : 28;
                }
            }
            return;
        }

        // 2. If already carrying a grabbed block -> float it smoothly at the tendril tip
        if (data.hasGrabbedBlock()) {
            data.tendrilTipX = targetTip.x;
            data.tendrilTipY = targetTip.y;
            data.tendrilTipZ = targetTip.z;
            if (player.tickCount % 4 == 0) {
                level.sendParticles(ParticleTypes.CLOUD, targetTip.x, targetTip.y, targetTip.z, 2, 0.3, 0.3, 0.3, 0.02);
            }
            return;
        }

        // 3. Searching tip: probe along the ray up to tendrilLength for a mob or grabbable block
        data.tendrilTipX = targetTip.x;
        data.tendrilTipY = targetTip.y;
        data.tendrilTipZ = targetTip.z;

        // Check mobs near the ray / tip first
        AABB searchBox = new AABB(eye, targetTip).inflate(1.35);
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, searchBox,
                e -> e != player && e.isAlive());
        LivingEntity bestMob = null;
        double bestDist = Double.MAX_VALUE;
        for (LivingEntity mob : candidates) {
            Vec3 mobCenter = mob.position().add(0, mob.getBbHeight() * 0.55, 0);
            double along = mobCenter.subtract(eye).dot(look);
            if (along < 1.2 || along > data.tendrilLength + 1.0) continue;
            Vec3 closest = eye.add(look.scale(along));
            double perp = closest.distanceTo(mobCenter);
            if (perp < 1.35 && along < bestDist) {
                bestDist = along;
                bestMob = mob;
            }
        }
        if (bestMob != null) {
            data.grabbedEntityId = bestMob.getId();
            data.tendrilLength = Mth.clamp((float) bestDist, 3.0F, data.getMaxTendrilLength());
            data.chokeTicks = 0;
            data.soulHandProgress = 0.0F;
            level.playSound(null, bestMob.blockPosition(), SoundEvents.WIND_CHARGE_BURST.value(),
                    SoundSource.PLAYERS, 0.85F, 1.3F);
            return;
        }

        // Check grabbable block at or along the tendril ray
        BlockHitResult blockHit = level.clip(new ClipContext(
                eye, targetTip, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (blockHit.getType() == HitResult.Type.BLOCK) {
            BlockPos bp = blockHit.getBlockPos();
            BlockState state = level.getBlockState(bp);
            BlockEntity be = level.getBlockEntity(bp);
            float destroySpeed = state.getDestroySpeed(level, bp);
            if (!state.isAir() && be == null && destroySpeed >= 0.0F && destroySpeed <= 20.0F) {
                data.setGrabbedBlockState(state);
                level.setBlock(bp, Blocks.AIR.defaultBlockState(), 3);
                data.tendrilLength = Mth.clamp((float) eye.distanceTo(Vec3.atCenterOf(bp)), 3.0F, data.getMaxTendrilLength());
                Vec3 center = Vec3.atCenterOf(bp);
                data.tendrilTipX = center.x;
                data.tendrilTipY = center.y;
                data.tendrilTipZ = center.z;
                level.sendParticles(ParticleTypes.CLOUD, center.x, center.y, center.z, 8, 0.35, 0.35, 0.35, 0.05);
                level.playSound(null, bp, state.getSoundType(level, bp, player).getBreakSound(),
                        SoundSource.BLOCKS, 0.85F, 1.15F);
            }
        }
    }

    private static void releaseTendril(ServerPlayer player, AirPlayerData data, boolean launch) {
        ServerLevel level = player.serverLevel();
        if (data.hasGrabbedBlock()) {
            BlockState state = data.getGrabbedBlockState();
            Vec3 pos = new Vec3(data.tendrilTipX, data.tendrilTipY, data.tendrilTipZ);
            Vec3 vel = launch
                    ? player.getLookAngle().normalize().scale(data.monsterActive ? 2.25 : 1.70)
                    : new Vec3(0.0, -0.05, 0.0);
            ThrownWindBlockEntity proj = new ThrownWindBlockEntity(level, player, state, pos, vel);
            level.addFreshEntity(proj);
            if (launch) {
                level.sendParticles(ParticleTypes.GUST, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
                level.playSound(null, BlockPos.containing(pos), SoundEvents.WIND_CHARGE_BURST.value(),
                        SoundSource.PLAYERS, 0.95F, 1.1F);
            }
            data.setGrabbedBlockState(null);
        }
        if (data.grabbedEntityId != -1 && launch) {
            Entity e = level.getEntity(data.grabbedEntityId);
            if (e instanceof LivingEntity mob) {
                Vec3 fling = player.getLookAngle().normalize().scale(data.monsterActive ? 2.4 : 1.75);
                mob.setDeltaMovement(fling.x, Math.max(0.45, fling.y), fling.z);
                mob.hurtMarked = true;
                level.playSound(null, mob.blockPosition(), SoundEvents.WIND_CHARGE_BURST.value(),
                        SoundSource.PLAYERS, 0.95F, 1.0F);
            }
        }
        data.tendrilActive = false;
        data.grabbedEntityId = -1;
        data.chokeTicks = 0;
        data.soulHandProgress = 0.0F;
    }
}
