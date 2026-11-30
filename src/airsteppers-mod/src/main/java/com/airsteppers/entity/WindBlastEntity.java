package com.airsteppers.entity;

import com.airsteppers.registry.ModEntities;
import com.airsteppers.registry.ModParticles;
import com.airsteppers.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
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

import java.util.List;

/**
 * Razor-sharp pure-white Air Vortex Lance / Wind Dagger fired on quick left-click.
 * Uses custom registered white wind-slash particles and custom sound effects (NOT a circular ball!).
 */
public class WindBlastEntity extends Projectile {
    private static final EntityDataAccessor<Boolean> AMPLIFIED =
            SynchedEntityData.defineId(WindBlastEntity.class, EntityDataSerializers.BOOLEAN);

    private int lifeTicks = 0;

    public WindBlastEntity(EntityType<? extends WindBlastEntity> type, Level level) {
        super(type, level);
    }

    public WindBlastEntity(Level level, LivingEntity owner, boolean amplified) {
        this(ModEntities.WIND_BLAST.get(), level);
        this.setOwner(owner);
        this.entityData.set(AMPLIFIED, amplified);
        Vec3 look = owner.getLookAngle().normalize();
        this.setPos(
                owner.getX() + look.x * 0.85,
                owner.getEyeY() - 0.12 + look.y * 0.85,
                owner.getZ() + look.z * 0.85
        );
        double speed = amplified ? 2.95 : 2.35;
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
        if (lifeTicks > (isAmplified() ? 32 : 24)) {
            this.discard();
            return;
        }

        Vec3 vel = this.getDeltaMovement();
        Vec3 pos = this.position();
        Vec3 next = pos.add(vel);

        if (this.level().isClientSide) {
            int count = isAmplified() ? 4 : 2;
            for (int i = 0; i < count; i++) {
                double frac = i / (double) count;
                this.level().addParticle(
                        i == 0 ? ModParticles.WIND_SLASH_STREAK.get() : ModParticles.WIND_WISP.get(),
                        pos.x + vel.x * frac, pos.y + vel.y * frac, pos.z + vel.z * frac,
                        -vel.x * 0.06, 0.01, -vel.z * 0.06);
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
        double radius = isAmplified() ? 1.35 : 0.85;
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
                || state.is(Blocks.LANTERN)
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
        float dmg = isAmplified() ? 11.5F : 6.0F;
        if (owner instanceof LivingEntity livingOwner) {
            target.hurt(this.damageSources().mobProjectile(this, livingOwner), dmg);
        } else {
            target.hurt(this.damageSources().generic(), dmg);
        }
        Vec3 push = this.getDeltaMovement().normalize().scale(isAmplified() ? 1.65 : 1.05);
        target.push(push.x, 0.38, push.z);
        target.hurtMarked = true;
        burstImpact();
        if (!isAmplified()) {
            this.discard();
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (this.level().isClientSide) return;
        BlockPos hitPos = result.getBlockPos();
        BlockState state = this.level().getBlockState(hitPos);
        if (isFragileObstacle(state, hitPos)) {
            this.level().destroyBlock(hitPos, true, this.getOwner());
            return;
        }
        List<LivingEntity> nearby = this.level().getEntitiesOfClass(
                LivingEntity.class,
                this.getBoundingBox().inflate(isAmplified() ? 2.8 : 1.8),
                e -> e != this.getOwner()
        );
        for (LivingEntity e : nearby) {
            Vec3 away = e.position().subtract(this.position()).normalize().scale(0.95);
            e.push(away.x, 0.35, away.z);
            e.hurtMarked = true;
        }
        burstImpact();
        this.discard();
    }

    private void burstImpact() {
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ModParticles.WIND_SLASH_STREAK.get(), getX(), getY(), getZ(), 10, 0.3, 0.3, 0.3, 0.14);
            sl.sendParticles(ModParticles.WIND_WISP.get(), getX(), getY(), getZ(), 6, 0.25, 0.25, 0.25, 0.08);
            sl.playSound(null, getX(), getY(), getZ(), ModSounds.WIND_LANCE.get(),
                    SoundSource.PLAYERS, 0.65F, 1.25F);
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
