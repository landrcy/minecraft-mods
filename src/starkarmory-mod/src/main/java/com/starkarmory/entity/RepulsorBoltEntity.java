package com.starkarmory.entity;

import com.starkarmory.registry.ModEntities;
import com.starkarmory.registry.ModParticles;
import com.starkarmory.registry.ModSounds;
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
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Glowing high-velocity Repulsor Blast (Mark 46 & Sentries) or explosive Crab Cannon Energy Bolt (Mark 50).
 */
public class RepulsorBoltEntity extends Projectile {
    private static final EntityDataAccessor<Boolean> DATA_EXPLOSIVE =
            SynchedEntityData.defineId(RepulsorBoltEntity.class, EntityDataSerializers.BOOLEAN);

    private float damage = 12.0f;
    private int lifeTicks = 0;

    public RepulsorBoltEntity(EntityType<? extends RepulsorBoltEntity> type, Level level) {
        super(type, level);
    }

    public static RepulsorBoltEntity create(Level level, LivingEntity owner, Vec3 origin, Vec3 dir, float damage, boolean explosive) {
        RepulsorBoltEntity bolt = new RepulsorBoltEntity(ModEntities.REPULSOR_BOLT.get(), level);
        bolt.setOwner(owner);
        bolt.damage = damage;
        bolt.setExplosive(explosive);
        bolt.setPos(origin.x, origin.y, origin.z);
        double speed = explosive ? 2.65 : 3.10;
        bolt.setDeltaMovement(dir.normalize().scale(speed));
        return bolt;
    }

    public boolean isExplosive() {
        return this.entityData.get(DATA_EXPLOSIVE);
    }

    public void setExplosive(boolean explosive) {
        this.entityData.set(DATA_EXPLOSIVE, explosive);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_EXPLOSIVE, false);
    }

    @Override
    public void tick() {
        super.tick();
        lifeTicks++;
        if (lifeTicks > 60) {
            discard();
            return;
        }

        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS) {
            onHit(hit);
            if (isRemoved()) return;
        }

        Vec3 vel = getDeltaMovement();
        setPos(getX() + vel.x, getY() + vel.y, getZ() + vel.z);

        if (level().isClientSide()) {
            level().addParticle(ModParticles.REPULSOR_SPARK.get(), getX(), getY(), getZ(),
                    -vel.x * 0.08, -vel.y * 0.08, -vel.z * 0.08);
            if (isExplosive()) {
                level().addParticle(ModParticles.THRUSTER_FLAME.get(), getX(), getY(), getZ(), 0, 0, 0);
            }
        }
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        if (!super.canHitEntity(target)) return false;
        Entity owner = getOwner();
        if (owner != null) {
            if (target == owner) return false;
            if (target instanceof IronManSentryEntity sentry && sentry.isOwnedBy(owner.getUUID())) {
                return false;
            }
            if (owner instanceof IronManSentryEntity sentry && sentry.isOwnedBy(target.getUUID())) {
                return false;
            }
        }
        return true;
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (level() instanceof ServerLevel sl) {
            Entity target = result.getEntity();
            Entity owner = getOwner();
            var source = (owner instanceof LivingEntity le)
                    ? sl.damageSources().indirectMagic(this, le)
                    : sl.damageSources().magic();
            target.hurtServer(sl, source, damage);
            Vec3 kb = getDeltaMovement().normalize().scale(isExplosive() ? 1.15 : 0.72);
            target.push(kb.x, 0.28, kb.z);
            detonateEffect(sl, result.getLocation());
            discard();
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (level() instanceof ServerLevel sl) {
            detonateEffect(sl, result.getLocation());
            discard();
        }
    }

    private void detonateEffect(ServerLevel sl, Vec3 pos) {
        sl.sendParticles(ModParticles.REPULSOR_SPARK.get(), pos.x, pos.y, pos.z, isExplosive() ? 22 : 10,
                0.28, 0.28, 0.28, 0.14);
        if (isExplosive()) {
            // Mark 50 Crab Cannon concussive energy splash (non-griefing terrain-safe AoE explosion!)
            sl.sendParticles(ModParticles.SUPERSONIC_SHIMMER.get(), pos.x, pos.y, pos.z, 8, 0.35, 0.35, 0.35, 0.08);
            sl.playSound(null, pos.x, pos.y, pos.z, ModSounds.CRAB_CANNON_FIRE.get(), SoundSource.PLAYERS, 0.9f, 0.85f);
            AABB aoe = AABB.ofSize(pos, 5.5, 5.5, 5.5);
            Entity owner = getOwner();
            var src = (owner instanceof LivingEntity le)
                    ? sl.damageSources().indirectMagic(this, le)
                    : sl.damageSources().magic();
            for (LivingEntity nearby : sl.getEntitiesOfClass(LivingEntity.class, aoe)) {
                if (!canHitEntity(nearby)) continue;
                double d = nearby.position().distanceTo(pos);
                if (d <= 2.8) {
                    float falloff = (float) Math.max(0.35, 1.0 - d / 3.2);
                    nearby.hurtServer(sl, src, damage * 0.75f * falloff);
                    Vec3 away = nearby.position().subtract(pos).normalize().scale(0.85 * falloff);
                    nearby.push(away.x, 0.35, away.z);
                }
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putFloat("damage", damage);
        output.putBoolean("explosive", isExplosive());
        output.putInt("life", lifeTicks);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.damage = input.getFloatOr("damage", 12.0f);
        this.setExplosive(input.getBooleanOr("explosive", false));
        this.lifeTicks = input.getIntOr("life", 0);
    }
}
