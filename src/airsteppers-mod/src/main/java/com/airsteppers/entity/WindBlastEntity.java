package com.airsteppers.entity;

import com.airsteppers.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.List;

/**
 * Visible white air blast fired by quick left-click with empty hand.
 * Shatters fragile obstacles and deals snappy wind damage + knockback.
 */
public class WindBlastEntity extends Projectile {
    private static final EntityDataAccessor<Boolean> AMPLIFIED =
            SynchedEntityData.defineId(WindBlastEntity.class, EntityDataSerializers.BOOLEAN);
    private static final DustParticleOptions WIND_WHITE =
            new DustParticleOptions(new Vector3f(0.92F, 0.98F, 1.0F), 1.15F);
    private static final DustParticleOptions WIND_CYAN =
            new DustParticleOptions(new Vector3f(0.68F, 0.95F, 1.0F), 0.9F);

    private int lifeTicks = 0;

    public WindBlastEntity(EntityType<? extends WindBlastEntity> type, Level level) {
        super(type, level);
    }

    public WindBlastEntity(Level level, LivingEntity owner, boolean amplified) {
        this(ModEntities.WIND_BLAST.get(), level);
        this.setOwner(owner);
        this.entityData.set(AMPLIFIED, amplified);
        Vec3 look = owner.getLookAngle();
        this.setPos(
                owner.getX() + look.x * 0.85,
                owner.getEyeY() - 0.12 + look.y * 0.85,
                owner.getZ() + look.z * 0.85
        );
        double speed = amplified ? 2.45 : 1.95;
        this.setDeltaMovement(look.scale(speed));
    }

    public boolean isAmplified() {
        return this.entityData.get(AMPLIFIED);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(AMPLIFIED, false);
    }

    @Override
    public void tick() {
        super.tick();
        lifeTicks++;
        if (lifeTicks > (isAmplified() ? 28 : 22)) {
            this.discard();
            return;
        }

        Vec3 vel = this.getDeltaMovement();
        Vec3 pos = this.position();
        Vec3 next = pos.add(vel);

        // Client-visible crisp white air vortex trail
        if (this.level().isClientSide) {
            int count = isAmplified() ? 4 : 3;
            for (int i = 0; i < count; i++) {
                double frac = i / (double) count;
                double px = pos.x + vel.x * frac + (random.nextDouble() - 0.5) * 0.25;
                double py = pos.y + vel.y * frac + (random.nextDouble() - 0.5) * 0.25;
                double pz = pos.z + vel.z * frac + (random.nextDouble() - 0.5) * 0.25;
                this.level().addParticle(i % 2 == 0 ? WIND_WHITE : WIND_CYAN, px, py, pz, -vel.x * 0.08, 0.02, -vel.z * 0.08);
            }
            if (lifeTicks % 2 == 0) {
                this.level().addParticle(ParticleTypes.CLOUD, pos.x, pos.y, pos.z, 0.0, 0.01, 0.0);
            }
        }

        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS) {
            this.onHit(hit);
        }

        if (!this.level().isClientSide) {
            shatterWeakBlocksAlong(pos, next);
        }

        this.setPos(next);
    }

    private void shatterWeakBlocksAlong(Vec3 from, Vec3 to) {
        double radius = isAmplified() ? 1.15 : 0.75;
        AABB box = new AABB(from, to).inflate(radius);
        BlockPos min = BlockPos.containing(box.minX, box.minY, box.minZ);
        BlockPos max = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
        for (BlockPos bp : BlockPos.betweenClosed(min, max)) {
            BlockState state = this.level().getBlockState(bp);
            if (!state.isAir() && isFragileObstacle(state, bp)) {
                this.level().destroyBlock(bp, true, this.getOwner());
            }
        }
    }

    public static boolean isFragileObstacle(BlockState state, BlockPos pos) {
        if (state.is(BlockTags.LEAVES)
                || state.is(BlockTags.FLOWERS)
                || state.is(BlockTags.CROPS)
                || state.is(BlockTags.REPLACEABLE)
                || state.is(BlockTags.ICE)
                || state.is(Blocks.GLASS)
                || state.is(Blocks.GLASS_PANE)
                || state.is(Blocks.TINTED_GLASS)
                || state.is(Blocks.COBWEB)
                || state.is(Blocks.TORCH)
                || state.is(Blocks.WALL_TORCH)
                || state.is(Blocks.SOUL_TORCH)
                || state.is(Blocks.SOUL_WALL_TORCH)
                || state.is(Blocks.LANTERN)
                || state.is(Blocks.SOUL_LANTERN)
                || state.is(Blocks.SCAFFOLDING)
                || state.is(Blocks.SNOW)
                || state.is(Blocks.DECORATED_POT)
                || state.is(Blocks.BAMBOO)) {
            return true;
        }
        String name = state.getBlock().getDescriptionId();
        return name.contains("glass") || name.contains("pane") || name.contains("leaves") || name.contains("torch");
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (this.level().isClientSide) return;
        Entity target = result.getEntity();
        Entity owner = this.getOwner();
        float dmg = isAmplified() ? 8.5F : 5.0F;
        if (owner instanceof LivingEntity livingOwner) {
            target.hurt(this.damageSources().mobProjectile(this, livingOwner), dmg);
        } else {
            target.hurt(this.damageSources().generic(), dmg);
        }
        Vec3 push = this.getDeltaMovement().normalize().scale(isAmplified() ? 1.45 : 1.0);
        target.push(push.x, 0.36, push.z);
        target.hurtMarked = true;
        burstImpact();
        this.discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (this.level().isClientSide) return;
        BlockPos hitPos = result.getBlockPos();
        BlockState state = this.level().getBlockState(hitPos);
        if (isFragileObstacle(state, hitPos)) {
            this.level().destroyBlock(hitPos, true, this.getOwner());
            // Punch right through weak obstacles
            return;
        }
        // Small AoE knockback on solid wall impact
        List<LivingEntity> nearby = this.level().getEntitiesOfClass(
                LivingEntity.class,
                this.getBoundingBox().inflate(isAmplified() ? 2.4 : 1.6),
                e -> e != this.getOwner()
        );
        for (LivingEntity e : nearby) {
            Vec3 away = e.position().subtract(this.position()).normalize().scale(0.8);
            e.push(away.x, 0.32, away.z);
            e.hurtMarked = true;
        }
        burstImpact();
        this.discard();
    }

    private void burstImpact() {
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.GUST, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
            serverLevel.sendParticles(ParticleTypes.CLOUD, getX(), getY(), getZ(), 8, 0.25, 0.25, 0.25, 0.08);
            serverLevel.playSound(null, getX(), getY(), getZ(), SoundEvents.WIND_CHARGE_BURST.value(),
                    SoundSource.PLAYERS, 0.7F, 1.35F);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(AMPLIFIED, tag.getBoolean("Amplified"));
        this.lifeTicks = tag.getInt("Life");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Amplified", isAmplified());
        tag.putInt("Life", this.lifeTicks);
    }
}
