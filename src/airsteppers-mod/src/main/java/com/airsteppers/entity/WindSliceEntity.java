package com.airsteppers.entity;

import com.airsteppers.registry.ModEntities;
import com.airsteppers.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Full-Destructive Pure-White Tempest Crescent Slash.
 * Sweeps a continuous mathematical curved crescent arc between ticks so it NEVER skips blocks
 * or bugs on hit — keeps traveling for 55-120+ blocks carving cleanly through terrain & mobs!
 */
public class WindSliceEntity extends Projectile {
    private static final EntityDataAccessor<Boolean> AMPLIFIED =
            SynchedEntityData.defineId(WindSliceEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> ROLL_ANGLE =
            SynchedEntityData.defineId(WindSliceEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> SCALE =
            SynchedEntityData.defineId(WindSliceEntity.class, EntityDataSerializers.FLOAT);

    private int lifeTicks = 0;
    private final Set<Integer> hitEntityIds = new HashSet<>();

    public WindSliceEntity(EntityType<? extends WindSliceEntity> type, Level level) {
        super(type, level);
    }

    public WindSliceEntity(Level level, LivingEntity owner, boolean amplified) {
        this(level, owner, owner.getLookAngle().normalize(), amplified, amplified ? 1.45F : 1.0F);
    }

    public WindSliceEntity(Level level, LivingEntity owner, Vec3 direction, boolean amplified, float scale) {
        this(ModEntities.WIND_SLICE.get(), level);
        this.setOwner(owner);
        this.entityData.set(AMPLIFIED, amplified);
        this.entityData.set(ROLL_ANGLE, (level.random.nextFloat() - 0.5F) * 24.0F);
        this.entityData.set(SCALE, scale);
        Vec3 dir = direction.normalize();
        this.setPos(
                owner.getX() + dir.x * 1.15,
                owner.getEyeY() - 0.15 + dir.y * 1.15,
                owner.getZ() + dir.z * 1.15
        );
        double speed = amplified ? 2.45 : 1.90;
        this.setDeltaMovement(dir.scale(speed));
    }

    public boolean isAmplified() {
        return this.entityData.get(AMPLIFIED);
    }

    public float getRollAngle() {
        return this.entityData.get(ROLL_ANGLE);
    }

    public float getSliceScale() {
        return this.entityData.get(SCALE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(AMPLIFIED, false);
        builder.define(ROLL_ANGLE, 0.0F);
        builder.define(SCALE, 1.0F);
    }

    @Override
    public void tick() {
        super.tick();
        lifeTicks++;
        // Travels WAY farther and lasts for a long dramatic sweep!
        int maxLife = isAmplified() ? 62 : 44;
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
        Vec3 arcNormal = arcAxis.cross(forward).normalize();

        float sc = getSliceScale();
        double halfWidth = (isAmplified() ? 3.2 : 2.35) * sc;
        double arcDepth = (isAmplified() ? 1.55 : 1.05) * sc;

        if (this.level().isClientSide) {
            int pts = isAmplified() ? 18 : 12;
            for (int i = 0; i <= pts; i++) {
                double u = (i / (double) pts) * 2.0 - 1.0;
                double curveLead = (1.0 - u * u) * arcDepth;
                Vec3 pt = this.position()
                        .add(arcAxis.scale(u * halfWidth))
                        .add(forward.scale(curveLead));
                this.level().addParticle(
                        i % 2 == 0 ? ModParticles.WIND_SLASH_STREAK.get() : ModParticles.WIND_WISP.get(),
                        pt.x, pt.y, pt.z, -vel.x * 0.08, 0.02, -vel.z * 0.08);
            }
        } else {
            // Slice all mobs along the wide crescent sweep
            AABB hitBox = new AABB(this.position(), this.position().add(vel)).inflate(halfWidth, 1.5 * sc, halfWidth);
            List<LivingEntity> targets = this.level().getEntitiesOfClass(
                    LivingEntity.class, hitBox, e -> e != this.getOwner() && !hitEntityIds.contains(e.getId()));
            float dmg = (isAmplified() ? 26.0F : 14.5F) * Math.min(1.3F, sc);
            for (LivingEntity target : targets) {
                hitEntityIds.add(target.getId());
                Entity owner = this.getOwner();
                if (owner instanceof LivingEntity livingOwner) {
                    target.hurt(this.damageSources().mobProjectile(this, livingOwner), dmg);
                } else {
                    target.hurt(this.damageSources().generic(), dmg);
                }
                Vec3 knock = forward.scale(isAmplified() ? 2.45 : 1.65);
                target.push(knock.x, 0.62, knock.z);
                target.hurtMarked = true;
            }

            // Continuous multi-step TRUE CRESCENT carving between pos and pos + vel (zero skipped blocks!)
            int subSteps = 3;
            int samples = isAmplified() ? 17 : 13;
            int thickLayers = isAmplified() ? 2 : 1;
            for (int step = 0; step < subSteps; step++) {
                Vec3 basePos = this.position().add(vel.scale(step / (double) subSteps));
                for (int i = 0; i <= samples; i++) {
                    double u = (i / (double) samples) * 2.0 - 1.0;
                    double taper = 1.0 - u * u;
                    double curveLead = taper * arcDepth;
                    Vec3 pt = basePos.add(arcAxis.scale(u * halfWidth)).add(forward.scale(curveLead));
                    for (int h = -thickLayers; h <= thickLayers; h++) {
                        // Taper thickness toward the sharp crescent tips for a clean crescent trench!
                        if (Math.abs(h) > 0 && taper < 0.35) continue;
                        Vec3 sample = pt.add(arcNormal.scale(h * 0.72));
                        BlockPos bp = BlockPos.containing(sample);
                        BlockState state = this.level().getBlockState(bp);
                        if (state.isAir()) continue;
                        if (canDestroyBlock(state, bp)) {
                            // Clean destructive carving — keeps flying straight through without stopping!
                            this.level().destroyBlock(bp, false, this.getOwner());
                        }
                    }
                }
            }
        }

        this.setPos(this.position().add(vel));
    }

    private boolean canDestroyBlock(BlockState state, BlockPos pos) {
        if (state.is(Blocks.BEDROCK) || state.is(Blocks.END_PORTAL_FRAME)
                || state.is(Blocks.BARRIER) || state.is(Blocks.OBSIDIAN)
                || state.is(Blocks.CRYING_OBSIDIAN)) {
            return false;
        }
        float speed = state.getDestroySpeed(this.level(), pos);
        return speed >= 0.0F;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(AMPLIFIED, tag.getBoolean("Amplified"));
        this.entityData.set(ROLL_ANGLE, tag.getFloat("Roll"));
        this.entityData.set(SCALE, tag.contains("Scale") ? tag.getFloat("Scale") : 1.0F);
        this.lifeTicks = tag.getInt("Life");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Amplified", isAmplified());
        tag.putFloat("Roll", getRollAngle());
        tag.putFloat("Scale", getSliceScale());
        tag.putInt("Life", this.lifeTicks);
    }
}
