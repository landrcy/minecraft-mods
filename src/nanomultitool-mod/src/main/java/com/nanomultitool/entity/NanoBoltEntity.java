package com.nanomultitool.entity;

import com.nanomultitool.registry.ModEntities;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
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
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Glowing crimson energy bolt fired by the Nano Multi-Tool Compound Bow & MEGA Railbow.
 */
public class NanoBoltEntity extends Projectile {
    private static final EntityDataAccessor<Boolean> MEGA =
            SynchedEntityData.defineId(NanoBoltEntity.class, EntityDataSerializers.BOOLEAN);
    private static final DustParticleOptions CRIMSON =
            new DustParticleOptions(new Vector3f(1.0F, 0.10F, 0.16F), 1.1F);
    private static final DustParticleOptions BRIGHT_CORE =
            new DustParticleOptions(new Vector3f(1.0F, 0.55F, 0.55F), 0.75F);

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
        this.pierceLeft = mega ? 3 : 0;
        Vec3 look = owner.getLookAngle().normalize();
        this.setPos(owner.getX() + look.x * 0.7, owner.getEyeY() - 0.12 + look.y * 0.7, owner.getZ() + look.z * 0.7);
        double speed = (mega ? 3.45 : 2.55) * (0.45 + 0.55 * power);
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
        if (life > 65) {
            this.discard();
            return;
        }

        Vec3 vel = this.getDeltaMovement().add(0.0, isMega() ? -0.008 : -0.022, 0.0);
        this.setDeltaMovement(vel);

        if (this.level().isClientSide) {
            int n = isMega() ? 4 : 2;
            for (int i = 0; i < n; i++) {
                double f = i / (double) n;
                this.level().addParticle(i == 0 ? BRIGHT_CORE : CRIMSON,
                        getX() + vel.x * f, getY() + vel.y * f, getZ() + vel.z * f, 0, 0, 0);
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
        float dmg = (isMega() ? 18.0F : 10.5F) * power;
        if (this.getOwner() instanceof LivingEntity living) {
            target.hurt(this.damageSources().mobProjectile(this, living), dmg);
        } else {
            target.hurt(this.damageSources().generic(), dmg);
        }
        Vec3 push = this.getDeltaMovement().normalize().scale(isMega() ? 1.15 : 0.65);
        target.push(push.x, 0.25, push.z);
        target.hurtMarked = true;

        if (isMega()) {
            triggerMegaShockwave();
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
            sl.sendParticles(CRIMSON, getX(), getY(), getZ(), 10, 0.2, 0.2, 0.2, 0.06);
        }
        this.discard();
    }

    private void triggerMegaShockwave() {
        if (!(this.level() instanceof ServerLevel sl)) return;
        sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
        sl.sendParticles(CRIMSON, getX(), getY(), getZ(), 24, 0.75, 0.75, 0.75, 0.12);
        sl.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(),
                SoundSource.PLAYERS, 0.75F, 1.45F);
        List<LivingEntity> splash = sl.getEntitiesOfClass(LivingEntity.class,
                this.getBoundingBox().inflate(3.0), e -> e != this.getOwner() && !hitIds.contains(e.getId()));
        for (LivingEntity mob : splash) {
            mob.hurt(this.damageSources().generic(), 8.0F * power);
            Vec3 away = mob.position().subtract(this.position()).normalize().scale(0.85);
            mob.push(away.x, 0.35, away.z);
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
