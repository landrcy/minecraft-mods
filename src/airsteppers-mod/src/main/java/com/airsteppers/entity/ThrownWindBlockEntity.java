package com.airsteppers.entity;

import com.airsteppers.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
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
 * A real block grabbed by the 20-block wind tendril and hurled through the air.
 * Smashes mobs on impact with wind shockwave and cleanly places or drops the block.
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
        if (lifeTicks > 120) {
            settleAt(this.blockPosition(), false);
            return;
        }

        Vec3 vel = this.getDeltaMovement().add(0.0, -0.045, 0.0);
        this.setDeltaMovement(vel);

        if (this.level().isClientSide) {
            this.level().addParticle(ParticleTypes.CLOUD, getX(), getY() + 0.4, getZ(), 0, 0.02, 0);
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
        float dmg = (float) Math.min(18.0, 7.0 + this.getDeltaMovement().length() * 5.0);
        if (this.getOwner() instanceof LivingEntity living) {
            target.hurt(this.damageSources().mobProjectile(this, living), dmg);
        } else {
            target.hurt(this.damageSources().fallingBlock(this), dmg);
        }
        Vec3 push = this.getDeltaMovement().normalize().scale(1.3);
        target.push(push.x, 0.45, push.z);
        target.hurtMarked = true;
        settleAt(target.blockPosition(), true);
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (this.level().isClientSide) return;
        BlockPos placePos = result.getBlockPos().relative(result.getDirection());
        settleAt(placePos, this.getDeltaMovement().length() > 0.7);
    }

    private void settleAt(BlockPos pos, boolean shockwave) {
        BlockState state = getBlockState();
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                    getX(), getY() + 0.4, getZ(), 16, 0.4, 0.4, 0.4, 0.12);
            sl.playSound(null, pos, state.getSoundType(sl, pos, this).getPlaceSound(),
                    SoundSource.BLOCKS, 1.0F, 0.9F);
            if (shockwave) {
                sl.sendParticles(ParticleTypes.GUST, getX(), getY() + 0.4, getZ(), 1, 0, 0, 0, 0);
                sl.playSound(null, pos, SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.85F, 1.0F);
                List<LivingEntity> splash = sl.getEntitiesOfClass(
                        LivingEntity.class,
                        this.getBoundingBox().inflate(2.2),
                        e -> e != this.getOwner()
                );
                for (LivingEntity mob : splash) {
                    mob.hurt(this.damageSources().generic(), 6.0F);
                    Vec3 away = mob.position().subtract(this.position()).normalize().scale(0.95);
                    mob.push(away.x, 0.35, away.z);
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
