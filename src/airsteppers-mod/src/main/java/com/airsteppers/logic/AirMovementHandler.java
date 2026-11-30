package com.airsteppers.logic;

import com.airsteppers.AirSteppersMod;
import com.airsteppers.entity.ExtractedSoulEntity;
import com.airsteppers.entity.ThrownWindBlockEntity;
import com.airsteppers.entity.WindBlastEntity;
import com.airsteppers.entity.WindSliceEntity;
import com.airsteppers.item.AirSteppersItem;
import com.airsteppers.network.ModNetworking;
import com.airsteppers.registry.ModAttachments;
import com.airsteppers.registry.ModParticles;
import com.airsteppers.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
 * Air Steppers v2.0 Server Logic:
 * - Infinite mid-air jumps with custom air_jump.ogg sound
 * - Hold Jump mid-air -> Hover -> Release Jump -> Launch Rocket Flight -> Press Jump again -> Stop!
 * - Tighter 12-block (16 in Ghost) smooth wind tendril + block telekinesis & mob soul-rip
 * - Ghost Wind Monster emergence animation + Q/Z/X/C abilities (all super-amped in Ghost Form!)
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

    public static void handleClientAction(ServerPlayer player, int action, float value, float vx, float vy, float vz) {
        AirPlayerData data = player.getData(ModAttachments.AIR_DATA);
        boolean wearing = AirSteppersItem.isWearing(player);
        if (!wearing) {
            if (data.monsterActive || data.tendrilActive || data.flightState != AirPlayerData.FLIGHT_IDLE) {
                releaseTendril(player, data, false, Vec3.ZERO);
                data.monsterActive = false;
                data.resetCombatStates();
                ModNetworking.syncToTrackingAndSelf(player);
            }
            return;
        }

        ServerLevel level = player.serverLevel();
        switch (action) {
            case ModNetworking.ACTION_AIR_JUMP -> {
                // INFINITE air jumps!
                double boostY = data.monsterActive ? 1.18 : 0.86;
                Vec3 cur = player.getDeltaMovement();
                Vec3 lookHoriz = new Vec3(player.getLookAngle().x, 0, player.getLookAngle().z);
                if (lookHoriz.lengthSqr() > 1e-4) {
                    lookHoriz = lookHoriz.normalize().scale(data.monsterActive ? 0.34 : 0.22);
                }
                player.setDeltaMovement(cur.x * 0.65 + lookHoriz.x, boostY, cur.z * 0.65 + lookHoriz.z);
                player.hurtMarked = true;
                player.resetFallDistance();
                level.sendParticles(ModParticles.WIND_WISP.get(), player.getX(), player.getY() + 0.12, player.getZ(),
                        data.monsterActive ? 20 : 12, 0.55, 0.08, 0.55, 0.09);
                level.playSound(null, player.blockPosition(), ModSounds.AIR_JUMP.get(),
                        SoundSource.PLAYERS, 0.85F, data.monsterActive ? 0.85F : 1.05F);
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_START_HOVER -> {
                data.flightState = AirPlayerData.FLIGHT_HOVER;
                player.resetFallDistance();
                level.playSound(null, player.blockPosition(), ModSounds.HOVER_HUM.get(),
                        SoundSource.PLAYERS, 0.65F, 1.0F);
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_LAUNCH_ROCKET -> {
                // Triggered when RELEASING Jump after hovering! Flies freely with Spacebar OFF!
                data.flightState = AirPlayerData.FLIGHT_ROCKET;
                player.resetFallDistance();
                Vec3 look = player.getLookAngle().normalize();
                double speed = data.monsterActive ? 2.45 : 1.65;
                player.setDeltaMovement(look.scale(speed));
                player.hurtMarked = true;
                level.sendParticles(ModParticles.WIND_WISP.get(), player.getX(), player.getY() + 0.8, player.getZ(),
                        24, 0.6, 0.6, 0.6, 0.16);
                level.sendParticles(ModParticles.WIND_SLASH_STREAK.get(), player.getX(), player.getY() + 0.8, player.getZ(),
                        16, 0.5, 0.5, 0.5, 0.18);
                level.playSound(null, player.blockPosition(), ModSounds.ROCKET_LAUNCH.get(),
                        SoundSource.PLAYERS, 1.1F, data.monsterActive ? 0.82F : 1.0F);
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_STOP_FLIGHT -> {
                if (data.flightState == AirPlayerData.FLIGHT_ROCKET) {
                    Vec3 cur = player.getDeltaMovement();
                    player.setDeltaMovement(cur.x * 0.12, Math.max(-0.04, cur.y * 0.12), cur.z * 0.12);
                    player.hurtMarked = true;
                    level.sendParticles(ModParticles.WIND_WISP.get(), player.getX(), player.getY() + 0.7, player.getZ(),
                            14, 0.45, 0.35, 0.45, 0.08);
                    level.playSound(null, player.blockPosition(), ModSounds.AIR_BRAKE.get(),
                            SoundSource.PLAYERS, 0.85F, 1.0F);
                }
                data.flightState = AirPlayerData.FLIGHT_IDLE;
                data.bankingRoll = 0.0F;
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_SET_CHARGE -> {
                data.leftChargeTicks = Mth.clamp((int) value, 0, 40);
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_FIRE_LANCE -> {
                data.leftChargeTicks = 0;
                if (player.getMainHandItem().isEmpty()) {
                    data.triggerCastAnim(AirPlayerData.CAST_LANCE, 10);
                    WindBlastEntity lance = new WindBlastEntity(level, player, data.monsterActive);
                    level.addFreshEntity(lance);
                    level.playSound(null, player.blockPosition(), ModSounds.WIND_LANCE.get(),
                            SoundSource.PLAYERS, 0.88F, data.monsterActive ? 0.82F : 1.08F);
                    player.swing(player.getUsedItemHand(), true);
                }
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_FIRE_SLICE -> {
                data.leftChargeTicks = 0;
                if (player.getMainHandItem().isEmpty()) {
                    data.triggerCastAnim(AirPlayerData.CAST_CRESCENT, 14);
                    WindSliceEntity slice = new WindSliceEntity(level, player, data.monsterActive);
                    level.addFreshEntity(slice);
                    level.sendParticles(ModParticles.WIND_SLASH_STREAK.get(), player.getX(), player.getEyeY() - 0.15, player.getZ(),
                            18, 0.65, 0.35, 0.65, 0.14);
                    level.playSound(null, player.blockPosition(), ModSounds.CRESCENT_SLASH.get(),
                            SoundSource.PLAYERS, 1.15F, data.monsterActive ? 0.78F : 1.0F);
                    player.swing(player.getUsedItemHand(), true);
                }
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_START_TENDRIL -> {
                if (player.getMainHandItem().isEmpty()) {
                    data.tendrilActive = true;
                    data.tendrilLength = Mth.clamp(value > 1.0F ? value : 6.5F, 2.5F, data.getMaxTendrilLength());
                    data.chokeTicks = 0;
                    data.soulHandProgress = 0.0F;
                    level.playSound(null, player.blockPosition(), ModSounds.HOVER_HUM.get(),
                            SoundSource.PLAYERS, 0.6F, 1.25F);
                    ModNetworking.syncToTrackingAndSelf(player);
                }
            }
            case ModNetworking.ACTION_UPDATE_TENDRIL_LENGTH -> {
                data.tendrilLength = Mth.clamp(value, 2.5F, data.getMaxTendrilLength());
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_RELEASE_TENDRIL -> {
                Vec3 flickVel = new Vec3(vx, vy, vz);
                boolean isFlick = flickVel.length() > 0.14;
                if (isFlick) {
                    data.triggerCastAnim(AirPlayerData.CAST_TENDRIL_THROW, 11);
                }
                releaseTendril(player, data, false, flickVel);
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_THROW_GRABBED -> {
                data.triggerCastAnim(AirPlayerData.CAST_TENDRIL_THROW, 11);
                releaseTendril(player, data, true, new Vec3(vx, vy, vz));
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_TOGGLE_MONSTER -> {
                // 100% FREE PERMANENT TOGGLE! Stay in Normal or Full-Body Wind Monster form forever!
                data.monsterEnergy = 100.0F;
                if (data.monsterActive) {
                    data.monsterActive = false;
                    data.ghostEmergeTicks = 0;
                    level.playSound(null, player.blockPosition(), ModSounds.AIR_BRAKE.get(),
                            SoundSource.PLAYERS, 0.85F, 0.72F);
                } else {
                    data.monsterActive = true;
                    data.ghostEmergeTicks = 1; // Triggers smooth Full-Body Wind Monster emergence out of your body!
                    level.sendParticles(ModParticles.GHOST_MIST.get(), player.getX(), player.getY() + 1.2, player.getZ(),
                            36, 1.1, 1.4, 1.1, 0.12);
                    level.sendParticles(ModParticles.WIND_WISP.get(), player.getX(), player.getY() + 1.0, player.getZ(),
                            26, 0.9, 1.2, 0.9, 0.15);
                    level.playSound(null, player.blockPosition(), ModSounds.GHOST_EMERGE.get(),
                            SoundSource.PLAYERS, 1.2F, 1.0F);
                }
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_UPDATE_BANKING -> {
                data.bankingRoll = Mth.clamp(value, -38.0F, 38.0F);
                ModNetworking.syncToTrackingAndSelf(player);
            }
            case ModNetworking.ACTION_Q_MONSTER_SURGE -> {
                // [Q] (Empty Hand): Spammable Full-Body Wind Monster Surge!
                if (data.qCooldown <= 0 && player.getMainHandItem().isEmpty()) {
                    data.qCooldown = 3;
                    data.qSurgeTicks = 24;
                    data.triggerCastAnim(AirPlayerData.CAST_Q_SURGE, 22);
                    Vec3 look = player.getLookAngle().normalize();
                    Vec3 origin = player.getEyePosition();
                    double range = data.monsterActive ? 19.0 : 12.0;
                    float dmg = data.monsterActive ? 26.0F : 14.0F;
                    level.playSound(null, player.blockPosition(), ModSounds.GHOST_EMERGE.get(),
                            SoundSource.PLAYERS, 1.25F, data.monsterActive ? 0.82F : 1.08F);

                    for (int step = 1; step <= (int) range; step++) {
                        Vec3 p = origin.add(look.scale(step));
                        level.sendParticles(ModParticles.GHOST_MIST.get(), p.x, p.y, p.z, 4, 0.8, 0.8, 0.8, 0.1);
                        level.sendParticles(ModParticles.WIND_SLASH_STREAK.get(), p.x, p.y, p.z, 3, 0.7, 0.6, 0.7, 0.14);
                        BlockPos bp = BlockPos.containing(p);
                        for (BlockPos near : BlockPos.betweenClosed(bp.offset(-1, -1, -1), bp.offset(1, 1, 1))) {
                            BlockState st = level.getBlockState(near);
                            if (!st.isAir() && WindBlastEntity.isFragileObstacle(st, near)) {
                                level.destroyBlock(near, false, player);
                            }
                        }
                    }

                    AABB cone = new AABB(origin, origin.add(look.scale(range))).inflate(data.monsterActive ? 4.5 : 3.0);
                    List<LivingEntity> mobs = level.getEntitiesOfClass(LivingEntity.class, cone, e -> e != player && e.isAlive());
                    for (LivingEntity mob : mobs) {
                        Vec3 toMob = mob.position().add(0, 0.8, 0).subtract(origin);
                        if (toMob.normalize().dot(look) > 0.35) {
                            mob.hurt(level.damageSources().indirectMagic(player, player), dmg);
                            mob.push(look.x * (data.monsterActive ? 2.8 : 1.9), 0.75, look.z * (data.monsterActive ? 2.8 : 1.9));
                            mob.hurtMarked = true;
                        }
                    }
                    ModNetworking.syncToTrackingAndSelf(player);
                }
            }
            case ModNetworking.ACTION_Z_GALE_BLINK -> {
                // [Z] Long-Range Gale Blink Dash: 22 blocks normal / 36 blocks in Monster Form, fully spammable!
                if (data.zCooldown <= 0) {
                    data.zCooldown = 2;
                    data.triggerCastAnim(AirPlayerData.CAST_Z_BLINK, 10);
                    Vec3 start = player.position();
                    Vec3 eye = player.getEyePosition();
                    Vec3 look = player.getLookAngle().normalize();
                    double maxDist = data.monsterActive ? 36.0 : 22.0;
                    BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(maxDist)),
                            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
                    Vec3 dest = hit.getType() == HitResult.Type.BLOCK
                            ? hit.getLocation().subtract(look.scale(0.9))
                            : start.add(look.scale(maxDist));

                    double actualDist = start.distanceTo(dest);
                    int samples = Mth.clamp((int) (actualDist * 0.9), 10, 28);
                    for (int i = 0; i <= samples; i++) {
                        Vec3 p = start.lerp(dest, i / (double) samples).add(0, 0.9, 0);
                        level.sendParticles(ModParticles.WIND_WISP.get(), p.x, p.y, p.z, 3, 0.35, 0.55, 0.35, 0.06);
                        level.sendParticles(ModParticles.WIND_SLASH_STREAK.get(), p.x, p.y, p.z, 2, 0.3, 0.3, 0.3, 0.14);
                    }
                    List<LivingEntity> sliced = level.getEntitiesOfClass(LivingEntity.class,
                            new AABB(start, dest).inflate(2.5), e -> e != player && e.isAlive());
                    float dmg = data.monsterActive ? 18.0F : 9.5F;
                    for (LivingEntity mob : sliced) {
                        mob.hurt(level.damageSources().playerAttack(player), dmg);
                        mob.push(look.x * 1.3, 0.5, look.z * 1.3);
                        mob.hurtMarked = true;
                    }
                    player.teleportTo(dest.x, dest.y, dest.z);
                    player.setDeltaMovement(look.scale(0.82));
                    player.hurtMarked = true;
                    player.resetFallDistance();
                    level.playSound(null, player.blockPosition(), ModSounds.GALE_BLINK.get(),
                            SoundSource.PLAYERS, 1.0F, data.monsterActive ? 0.85F : 1.05F);
                    ModNetworking.syncToTrackingAndSelf(player);
                }
            }
            case ModNetworking.ACTION_X_CYCLONE_PULL -> {
                // [X] Spammable Cyclone Pull & Launch!
                if (data.xCooldown <= 0) {
                    data.xCooldown = 3;
                    data.triggerCastAnim(AirPlayerData.CAST_X_CYCLONE, 16);
                    Vec3 center = player.position().add(player.getLookAngle().normalize().scale(4.5));
                    double radius = data.monsterActive ? 16.0 : 10.0;
                    level.playSound(null, BlockPos.containing(center), ModSounds.CYCLONE_PULL.get(),
                            SoundSource.PLAYERS, 1.15F, data.monsterActive ? 0.85F : 1.0F);

                    for (int ring = 0; ring < 4; ring++) {
                        double ry = center.y + ring * 1.2;
                        double rr = 1.6 + ring * 0.75;
                        for (int a = 0; a < 10; a++) {
                            double ang = (a / 10.0) * Math.PI * 2.0;
                            level.sendParticles(ModParticles.WIND_WISP.get(),
                                    center.x + Math.cos(ang) * rr, ry, center.z + Math.sin(ang) * rr,
                                    1, 0, 0.18, 0, 0.04);
                        }
                    }

                    List<LivingEntity> mobs = level.getEntitiesOfClass(LivingEntity.class,
                            new AABB(center, center).inflate(radius), e -> e != player && e.isAlive());
                    float dmg = data.monsterActive ? 14.0F : 7.0F;
                    for (LivingEntity mob : mobs) {
                        Vec3 pull = center.subtract(mob.position()).scale(0.32);
                        mob.hurt(level.damageSources().indirectMagic(player, player), dmg);
                        mob.setDeltaMovement(pull.x, data.monsterActive ? 2.15 : 1.45, pull.z);
                        mob.hurtMarked = true;
                    }
                    ModNetworking.syncToTrackingAndSelf(player);
                }
            }
            case ModNetworking.ACTION_C_TEMPEST_BARRAGE -> {
                // [C] Spammable Tempest Barrage: fan of 5 (9 in Monster Form!) razor destructive Air Crescents!
                if (data.cCooldown <= 0) {
                    data.cCooldown = 3;
                    data.triggerCastAnim(AirPlayerData.CAST_C_BARRAGE, 16);
                    int count = data.monsterActive ? 9 : 5;
                    float spreadDeg = data.monsterActive ? 54.0F : 36.0F;
                    Vec3 baseLook = player.getLookAngle().normalize();
                    for (int i = 0; i < count; i++) {
                        float frac = (i / (float) (count - 1)) * 2.0F - 1.0F;
                        float yawRad = (float) Math.toRadians(frac * spreadDeg * 0.5F);
                        double cos = Math.cos(yawRad), sin = Math.sin(yawRad);
                        Vec3 dir = new Vec3(baseLook.x * cos - baseLook.z * sin, baseLook.y, baseLook.x * sin + baseLook.z * cos);
                        WindSliceEntity slice = new WindSliceEntity(level, player, dir, data.monsterActive, data.monsterActive ? 1.05F : 0.72F);
                        level.addFreshEntity(slice);
                    }
                    level.playSound(null, player.blockPosition(), ModSounds.CRESCENT_SLASH.get(),
                            SoundSource.PLAYERS, 1.2F, data.monsterActive ? 0.75F : 1.08F);
                    ModNetworking.syncToTrackingAndSelf(player);
                }
            }
            case ModNetworking.ACTION_AIR_DASH -> {
                // Double-tap W (+1.0) or S (-1.0) spammable directional Air Dash!
                if (data.dashCooldown <= 0) {
                    data.dashCooldown = 3;
                    data.triggerCastAnim(AirPlayerData.CAST_AIR_DASH, 10);
                    float dirSign = value < 0.0F ? -1.0F : 1.0F;
                    Vec3 look = player.getLookAngle();
                    Vec3 horiz = new Vec3(look.x, 0.0, look.z);
                    if (horiz.lengthSqr() < 1e-4) {
                        horiz = new Vec3(0.0, 0.0, 1.0);
                    } else {
                        horiz = horiz.normalize();
                    }
                    double dashSpeed = data.monsterActive ? 2.35 : 1.68;
                    double upBoost = player.onGround() ? 0.34 : (dirSign > 0 ? Math.max(0.14, look.y * 0.65) : 0.22);
                    player.setDeltaMovement(horiz.x * dirSign * dashSpeed, upBoost, horiz.z * dirSign * dashSpeed);
                    player.hurtMarked = true;
                    player.resetFallDistance();
                    level.sendParticles(ModParticles.WIND_WISP.get(), player.getX(), player.getY() + 0.85, player.getZ(),
                            18, 0.55, 0.4, 0.55, 0.14);
                    level.sendParticles(ModParticles.WIND_SLASH_STREAK.get(), player.getX(), player.getY() + 0.85, player.getZ(),
                            12, 0.45, 0.35, 0.45, 0.18);
                    level.playSound(null, player.blockPosition(), ModSounds.GALE_BLINK.get(),
                            SoundSource.PLAYERS, 0.95F, dirSign > 0 ? 1.08F : 0.88F);
                    ModNetworking.syncToTrackingAndSelf(player);
                }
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
                releaseTendril(sp, data, false, Vec3.ZERO);
                data.monsterActive = false;
                data.resetCombatStates();
                ModNetworking.syncToTrackingAndSelf(sp);
            }
            return;
        }

        boolean needsSync = false;
        if (data.qCooldown > 0) data.qCooldown--;
        if (data.zCooldown > 0) data.zCooldown--;
        if (data.xCooldown > 0) data.xCooldown--;
        if (data.cCooldown > 0) data.cCooldown--;
        if (data.dashCooldown > 0) data.dashCooldown--;
        if (data.soulRipCooldown > 0) data.soulRipCooldown--;

        if (data.monsterActive && data.ghostEmergeTicks < 16) {
            data.ghostEmergeTicks++;
            needsSync = true;
        }
        if (data.qSurgeTicks > 0) {
            data.qSurgeTicks--;
            needsSync = true;
        }
        if (data.castAnimTicks > 0) {
            data.castAnimTicks--;
            if (data.castAnimTicks == 0) {
                data.castAnimType = AirPlayerData.CAST_NONE;
            }
            needsSync = true;
        }

        if (sp.onGround() && data.flightState != AirPlayerData.FLIGHT_IDLE) {
            data.flightState = AirPlayerData.FLIGHT_IDLE;
            data.bankingRoll = 0.0F;
            needsSync = true;
        }

        // Permanent free Wind Monster Form — ZERO energy drain, stay in any form forever!
        data.monsterEnergy = 100.0F;
        if (data.monsterActive && sp.tickCount % 6 == 0) {
            sp.serverLevel().sendParticles(ModParticles.GHOST_MIST.get(),
                    sp.getX(), sp.getY() + 1.4, sp.getZ(), 4, 1.1, 1.5, 1.1, 0.03);
        }

        // Flight physics: Hover (hold space) -> Rocket (after releasing space, flies freely until Space pressed again!)
        if (data.flightState == AirPlayerData.FLIGHT_HOVER) {
            Vec3 vel = sp.getDeltaMovement();
            sp.setDeltaMovement(vel.x * 0.78, Math.max(-0.015, vel.y * 0.45), vel.z * 0.78);
            sp.hurtMarked = true;
            sp.resetFallDistance();
            if (sp.tickCount % 3 == 0) {
                sp.serverLevel().sendParticles(ModParticles.WIND_WISP.get(), sp.getX(), sp.getY() + 0.2, sp.getZ(),
                        2, 0.4, 0.08, 0.4, 0.03);
            }
        } else if (data.flightState == AirPlayerData.FLIGHT_ROCKET) {
            Vec3 look = sp.getLookAngle().normalize();
            double speed = data.monsterActive ? 2.45 : 1.65;
            Vec3 smooth = sp.getDeltaMovement().lerp(look.scale(speed), 0.45);
            sp.setDeltaMovement(smooth);
            sp.hurtMarked = true;
            sp.resetFallDistance();
            if (sp.tickCount % 2 == 0) {
                Vec3 tail = sp.position().add(0, 0.8, 0).subtract(look.scale(0.8));
                sp.serverLevel().sendParticles(ModParticles.WIND_WISP.get(), tail.x, tail.y, tail.z,
                        3, 0.25, 0.25, 0.25, 0.05);
            }
        }

        // Active Wind Tendril simulation
        if (data.tendrilActive) {
            if (!sp.getMainHandItem().isEmpty()) {
                releaseTendril(sp, data, false, Vec3.ZERO);
                needsSync = true;
            } else {
                tickTendril(sp, data);
                needsSync = true;
            }
        }

        if (needsSync || sp.tickCount % 15 == 0) {
            ModNetworking.syncToTrackingAndSelf(sp);
        }
    }

    private static void tickTendril(ServerPlayer player, AirPlayerData data) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        Vec3 targetTip = eye.add(look.scale(data.tendrilLength));

        if (data.grabbedEntityId != -1) {
            Entity e = level.getEntity(data.grabbedEntityId);
            if (!(e instanceof LivingEntity mob) || !mob.isAlive() || mob.distanceTo(player) > data.getMaxTendrilLength() + 6.0) {
                data.grabbedEntityId = -1;
                data.chokeTicks = 0;
                data.soulHandProgress = 0.0F;
                return;
            }

            Vec3 holdPos = targetTip.subtract(0.0, mob.getBbHeight() * 0.55, 0.0);
            mob.setDeltaMovement(holdPos.subtract(mob.position()).scale(0.48));
            mob.hurtMarked = true;
            mob.resetFallDistance();

            Vec3 throatPos = mob.position().add(0.0, mob.getBbHeight() * 0.78, 0.0);
            data.tendrilTipX = throatPos.x;
            data.tendrilTipY = throatPos.y;
            data.tendrilTipZ = throatPos.z;
            data.chokeTicks++;

            if (data.chokeTicks % 10 == 0) {
                mob.hurt(level.damageSources().magic(), data.monsterActive ? 5.0F : 2.2F);
                level.sendParticles(ModParticles.GHOST_MIST.get(), throatPos.x, throatPos.y, throatPos.z, 5, 0.25, 0.2, 0.25, 0.03);
            }

            if (data.chokeTicks >= 10 && data.soulRipCooldown <= 0) {
                float speed = data.monsterActive ? 0.068F : 0.044F;
                data.soulHandProgress = Math.min(1.0F, data.soulHandProgress + speed);
                if (data.chokeTicks % 3 == 0) {
                    level.sendParticles(ModParticles.GHOST_MIST.get(), throatPos.x, throatPos.y, throatPos.z, 2, 0.18, 0.18, 0.18, 0.02);
                }

                if (data.soulHandProgress >= 1.0F) {
                    float soulDamage = data.monsterActive ? 34.0F : 18.0F;
                    mob.hurt(level.damageSources().indirectMagic(player, player), soulDamage);
                    level.addFreshEntity(new ExtractedSoulEntity(level, player, throatPos.add(0, 0.25, 0)));
                    level.sendParticles(ModParticles.GHOST_MIST.get(), throatPos.x, throatPos.y, throatPos.z, 22, 0.4, 0.45, 0.4, 0.08);
                    level.playSound(null, mob.blockPosition(), ModSounds.SOUL_RIP.get(), SoundSource.PLAYERS, 1.2F, 0.92F);
                    data.soulHandProgress = 0.0F;
                    data.chokeTicks = 0;
                    data.soulRipCooldown = 6;
                }
            }
            return;
        }

        if (data.hasGrabbedBlock()) {
            data.tendrilTipX = targetTip.x;
            data.tendrilTipY = targetTip.y;
            data.tendrilTipZ = targetTip.z;
            return;
        }

        data.tendrilTipX = targetTip.x;
        data.tendrilTipY = targetTip.y;
        data.tendrilTipZ = targetTip.z;

        double grabRad = data.monsterActive ? 2.4 : 1.35;
        AABB searchBox = new AABB(eye, targetTip).inflate(grabRad);
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, searchBox, e -> e != player && e.isAlive());
        LivingEntity bestMob = null;
        double bestDist = Double.MAX_VALUE;
        for (LivingEntity mob : candidates) {
            Vec3 mobCenter = mob.position().add(0, mob.getBbHeight() * 0.55, 0);
            double along = mobCenter.subtract(eye).dot(look);
            if (along < 1.2 || along > data.tendrilLength + 1.5) continue;
            if (eye.add(look.scale(along)).distanceTo(mobCenter) < grabRad && along < bestDist) {
                bestDist = along;
                bestMob = mob;
            }
        }
        if (bestMob != null) {
            data.grabbedEntityId = bestMob.getId();
            data.tendrilLength = Mth.clamp((float) bestDist, 2.5F, data.getMaxTendrilLength());
            data.chokeTicks = 0;
            data.soulHandProgress = 0.0F;
            level.playSound(null, bestMob.blockPosition(), ModSounds.AIR_JUMP.get(), SoundSource.PLAYERS, 0.75F, 1.3F);
            return;
        }

        BlockHitResult blockHit = level.clip(new ClipContext(eye, targetTip, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (blockHit.getType() == HitResult.Type.BLOCK) {
            BlockPos bp = blockHit.getBlockPos();
            BlockState state = level.getBlockState(bp);
            BlockEntity be = level.getBlockEntity(bp);
            float destroySpeed = state.getDestroySpeed(level, bp);
            if (!state.isAir() && be == null && destroySpeed >= 0.0F && destroySpeed <= 20.0F) {
                data.setGrabbedBlockState(state);
                level.setBlock(bp, Blocks.AIR.defaultBlockState(), 3);
                data.tendrilLength = Mth.clamp((float) eye.distanceTo(Vec3.atCenterOf(bp)), 2.5F, data.getMaxTendrilLength());
                Vec3 center = Vec3.atCenterOf(bp);
                data.tendrilTipX = center.x;
                data.tendrilTipY = center.y;
                data.tendrilTipZ = center.z;
                level.sendParticles(ModParticles.WIND_WISP.get(), center.x, center.y, center.z, 8, 0.35, 0.35, 0.35, 0.06);
                level.playSound(null, bp, state.getSoundType(level, bp, player).getBreakSound(), SoundSource.BLOCKS, 0.85F, 1.15F);
            }
        }
    }

    private static void releaseTendril(ServerPlayer player, AirPlayerData data, boolean forceCannonLaunch, Vec3 flickVel) {
        ServerLevel level = player.serverLevel();
        double flickSpeed = flickVel.length();
        boolean hasFlick = flickSpeed > 0.14;
        double maxThrow = data.monsterActive ? 4.6 : 3.4;

        // Compute real physics launch velocity from mouse flick (or straight cannon launch on Left-Click)
        Vec3 computedLaunch = Vec3.ZERO;
        if (forceCannonLaunch) {
            Vec3 lookThrow = player.getLookAngle().normalize().scale(data.monsterActive ? 2.85 : 2.10);
            computedLaunch = hasFlick ? lookThrow.add(flickVel.scale(0.65)) : lookThrow;
            if (computedLaunch.length() > maxThrow) {
                computedLaunch = computedLaunch.normalize().scale(maxThrow);
            }
        } else if (hasFlick) {
            double mult = data.monsterActive ? 2.15 : 1.65;
            computedLaunch = flickVel.scale(mult).add(0.0, 0.16, 0.0);
            if (computedLaunch.length() > maxThrow) {
                computedLaunch = computedLaunch.normalize().scale(maxThrow);
            }
        }

        boolean thrown = forceCannonLaunch || hasFlick;

        if (data.hasGrabbedBlock()) {
            BlockState state = data.getGrabbedBlockState();
            Vec3 pos = new Vec3(data.tendrilTipX, data.tendrilTipY, data.tendrilTipZ);
            Vec3 vel = thrown ? computedLaunch : new Vec3(0.0, -0.05, 0.0);
            level.addFreshEntity(new ThrownWindBlockEntity(level, player, state, pos, vel));
            if (thrown) {
                level.sendParticles(ModParticles.WIND_SLASH_STREAK.get(), pos.x, pos.y, pos.z, 12, 0.35, 0.35, 0.35, 0.18);
                level.playSound(null, BlockPos.containing(pos), ModSounds.WIND_LANCE.get(), SoundSource.PLAYERS, 1.0F, data.monsterActive ? 0.80F : 0.98F);
            }
            data.setGrabbedBlockState(null);
        }
        if (data.grabbedEntityId != -1) {
            Entity e = level.getEntity(data.grabbedEntityId);
            if (e instanceof LivingEntity mob && thrown) {
                double vy = Math.max(0.32, computedLaunch.y);
                mob.setDeltaMovement(computedLaunch.x, vy, computedLaunch.z);
                mob.hurtMarked = true;
                mob.resetFallDistance();
                level.sendParticles(ModParticles.WIND_SLASH_STREAK.get(), mob.getX(), mob.getY() + 0.8, mob.getZ(), 14, 0.4, 0.4, 0.4, 0.2);
                level.playSound(null, mob.blockPosition(), ModSounds.WIND_LANCE.get(), SoundSource.PLAYERS, 1.05F, data.monsterActive ? 0.78F : 0.95F);
            }
        }
        data.tendrilActive = false;
        data.grabbedEntityId = -1;
        data.chokeTicks = 0;
        data.soulHandProgress = 0.0F;
    }
}
