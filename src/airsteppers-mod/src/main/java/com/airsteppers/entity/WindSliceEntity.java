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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Charged large Crescent Wind Slice launched by holding and releasing left-click.
 * Carves cleanly through wood, dirt, stone, sandstone, glass, and leaves in a wide crescent arc.
 */
public class WindSliceEntity extends Projectile {
    private static final EntityDataAccessor<Boolean> AMPLIFIED =
            SynchedEntityData.defineId(WindSliceEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> ROLL_ANGLE =
            SynchedEntityData.defineId(WindSliceEntity.class, EntityDataSerializers.FLOAT);

    private static final DustParticleOptions SLICE_WHITE =
            new DustParticleOptions(new Vector3f(0.95F, 0.99F, 1.0F), 1.55F);
    private static final DustParticleOptions SLICE_CYAN =
            new DustParticleOptions(new Vector3f(0.60F, 0.95F, 1.0F), 1.35F);

    private int lifeTicks = 0;
    private int blocksCarved = 0;
    private final Set<Integer> hitEntityIds = new HashSet<>();

    public WindSliceEntity(EntityType<? extends WindSliceEntity> type, Level level) {
        super(type, level);
    }

    public WindSliceEntity(Level level, LivingEntity owner, boolean amplified) {
        this(ModEntities.WIND_SLICE.get(), level);
        this.setOwner(owner);
        this.entityData.set(AMPLIFIED, amplified);
        this.entityData.set(ROLL_ANGLE, (level.random.nextFloat() - 0.5F) * 28.0F);
        Vec3 look = owner.getLookAngle();
        this.setPos(
                owner.getX() + look.x * 1.1,
                owner.getEyeY() - 0.15 + look.y * 1.1,
                owner.getZ() + look.z * 1.1
        );
        this.setYRot(owner.getYRot());
        this.setXRot(owner.getXRot());
        double speed = amplified ? 2.25 : 1.75;
        this.setDeltaMovement(look.scale(speed));
    }

    public boolean isAmplified() {
        return this.entityData.get(AMPLIFIED);
    }

    public float getRollAngle() {
        return this.entityData.get(ROLL_ANGLE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(AMPLIFIED, false);
        builder.define(ROLL_ANGLE, 0.0F);
    }

    @Override
    public void tick() {
        super.tick();
        lifeTicks++;
        int maxLife = isAmplified() ? 32 : 24;
        if (lifeTicks > maxLife) {
            this.discard();
            return;
        }

        Vec3 vel = this.getDeltaMovement();
        Vec3 forward = vel.lengthSqr() > 1e-5 ? vel.normalize() : new Vec3(0, 0, 1);
        Vec3 upRef = Math.abs(forward.y) > 0.92 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = forward.cross(upRef).normalize();
        Vec3 up = right.cross(forward).normalize();
        double rollRad = Math.toRadians(getRollAngle());
        Vec3 arcAxis = right.scale(Math.cos(rollRad)).add(up.scale(Math.sin(rollRad))).normalize();

        double halfWidth = isAmplified() ? 2.8 : 1.85;

        // Crisp glowing crescent particles along the leading blade edge
        if (this.level().isClientSide) {
            int pts = isAmplified() ? 14 : 10;
            for (int i = 0; i <= pts; i++) {
                double u = (i / (double) pts) * 2.0 - 1.0; // -1..1
                double curveBack = (1.0 - u * u) * (isAmplified() ? 1.15 : 0.78);
                Vec3 pt = this.position()
                        .add(arcAxis.scale(u * halfWidth))
                        .add(forward.scale(curveBack));
                this.level().addParticle(i % 2 == 0 ? SLICE_WHITE : SLICE_CYAN,
                        pt.x, pt.y, pt.z, -vel.x * 0.05, 0.02, -vel.z * 0.05);
            }
            if (lifeTicks % 2 == 0) {
                this.level().addParticle(ParticleTypes.SWEEP_ATTACK, getX(), getY(), getZ(), 0, 0, 0);
            }
        } else {
            // Slice entities along crescent width
            AABB hitBox = this.getBoundingBox().inflate(halfWidth, 1.15, halfWidth);
            List<LivingEntity> targets = this.level().getEntitiesOfClass(
                    LivingEntity.class, hitBox, e -> e != this.getOwner() && !hitEntityIds.contains(e.getId()));
            float dmg = isAmplified() ? 20.0F : 12.0F;
            for (LivingEntity target : targets) {
                hitEntityIds.add(target.getId());
                Entity owner = this.getOwner();
                if (owner instanceof LivingEntity livingOwner) {
                    target.hurt(this.damageSources().mobProjectile(this, livingOwner), dmg);
                } else {
                    target.hurt(this.damageSources().generic(), dmg);
                }
                Vec3 knock = forward.scale(isAmplified() ? 2.1 : 1.45);
                target.push(knock.x, 0.55, knock.z);
                target.hurtMarked = true;
            }

            // Tactical crescent cut through wood, dirt, stone, sandstone, glass, leaves
            int maxCarve = isAmplified() ? 58 : 30;
            int samples = isAmplified() ? 11 : 7;
            for (int i = 0; i <= samples && blocksCarved < maxCarve; i++) {
                double u = (i / (double) samples) * 2.0 - 1.0;
                double curveBack = (1.0 - u * u) * (isAmplified() ? 1.15 : 0.75);
                Vec3 sample = this.position()
                        .add(arcAxis.scale(u * halfWidth))
                        .add(forward.scale(curveBack));
                BlockPos center = BlockPos.containing(sample);
                for (int dy = 0; dy <= (isAmplified() ? 1 : 0); dy++) {
                    BlockPos bp = center.above(dy);
                    BlockState state = this.level().getBlockState(bp);
                    if (state.isAir()) continue;
                    if (canCarveBlock(state, bp)) {
                        this.level().destroyBlock(bp, true, this.getOwner());
                        blocksCarved++;
                    } else if (state.getDestroySpeed(this.level(), bp) < 0 || state.getDestroySpeed(this.level(), bp) > 10.0F) {
                        // Solid bedrock / obsidian stops the slice cleanly
                        if (this.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.GUST, getX(), getY(), getZ(), 2, 0.5, 0.3, 0.5, 0);
                            sl.playSound(null, getX(), getY(), getZ(), SoundEvents.WIND_CHARGE_BURST.value(),
                                    SoundSource.PLAYERS, 1.0F, 0.85F);
                        }
                        this.discard();
                        return;
                    }
                }
            }

            if (blocksCarved >= maxCarve) {
                if (this.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.GUST, getX(), getY(), getZ(), 2, 0.6, 0.3, 0.6, 0);
                }
                this.discard();
                return;
            }
        }

        this.setPos(this.position().add(vel));
    }

    private boolean canCarveBlock(BlockState state, BlockPos pos) {
        if (WindBlastEntity.isFragileObstacle(state, pos)) {
            return true;
        }
        // Protect block entities (chests, furnaces, spawners, etc.)
        BlockEntity be = this.level().getBlockEntity(pos);
        if (be != null) {
            return false;
        }
        float speed = state.getDestroySpeed(this.level(), pos);
        // Carves wood, dirt, sand, stone, cobblestone, sandstone, deepslate (<= 3.5)
        return speed >= 0.0F && speed <= (isAmplified() ? 4.5F : 3.2F);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(AMPLIFIED, tag.getBoolean("Amplified"));
        this.entityData.set(ROLL_ANGLE, tag.getFloat("Roll"));
        this.lifeTicks = tag.getInt("Life");
        this.blocksCarved = tag.getInt("Carved");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Amplified", isAmplified());
        tag.putFloat("Roll", getRollAngle());
        tag.putInt("Life", this.lifeTicks);
        tag.putInt("Carved", this.blocksCarved);
    }
}
