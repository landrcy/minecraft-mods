package com.airsteppers.entity;

import com.airsteppers.registry.ModEntities;
import com.airsteppers.registry.ModParticles;
import com.airsteppers.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * A real block grabbed by the wind tendril and flick-thrown or cannon-hurled through the air.
 * Carries real flick momentum, leaves pure-white wind streaks, smashes mobs, and cleanly settles.
 */
public class ThrownWindBlockEntity extends Projectile {
    private static final EntityDataAccessor<Integer> BLOCK_STATE_ID =
            SynchedEntityData.defineId(ThrownWindBlockEntity.class, EntityDataSerializers.INT);

    private int lifeTicks = 0;

    public ThrownWindBlockEntity(EntityType<? extends ThrownWindBlockEntity> type, Level level) {
        super(type, level);
    }

    public ThrownWindBlockEntity(Level level, LivingEntity owner, BlockState state, Vec3 startPos, Vec3 velocity) {
        this(ModEntities.THROWN_WIND_BLOCK.get(), level);
        this.setOwner(owner);
        this.setBlockState(state);
        this.setPos(startPos);
        this.setDeltaMovement(velocity);
    }

    public void setBlockState(BlockState state) {
        this.entityData.set(BLOCK_STATE_ID, Block.getId(state));
    }

    public BlockState getBlockState() {
        BlockState state = Block.stateById(this.entityData.get(BLOCK_STATE_ID));
        return state.isAir() ? Blocks.COBBLESTONE.defaultBlockState() : state;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(BLOCK_STATE_ID, Block.getId(Blocks.STONE.defaultBlockState()));
    }

    @Override
    public void tick() {
        super.tick();
        lifeTicks++;
        if (lifeTicks > 200) {
            settleAt(this.blockPosition(), false);
            return;
        }

        // Smooth real-physics ballistic arc with gentle aerodynamic drag
        Vec3 vel = this.getDeltaMovement().scale(0.992).add(0.0, -0.038, 0.0);
        this.setDeltaMovement(vel);

        if (this.level().isClientSide) {
            double spd = vel.length();
            this.level().addParticle(ModParticles.WIND_WISP.get(), getX(), getY() + 0.4, getZ(),
                    -vel.x * 0.12, 0.02, -vel.z * 0.12);
            if (spd > 0.55) {
                this.level().addParticle(ModParticles.WIND_SLASH_STREAK.get(), getX(), getY() + 0.4, getZ(),
                        -vel.x * 0.25, -vel.y * 0.25, -vel.z * 0.25);
            }
        }

        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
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
        double speed = this.getDeltaMovement().length();
        float dmg = (float) Math.min(28.0, 6.0 + speed * 7.5);
        if (this.getOwner() instanceof LivingEntity living) {
            target.hurt(this.damageSources().mobProjectile(this, living), dmg);
        } else {
            target.hurt(this.damageSources().fallingBlock(this), dmg);
        }
        Vec3 push = speed > 0.05 ? this.getDeltaMovement().normalize().scale(Math.min(2.6, 0.9 + speed * 0.65)) : Vec3.ZERO;
        target.push(push.x, Math.max(0.45, push.y * 0.6 + 0.35), push.z);
        target.hurtMarked = true;
        settleAt(target.blockPosition(), speed > 0.45);
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (this.level().isClientSide) return;
        BlockPos placePos = result.getBlockPos().relative(result.getDirection());
        settleAt(placePos, this.getDeltaMovement().length() > 0.55);
    }

    private void settleAt(BlockPos pos, boolean shockwave) {
        BlockState state = getBlockState();
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                    getX(), getY() + 0.4, getZ(), 18, 0.45, 0.45, 0.45, 0.14);
            sl.playSound(null, pos, state.getSoundType(sl, pos, this).getPlaceSound(),
                    SoundSource.BLOCKS, 1.0F, 0.92F);
            if (shockwave) {
                sl.sendParticles(ModParticles.WIND_WISP.get(), getX(), getY() + 0.4, getZ(), 16, 0.55, 0.45, 0.55, 0.14);
                sl.sendParticles(ModParticles.WIND_SLASH_STREAK.get(), getX(), getY() + 0.4, getZ(), 10, 0.5, 0.4, 0.5, 0.18);
                sl.playSound(null, pos, ModSounds.WIND_LANCE.get(), SoundSource.PLAYERS, 0.95F, 0.78F);
                List<LivingEntity> splash = sl.getEntitiesOfClass(
                        LivingEntity.class,
                        this.getBoundingBox().inflate(2.6),
                        e -> e != this.getOwner()
                );
                for (LivingEntity mob : splash) {
                    mob.hurt(this.damageSources().generic(), 8.0F);
                    Vec3 away = mob.position().subtract(this.position());
                    if (away.lengthSqr() > 1e-4) away = away.normalize().scale(1.15);
                    mob.push(away.x, 0.42, away.z);
                    mob.hurtMarked = true;
                }
            }
            if (sl.getBlockState(pos).canBeReplaced() && state.canSurvive(sl, pos)) {
                sl.setBlock(pos, state, 3);
            } else {
                ItemStack drop = new ItemStack(state.getBlock().asItem());
                if (!drop.isEmpty()) {
                    sl.addFreshEntity(new ItemEntity(sl, getX(), getY() + 0.3, getZ(), drop));
                }
            }
        }
        this.discard();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(BLOCK_STATE_ID, tag.getInt("BlockStateId"));
        this.lifeTicks = tag.getInt("Life");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("BlockStateId", this.entityData.get(BLOCK_STATE_ID));
        tag.putInt("Life", this.lifeTicks);
    }
}
