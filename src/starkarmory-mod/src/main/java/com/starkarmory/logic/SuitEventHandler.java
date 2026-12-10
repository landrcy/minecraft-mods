package com.starkarmory.logic;

import com.starkarmory.StarkArmoryMod;
import com.starkarmory.config.StarkConfig;
import com.starkarmory.entity.IronManSentryEntity;
import com.starkarmory.entity.RepulsorBoltEntity;
import com.starkarmory.registry.ModParticles;
import com.starkarmory.registry.ModSounds;
import com.starkarmory.suit.SuitState;
import com.starkarmory.suit.SuitStateManager;
import com.starkarmory.suit.SuitType;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.util.List;

/**
 * Core Fisk-themed Iron Man gameplay loop:
 * - Controlled Flight (look-steering, supersonic boost, hover, dive, barrel roll, Superhero Landing)
 * - Mark 85 Continuous Repulsor / Unibeam Beam (1s charge -> 2s roaring beam dealing 7 energy+fire dmg/hit)
 * - Fisk Passives: 94.8%-96% DR, Metal Skin Fire Shield, Projectile Deflection, Cellular Regen, Water Breathing
 * - Dynamic Fisk Stat Modifiers (Punch Damage, Blade Bonus, Jump Height, Fall Resistance, Sprint Speed)
 */
public final class SuitEventHandler {
    private static final Identifier MOD_PUNCH_ID = Identifier.fromNamespaceAndPath(StarkArmoryMod.MOD_ID, "suit_punch");
    private static final Identifier MOD_JUMP_ID = Identifier.fromNamespaceAndPath(StarkArmoryMod.MOD_ID, "suit_jump");
    private static final Identifier MOD_FALL_ID = Identifier.fromNamespaceAndPath(StarkArmoryMod.MOD_ID, "suit_safe_fall");
    private static final Identifier MOD_SPEED_ID = Identifier.fromNamespaceAndPath(StarkArmoryMod.MOD_ID, "suit_speed");
    private static final Identifier MOD_KB_ID = Identifier.fromNamespaceAndPath(StarkArmoryMod.MOD_ID, "suit_kb_resist");

    private SuitEventHandler() {}

    public static void register() {
        TickEvent.PlayerTickEvent.Post.BUS.addListener(SuitEventHandler::onPlayerTick);
        LivingHurtEvent.BUS.addListener(SuitEventHandler::onLivingHurt);
        LivingFallEvent.BUS.addListener(SuitEventHandler::onLivingFall);
        ProjectileImpactEvent.BUS.addListener(SuitEventHandler::onProjectileImpact);
        PlayerEvent.PlayerLoggedInEvent.BUS.addListener(SuitEventHandler::onPlayerLogin);
        PlayerEvent.PlayerLoggedOutEvent.BUS.addListener(SuitEventHandler::onPlayerLogout);
        PlayerEvent.StartTracking.BUS.addListener(SuitEventHandler::onStartTracking);
        PlayerEvent.Clone.BUS.addListener(SuitEventHandler::onPlayerClone);
    }

    private static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            SuitState state = SuitStateManager.getServer(sp);
            state.suit = SuitType.detectEquipped(sp);
            if (state.suit == SuitType.MARK46) {
                state.transformed = true;
                state.transformProgress = 1.0f;
            }
            SuitStateManager.syncToTracking(sp);
        }
    }

    private static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SuitStateManager.removeServer(event.getEntity().getUUID());
    }

    private static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer subject && event.getEntity() instanceof ServerPlayer viewer) {
            SuitStateManager.syncToViewer(subject, viewer);
        }
    }

    private static void onPlayerClone(PlayerEvent.Clone event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            SuitState state = SuitStateManager.getServer(sp);
            state.resetWhenUnequipped();
            SuitStateManager.syncToTracking(sp);
        }
    }

    private static void onPlayerTick(TickEvent.PlayerTickEvent.Post event) {
        Player player = event.player();
        if (player.level().isClientSide()) {
            tickClientPrediction(player);
            return;
        }
        if (!(player instanceof ServerPlayer sp)) return;

        ServerLevel level = sp.level();
        SuitState state = SuitStateManager.getServer(sp);
        SuitType detected = SuitType.detectEquipped(sp);

        // Handle suit equip / switch / unequip transitions
        if (detected != state.suit) {
            if (detected == SuitType.NONE) {
                state.resetWhenUnequipped();
                clearAttributes(sp);
                if (!sp.isCreative() && !sp.isSpectator()) {
                    sp.setNoGravity(false);
                }
            } else {
                state.suit = detected;
                state.transformed = !detected.nanotech; // Mark 46 is immediately active; Mk50/85 wait for [V]
                state.transformProgress = state.transformed ? 1.0f : 0.0f;
                state.shieldHealth = detected.maxShieldHealth;
                state.metalSkinCharge = 100.0f;
                state.weaponMode = SuitState.WEAPON_NONE;
                state.blockingShield = false;
                state.aiming = false;
                state.beamChargeTicks = 0;
                state.beamFireTicks = 0;
            }
            state.dirty = true;
        }

        // Smooth animation interpolation timers
        float targetTrans = state.transformed ? 1.0f : 0.0f;
        if (Math.abs(state.transformProgress - targetTrans) > 0.001f) {
            state.transformProgress += Math.signum(targetTrans - state.transformProgress) * 0.09f;
            state.transformProgress = Math.max(0.0f, Math.min(1.0f, state.transformProgress));
            state.dirty = true;
        }
        float targetMask = state.maskOpen ? 1.0f : 0.0f;
        if (Math.abs(state.maskOpenProgress - targetMask) > 0.001f) {
            state.maskOpenProgress += Math.signum(targetMask - state.maskOpenProgress) * 0.14f;
            state.maskOpenProgress = Math.max(0.0f, Math.min(1.0f, state.maskOpenProgress));
            state.dirty = true;
        }

        if (state.primaryCooldown > 0) {
            state.primaryCooldown--;
            if (state.primaryCooldown == 0 || state.primaryCooldown % 4 == 0) state.dirty = true;
        }
        if (state.barrelRollTicks > 0) {
            state.barrelRollTicks--;
            state.dirty = true;
        } else if (state.barrelRollTicks < 0) {
            state.barrelRollTicks++;
            state.dirty = true;
        }
        if (state.landingAnimTicks > 0) {
            state.landingAnimTicks--;
            state.dirty = true;
        }

        // Update active Sentry counter periodically
        if (sp.tickCount % 20 == 0) {
            int cnt = SuitActionHandler.countActiveSentries(sp, level);
            if (cnt != state.activeSentryCount) {
                state.activeSentryCount = cnt;
                state.dirty = true;
            }
        }

        if (!state.isSuitActive()) {
            clearAttributes(sp);
            if (sp.isNoGravity()) sp.setNoGravity(false);
            if (state.suit.nanotech && state.naniteEnergy < 100.0f) {
                state.naniteEnergy = Math.min(100.0f, state.naniteEnergy + 0.35f);
                if (sp.tickCount % 10 == 0) state.dirty = true;
            }
            if (state.dirty) SuitStateManager.syncToTracking(sp);
            return;
        }

        // Optional strict 300s Fisk Nanite duration drain
        if (state.suit.nanotech && StarkConfig.STRICT_FISK_NANITE_TIMER.get()) {
            float drainPerTick = 100.0f / Math.max(200, StarkConfig.NANITE_DURATION_TICKS.get());
            state.naniteEnergy = Math.max(0.0f, state.naniteEnergy - drainPerTick);
            if (state.naniteEnergy <= 0.0f) {
                state.transformed = false;
                state.flying = false;
                state.boosting = false;
                state.hovering = false;
                state.weaponMode = SuitState.WEAPON_NONE;
                sp.setNoGravity(false);
                level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.NANITE_RETRACT.get(), SoundSource.PLAYERS, 1.0f, 0.85f);
                state.dirty = true;
            } else if (sp.tickCount % 20 == 0) {
                state.dirty = true;
            }
        } else if (state.naniteEnergy < 100.0f) {
            state.naniteEnergy = 100.0f;
            state.dirty = true;
        }

        // Apply Fisk attributes (Punch Damage, Weapon Damage, Blade Bonus, Jump, Fall Resistance, Sprint Speed)
        applySuitAttributes(sp, state);

        // Water Breathing when helmet mask is closed
        if (state.isMaskClosed() && sp.getAirSupply() < sp.getMaxAirSupply()) {
            sp.setAirSupply(sp.getMaxAirSupply());
        }

        // Cellular Regeneration on Mark 50 & Mark 85 (disabled while Nano Blade is active — exact Fisk rule!)
        if (state.suit.nanotech && state.weaponMode != SuitState.WEAPON_BLADE) {
            if (sp.tickCount % 30 == 0 && sp.getHealth() < sp.getMaxHealth()) {
                sp.heal(1.0f);
            }
        }

        // Metal Skin recharge when not standing in lava/fire
        if (!sp.isInLava() && !sp.isOnFire() && state.metalSkinCharge < 100.0f) {
            state.metalSkinCharge = Math.min(100.0f, state.metalSkinCharge + 0.45f);
            if (sp.tickCount % 10 == 0) state.dirty = true;
        } else if (sp.isOnFire() && state.metalSkinCharge > 0.0f) {
            sp.clearFire();
        }

        // Shield HP regeneration when shield is not currently blocking
        if (state.suit.maxShieldHealth > 0 && !state.blockingShield && state.shieldHealth < state.suit.maxShieldHealth) {
            state.shieldHealth = Math.min(state.suit.maxShieldHealth, state.shieldHealth + 0.35f);
            if (sp.tickCount % 10 == 0) state.dirty = true;
        }

        // ---- MARK 85 CONTINUOUS REPULSOR / UNIBEAM BEAM TICK ----
        tickMark85Beam(sp, state, level);

        // ---- FISK CONTROLLED FLIGHT & SUPERHERO LANDING PHYSICS ----
        tickFlightPhysics(sp, state, true);
        spawnFlightParticles(sp, state, level);

        // Sync periodically during active flight/combat
        state.syncCooldown++;
        if (state.dirty || ((state.flying || state.hovering || state.beamFireTicks > 0 || state.beamChargeTicks > 0) && state.syncCooldown >= 4)) {
            SuitStateManager.syncToTracking(sp);
        }
    }

    private static void tickClientPrediction(Player player) {
        SuitState state = SuitStateManager.getClient(player.getId());
        if (state == null || !state.isSuitActive()) {
            if (player.isLocalPlayer() && player.isNoGravity()) {
                player.setNoGravity(false);
            }
            return;
        }
        // Run identical flight kinematics on local client player for zero-jitter smooth flight!
        if (player.isLocalPlayer()) {
            tickFlightPhysics(player, state, false);
        }
    }

    /**
     * Shared client/server FiskHeroes Controlled Flight kinematics:
     * - Controlled Flight: steer smoothly in look direction, Sprint for supersonic jet boost
     * - Hover Mode: stabilized upright hover
     * - Dive: rapid downward plunge
     * - Superhero Landing: cancels fall damage + ground shockwave on fast touchdown!
     */
    public static void tickFlightPhysics(Player player, SuitState state, boolean isServer) {
        if (player.onGround()) {
            // Check for Superhero Landing impact!
            boolean fastLanding = (state.diving || state.boosting || state.lastFallSpeed < -0.78f);
            if (fastLanding && (state.flying || state.diving || state.lastFallSpeed < -0.95f)) {
                state.flying = false;
                state.boosting = false;
                state.diving = false;
                state.landingAnimTicks = 18;
                state.dirty = true;
                if (isServer && player instanceof ServerPlayer sp) {
                    triggerSuperheroLanding(sp, sp.level());
                }
            } else if (state.flying && state.lastFallSpeed < -0.18f && player.getLookAngle().y < -0.15) {
                state.flying = false;
                state.boosting = false;
                state.dirty = true;
            }
            state.lastFallSpeed = 0.0f;
            if (!state.hovering && !state.flying) {
                if (player.isNoGravity()) player.setNoGravity(false);
                state.flightSpeed = (float) player.getDeltaMovement().horizontalDistance() * 20.0f;
                return;
            }
        } else {
            state.lastFallSpeed = Math.min(state.lastFallSpeed, (float) player.getDeltaMovement().y);
        }

        boolean wantNoGravity = state.flying || state.hovering;
        if (player.isNoGravity() != wantNoGravity) {
            player.setNoGravity(wantNoGravity);
        }

        if (state.flying) {
            player.resetFallDistance();
            Vec3 look = player.getLookAngle().normalize();
            double targetSpeed = state.boosting ? 1.62 : 0.78;
            Vec3 desired = look.scale(targetSpeed);
            // Smooth aerodynamic interpolation
            Vec3 nextVel = player.getDeltaMovement().lerp(desired, state.boosting ? 0.22 : 0.26);
            player.setDeltaMovement(nextVel);
            state.flightSpeed = (float) (nextVel.length() * 20.0);
        } else if (state.diving) {
            Vec3 look = player.getLookAngle().normalize();
            Vec3 diveVec = new Vec3(look.x * 0.95, Math.min(-1.15, look.y * 1.45), look.z * 0.95);
            player.setDeltaMovement(player.getDeltaMovement().lerp(diveVec, 0.25));
            state.flightSpeed = (float) (player.getDeltaMovement().length() * 20.0);
        } else if (state.hovering) {
            player.resetFallDistance();
            Vec3 cur = player.getDeltaMovement();
            boolean jumpHeld;
            boolean shiftHeld;
            float fwdInput;
            float strafeInput;
            if (player instanceof ServerPlayer sp) {
                var inp = sp.getLastClientInput();
                jumpHeld = inp.jump();
                shiftHeld = inp.shift();
                fwdInput = (inp.forward() ? 1.0f : 0.0f) - (inp.backward() ? 1.0f : 0.0f);
                strafeInput = (inp.left() ? 1.0f : 0.0f) - (inp.right() ? 1.0f : 0.0f);
            } else {
                jumpHeld = player.isJumping();
                shiftHeld = player.isShiftKeyDown();
                fwdInput = player.zza;
                strafeInput = player.xxa;
            }
            double vy = cur.y * 0.65;
            if (jumpHeld) {
                vy = 0.36;
            } else if (shiftHeld) {
                vy = -0.36;
            } else {
                // Subtle stabilizing repulsor micro-bob
                vy = Math.sin(player.tickCount * 0.14) * 0.018;
            }
            Vec3 horiz = new Vec3(cur.x, 0, cur.z);
            if (fwdInput != 0 || strafeInput != 0) {
                Vec3 fwd = Vec3.directionFromRotation(0, player.getYRot()).normalize();
                Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
                Vec3 wish = fwd.scale(fwdInput).add(right.scale(-strafeInput));
                if (wish.lengthSqr() > 1e-4) {
                    horiz = horiz.lerp(wish.normalize().scale(0.42), 0.32);
                }
            } else {
                horiz = horiz.scale(0.82);
            }
            player.setDeltaMovement(horiz.x, vy, horiz.z);
            state.flightSpeed = (float) (player.getDeltaMovement().length() * 20.0);
        } else {
            state.flightSpeed = (float) (player.getDeltaMovement().length() * 20.0);
        }
    }

    private static void triggerSuperheroLanding(ServerPlayer player, ServerLevel level) {
        player.resetFallDistance();
        Vec3 pos = player.position();
        level.playSound(null, pos.x, pos.y, pos.z, ModSounds.SUPERHERO_LANDING.get(), SoundSource.PLAYERS, 1.2f, 0.95f);

        // Expanding supersonic dust & plasma shockwave ring!
        for (int i = 0; i < 24; i++) {
            double ang = (Math.PI * 2.0 * i) / 24.0;
            double cx = Math.cos(ang);
            double cz = Math.sin(ang);
            level.sendParticles(ModParticles.SUPERSONIC_SHIMMER.get(),
                    pos.x + cx * 1.2, pos.y + 0.18, pos.z + cz * 1.2, 1, cx * 0.45, 0.06, cz * 0.45, 0.12);
            if (i % 2 == 0) {
                level.sendParticles(ModParticles.REPULSOR_SPARK.get(),
                        pos.x + cx * 0.9, pos.y + 0.25, pos.z + cz * 0.9, 1, cx * 0.3, 0.12, cz * 0.3, 0.1);
            }
        }

        // Shockwave damage & knockback against nearby mobs (never harms own Sentries!)
        AABB box = AABB.ofSize(pos, 10.0, 4.0, 10.0);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (target == player) continue;
            if (target instanceof IronManSentryEntity s && s.isOwnedBy(player.getUUID())) continue;
            double dist = target.position().distanceTo(pos);
            if (dist <= 5.0) {
                float factor = (float) Math.max(0.3, 1.0 - dist / 5.5);
                target.hurtServer(level, level.damageSources().playerAttack(player), 9.0f * factor);
                Vec3 away = target.position().subtract(pos).multiply(1, 0, 1);
                if (away.lengthSqr() > 1e-4) {
                    away = away.normalize().scale(1.35 * factor);
                    target.push(away.x, 0.55 * factor, away.z);
                }
            }
        }
    }

    private static void spawnFlightParticles(ServerPlayer player, SuitState state, ServerLevel level) {
        if (state.flying) {
            Vec3 back = player.getLookAngle().scale(-0.75);
            Vec3 base = player.position().add(0, 0.35, 0).add(back);
            level.sendParticles(ModParticles.THRUSTER_FLAME.get(), base.x, base.y, base.z,
                    state.boosting ? 4 : 2, 0.18, 0.12, 0.18, 0.05);
            if (state.boosting && player.tickCount % 3 == 0) {
                level.sendParticles(ModParticles.SUPERSONIC_SHIMMER.get(), base.x, base.y + 0.3, base.z,
                        2, 0.28, 0.28, 0.28, 0.02);
            }
        } else if (state.hovering && player.tickCount % 2 == 0) {
            level.sendParticles(ModParticles.THRUSTER_FLAME.get(),
                    player.getX(), player.getY() + 0.08, player.getZ(), 2, 0.22, 0.04, 0.22, 0.04);
        }
    }

    private static void tickMark85Beam(ServerPlayer player, SuitState state, ServerLevel level) {
        if (state.suit != SuitType.MARK85) {
            state.beamChargeTicks = 0;
            state.beamFireTicks = 0;
            return;
        }

        if (state.beamChargeTicks > 0) {
            if (!state.aiming) {
                state.beamChargeTicks = 0;
                state.dirty = true;
                return;
            }
            state.beamChargeTicks++;
            Vec3 chest = player.getEyePosition().add(0, -0.35, 0).add(player.getLookAngle().scale(0.55));
            level.sendParticles(ModParticles.REPULSOR_SPARK.get(), chest.x, chest.y, chest.z,
                    3, 0.25, 0.25, 0.25, 0.04);
            if (state.beamChargeTicks >= 20) {
                // 1.0s charge complete -> fire roaring 2.0s continuous beam!
                state.beamChargeTicks = 0;
                state.beamFireTicks = 40;
                state.primaryCooldown = SuitType.MARK85.primaryCooldownTicks;
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.UNIBEAM_FIRE.get(), SoundSource.PLAYERS, 1.15f, 1.0f);
                state.dirty = true;
            }
        }

        if (state.beamFireTicks > 0) {
            state.beamFireTicks--;
            Vec3 start = player.getEyePosition().add(0, -0.25, 0);
            Vec3 look = player.getLookAngle().normalize();
            double range = 36.0;
            Vec3 end = start.add(look.scale(range));

            BlockHitResult blockHit = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (blockHit.getType() != HitResult.Type.MISS) {
                end = blockHit.getLocation();
            }

            // Spawn dense plasma trail along beam
            double len = start.distanceTo(end);
            for (double d = 1.5; d < len; d += 2.6) {
                Vec3 pt = start.add(look.scale(d));
                level.sendParticles(ModParticles.REPULSOR_SPARK.get(), pt.x, pt.y, pt.z, 1, 0.06, 0.06, 0.06, 0.01);
            }
            level.sendParticles(ModParticles.THRUSTER_FLAME.get(), end.x, end.y, end.z, 3, 0.16, 0.16, 0.16, 0.05);

            // Deal 7.0 Energy + Fire damage every 4 ticks to entities intersected by beam
            if (state.beamFireTicks % 4 == 0) {
                AABB beamBox = new AABB(start, end).inflate(1.1);
                List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, beamBox,
                        e -> e != player && e.isAlive() && !(e instanceof IronManSentryEntity s && s.isOwnedBy(player.getUUID())));
                for (LivingEntity target : candidates) {
                    AABB hitBox = target.getBoundingBox().inflate(0.55);
                    if (hitBox.clip(start, end).isPresent()) {
                        target.hurtServer(level, level.damageSources().indirectMagic(player, player), 7.0f);
                        target.igniteForSeconds(3.0f);
                        target.push(look.x * 0.25, 0.08, look.z * 0.25);
                        level.sendParticles(ModParticles.REPULSOR_SPARK.get(),
                                target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                                8, 0.25, 0.35, 0.25, 0.1);
                    }
                }
            }
            if (state.beamFireTicks == 0) {
                state.aiming = false;
                state.dirty = true;
            }
        }
    }

    private static void applySuitAttributes(ServerPlayer player, SuitState state) {
        SuitType suit = state.suit;
        boolean bladeActive = state.weaponMode == SuitState.WEAPON_BLADE;
        double punchBonus = suit.punchDamageBonus + (bladeActive ? suit.bladeExtraDamage : 0.0);
        double jumpBonus = (suit.jumpBonus + (bladeActive ? 1.0 : 0.0)) * 0.12;
        double safeFallBonus = suit.fallResistance + (bladeActive ? 1.5 : 0.0);
        double speedMult = suit.sprintSpeedBonus;

        setTransientMod(player.getAttribute(Attributes.ATTACK_DAMAGE), MOD_PUNCH_ID, punchBonus, AttributeModifier.Operation.ADD_VALUE);
        setTransientMod(player.getAttribute(Attributes.JUMP_STRENGTH), MOD_JUMP_ID, jumpBonus, AttributeModifier.Operation.ADD_VALUE);
        setTransientMod(player.getAttribute(Attributes.SAFE_FALL_DISTANCE), MOD_FALL_ID, safeFallBonus, AttributeModifier.Operation.ADD_VALUE);
        setTransientMod(player.getAttribute(Attributes.MOVEMENT_SPEED), MOD_SPEED_ID, speedMult, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        setTransientMod(player.getAttribute(Attributes.KNOCKBACK_RESISTANCE), MOD_KB_ID, 0.45, AttributeModifier.Operation.ADD_VALUE);
    }

    private static void clearAttributes(ServerPlayer player) {
        removeMod(player.getAttribute(Attributes.ATTACK_DAMAGE), MOD_PUNCH_ID);
        removeMod(player.getAttribute(Attributes.JUMP_STRENGTH), MOD_JUMP_ID);
        removeMod(player.getAttribute(Attributes.SAFE_FALL_DISTANCE), MOD_FALL_ID);
        removeMod(player.getAttribute(Attributes.MOVEMENT_SPEED), MOD_SPEED_ID);
        removeMod(player.getAttribute(Attributes.KNOCKBACK_RESISTANCE), MOD_KB_ID);
    }

    private static void setTransientMod(AttributeInstance inst, Identifier id, double amount, AttributeModifier.Operation op) {
        if (inst == null) return;
        AttributeModifier existing = inst.getModifier(id);
        if (existing != null && Math.abs(existing.amount() - amount) < 1e-4) return;
        inst.removeModifier(id);
        if (Math.abs(amount) > 1e-4) {
            inst.addTransientModifier(new AttributeModifier(id, amount, op));
        }
    }

    private static void removeMod(AttributeInstance inst, Identifier id) {
        if (inst != null) {
            inst.removeModifier(id);
        }
    }

    private static boolean onLivingHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return false;
        SuitState state = SuitStateManager.getServer(player);
        if (!state.isSuitActive()) return false;

        DamageSource src = event.getSource();
        if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;

        ServerLevel level = player.level();

        // 1. Fire Immunity + Fisk Orange Metal Skin Gauge!
        if (src.is(DamageTypeTags.IS_FIRE)) {
            if (state.metalSkinCharge > 0.0f) {
                float drain = src.is(DamageTypeTags.IS_EXPLOSION) ? 10.0f : (player.isInLava() ? 4.5f : 0.8f);
                state.metalSkinCharge = Math.max(0.0f, state.metalSkinCharge - drain);
                state.dirty = true;
                event.setAmount(0.0f);
                return true;
            }
        }

        // 2. Active Nano / Holographic Shield Blocking!
        if (state.blockingShield && state.weaponMode == SuitState.WEAPON_SHIELD && state.shieldHealth > 0.0f) {
            float dmg = event.getAmount();
            float absorbed = Math.min(dmg, state.shieldHealth);
            state.shieldHealth = Math.max(0.0f, state.shieldHealth - absorbed * 1.4f);
            state.dirty = true;
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.ARMOR_DEFLECT.get(), SoundSource.PLAYERS, 0.9f, 1.25f);
            level.sendParticles(ModParticles.REPULSOR_SPARK.get(),
                    player.getX(), player.getY() + 1.15, player.getZ(), 10, 0.35, 0.35, 0.35, 0.08);
            if (absorbed >= dmg) {
                event.setAmount(0.0f);
                return true;
            }
            event.setAmount(dmg - absorbed);
        }

        // 3. Barrel Roll evasive grazing reduction
        if (state.barrelRollTicks != 0) {
            event.setAmount(event.getAmount() * 0.25f);
        }

        // 4. FiskHeroes Tier Damage Reduction (94.8% Mk46, 96.0% Mk50/85!)
        float dr = state.effectiveDamageReduction();
        float reduced = event.getAmount() * (1.0f - dr);
        event.setAmount(Math.max(0.0f, reduced));
        return false;
    }

    private static void onLivingFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        SuitState state = SuitStateManager.getServer(player);
        if (!state.isSuitActive()) return;

        if (state.flying || state.hovering || state.diving || state.landingAnimTicks > 0 || state.lastFallSpeed < -0.78f) {
            event.setDamageMultiplier(0.0f);
            event.setDistance(0.0);
        }
    }

    private static void onProjectileImpact(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof EntityHitResult ehr)) return;
        Entity hit = ehr.getEntity();
        if (!(hit instanceof ServerPlayer player)) return;
        SuitState state = SuitStateManager.getServer(player);
        if (!state.isSuitActive()) return;

        Projectile proj = event.getProjectile();
        if (proj instanceof RepulsorBoltEntity) return;
        if (proj.getOwner() == player) return;

        event.setImpactResult(ProjectileImpactEvent.ImpactResult.SKIP_ENTITY);
        Vec3 bounce = proj.getDeltaMovement().scale(-0.45).add(0, 0.25, 0);
        proj.setDeltaMovement(bounce);
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                ModSounds.ARMOR_DEFLECT.get(), SoundSource.PLAYERS, 0.85f, 1.05f + level.getRandom().nextFloat() * 0.25f);
        level.sendParticles(ModParticles.REPULSOR_SPARK.get(),
                proj.getX(), proj.getY(), proj.getZ(), 6, 0.12, 0.12, 0.12, 0.1);
    }
}
