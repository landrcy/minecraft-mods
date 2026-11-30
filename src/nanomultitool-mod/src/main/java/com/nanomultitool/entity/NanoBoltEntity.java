package com.nanomultitool.entity;

import com.nanomultitool.registry.ModEntities;
import com.nanomultitool.registry.ModParticles;
import com.nanomultitool.registry.ModSounds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Custom glowing crimson energy bolt with custom registered particles (ZERO vanilla dust/explosion)
 * and custom synthesized plasma shockwave sound effects!
 */
public class NanoBoltEntity extends Projectile {
    private static final EntityDataAccessor<Boolean> MEGA =
            SynchedEntityData.defineId(NanoBoltEntity.class, EntityDataSerializers.BOOLEAN);

    private float power = 1.0F;
    private int life = 0;
    private int pierceLeft = 0;
    private final Set<Integer> hitIds = new HashSet<>();

    public NanoBoltEntity(EntityType<? extends NanoBoltEntity> type, Level level) {
        super(type, level);
    }

    public NanoBoltEntity(Level level, LivingEntity owner, float power, boolean mega) {
        this(ModEntities.NANO_BOLT.get(), level);
        this.setOwner(owner);
        this.power = power;
        this.entityData.set(MEGA, mega);
        this.pierceLeft = mega ? 4 : 0;
        Vec3 look = owner.getLookAngle().normalize();
        this.setPos(owner.getX() + look.x * 0.75, owner.getEyeY() - 0.10 + look.y * 0.75, owner.getZ() + look.z * 0.75);
        double speed = (mega ? 3.7 : 2.75) * (0.45 + 0.55 * power);
        this.setDeltaMovement(look.scale(speed));
    }

    public boolean isMega() {
        return this.entityData.get(MEGA);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(MEGA, false);
    }

    @Override
    public void tick() {
        super.tick();
        life++;
        if (life > 70) {
            this.discard();
            return;
        }

        Vec3 vel = this.getDeltaMovement().add(0.0, isMega() ? -0.006 : -0.018, 0.0);
        this.setDeltaMovement(vel);

        // Custom registered Nano particles (NO vanilla dust!)
        if (this.level().isClientSide) {
            int n = isMega() ? 4 : 2;
            for (int i = 0; i < n; i++) {
                double f = i / (double) n;
                this.level().addParticle(
                        i == 0 ? ModParticles.CRIMSON_STREAK.get() : ModParticles.NANO_SHARD.get(),
                        getX() + vel.x * f, getY() + vel.y * f, getZ() + vel.z * f,
                        -vel.x * 0.05, 0.01, -vel.z * 0.05);
            }
        }

        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, e -> this.canHitEntity(e) && !hitIds.contains(e.getId()));
        if (hit.getType() != HitResult.Type.MISS) {
            this.onHit(hit);
        }

        this.setPos(this.position().add(vel));
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (this.level().isClientSide) return;
        Entity target = result.getEntity();
        hitIds.add(target.getId());
        float dmg = (isMega() ? 20.0F : 11.5F) * power;
        if (this.getOwner() instanceof LivingEntity living) {
            target.hurt(this.damageSources().mobProjectile(this, living), dmg);
        } else {
            target.hurt(this.damageSources().generic(), dmg);
        }
        Vec3 push = this.getDeltaMovement().normalize().scale(isMega() ? 1.25 : 0.72);
        target.push(push.x, 0.28, push.z);
        target.hurtMarked = true;

        if (isMega()) {
            triggerMegaShockwave();
        } else if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ModParticles.CRIMSON_STREAK.get(), getX(), getY(), getZ(), 10, 0.25, 0.25, 0.25, 0.12);
            sl.playSound(null, getX(), getY(), getZ(), ModSounds.NANO_STRIKE.get(), SoundSource.PLAYERS, 0.65F, 1.35F);
        }

        if (pierceLeft > 0) {
            pierceLeft--;
        } else {
            this.discard();
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (this.level().isClientSide) return;
        if (isMega()) {
            triggerMegaShockwave();
        } else if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ModParticles.NANO_SHARD.get(), getX(), getY(), getZ(), 12, 0.22, 0.22, 0.22, 0.12);
            sl.playSound(null, getX(), getY(), getZ(), ModSounds.NANO_STRIKE.get(), SoundSource.PLAYERS, 0.55F, 1.45F);
        }
        this.discard();
    }

    private void triggerMegaShockwave() {
        if (!(this.level() instanceof ServerLevel sl)) return;
        // 100% custom plasma shockwave ring + crimson shard burst + custom synthesized boom (ZERO vanilla explosions!)
        sl.sendParticles(ModParticles.PLASMA_RING.get(), getX(), getY(), getZ(), 2, 0.05, 0.05, 0.05, 0.0);
        sl.sendParticles(ModParticles.CRIMSON_STREAK.get(), getX(), getY(), getZ(), 26, 0.85, 0.85, 0.85, 0.18);
        sl.sendParticles(ModParticles.NANO_SHARD.get(), getX(), getY(), getZ(), 18, 0.7, 0.7, 0.7, 0.14);
        sl.playSound(null, getX(), getY(), getZ(), ModSounds.MEGA_PLASMA_BOOM.get(),
                SoundSource.PLAYERS, 1.15F, 1.0F);
        List<LivingEntity> splash = sl.getEntitiesOfClass(LivingEntity.class,
                this.getBoundingBox().inflate(3.6), e -> e != this.getOwner() && !hitIds.contains(e.getId()));
        for (LivingEntity mob : splash) {
            mob.hurt(this.damageSources().generic(), 10.0F * power);
            Vec3 away = mob.position().subtract(this.position()).normalize().scale(1.05);
            mob.push(away.x, 0.42, away.z);
            mob.hurtMarked = true;
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(MEGA, tag.getBoolean("Mega"));
        this.power = tag.getFloat("Power");
        this.life = tag.getInt("Life");
        this.pierceLeft = tag.getInt("Pierce");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Mega", isMega());
        tag.putFloat("Power", this.power);
        tag.putInt("Life", this.life);
        tag.putInt("Pierce", this.pierceLeft);
    }
}
