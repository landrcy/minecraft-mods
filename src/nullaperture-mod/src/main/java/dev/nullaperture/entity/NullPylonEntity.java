package dev.nullaperture.entity;

import dev.nullaperture.ModRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Sleek orbital containment drop-pylon that streaks from high altitude, slams into the ground,
 * deploys hydraulic stabilizer legs, channels stepped voxel containment beams, and collapses on detonation.
 */
public class NullPylonEntity extends Entity {
    private static final EntityDataAccessor<Boolean> DATA_LANDED =
            SynchedEntityData.defineId(NullPylonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_DEPLOY =
            SynchedEntityData.defineId(NullPylonEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_CHARGE =
            SynchedEntityData.defineId(NullPylonEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_COLLAPSED =
            SynchedEntityData.defineId(NullPylonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_COLLAPSE_ANGLE =
            SynchedEntityData.defineId(NullPylonEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_FACING_YAW =
            SynchedEntityData.defineId(NullPylonEntity.class, EntityDataSerializers.FLOAT);

    private double targetY = 64.0;
    private boolean terrainDamage = true;
    private int lifeTicks = 0;

    public NullPylonEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public NullPylonEntity(ServerLevel level, double x, double z, double groundY, float facingYaw, boolean terrainDamage) {
        this(ModRegistries.NULL_PYLON.get(), level);
        this.targetY = groundY;
        this.terrainDamage = terrainDamage;
        this.setPos(x, groundY + 112.0, z);
        this.entityData.set(DATA_FACING_YAW, facingYaw);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_LANDED, false);
        builder.define(DATA_DEPLOY, 0.0f);
        builder.define(DATA_CHARGE, 0.0f);
        builder.define(DATA_COLLAPSED, false);
        builder.define(DATA_COLLAPSE_ANGLE, 0.0f);
        builder.define(DATA_FACING_YAW, 0.0f);
    }

    public boolean isLanded() { return this.entityData.get(DATA_LANDED); }
    public float getDeployProgress() { return this.entityData.get(DATA_DEPLOY); }
    public float getBeamCharge() { return this.entityData.get(DATA_CHARGE); }
    public boolean isCollapsed() { return this.entityData.get(DATA_COLLAPSED); }
    public float getCollapseAngle() { return this.entityData.get(DATA_COLLAPSE_ANGLE); }
    public float getFacingYaw() { return this.entityData.get(DATA_FACING_YAW); }

    public void setBeamCharge(float charge) {
        this.entityData.set(DATA_CHARGE, Math.max(0.0f, Math.min(1.0f, charge)));
    }

    public void triggerCollapse() {
        this.entityData.set(DATA_COLLAPSED, true);
        this.entityData.set(DATA_CHARGE, 0.0f);
    }

    public Vec3 getEmitterTipPos() {
        return new Vec3(getX(), getY() + 13.8, getZ());
    }

    @Override
    public void tick() {
        super.tick();
        lifeTicks++;

        if (!level().isClientSide && level() instanceof ServerLevel serverLevel) {
            if (!isLanded()) {
                double nextY = getY() - 6.8;
                // Re-query surface height once close
                int surfY = serverLevel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(getX()), (int) Math.floor(getZ()));
                if (surfY > serverLevel.getMinBuildHeight()) {
                    targetY = surfY;
                }
                if (nextY <= targetY) {
                    setPos(getX(), targetY, getZ());
                    this.entityData.set(DATA_LANDED, true);
                    onImpact(serverLevel);
                } else {
                    setPos(getX(), nextY, getZ());
                    for (int i = 0; i < 8; i++) {
                        serverLevel.sendParticles(ModRegistries.PARTICLE_APERTURE_EMBER.get(),
                                getX() + (random.nextDouble() - 0.5) * 1.4,
                                getY() + 3.0 + i * 1.4,
                                getZ() + (random.nextDouble() - 0.5) * 1.4,
                                1, 0.08, 0.4, 0.08, 0.06);
                    }
                }
            } else if (!isCollapsed()) {
                float dep = getDeployProgress();
                if (dep < 1.0f) {
                    this.entityData.set(DATA_DEPLOY, Math.min(1.0f, dep + 0.075f));
                }
                // Subtle crackling amber sparks escaping the floating plasma gaps
                if (getBeamCharge() > 0.1f && lifeTicks % 2 == 0) {
                    serverLevel.sendParticles(ModRegistries.PARTICLE_APERTURE_EMBER.get(),
                            getX() + (random.nextDouble() - 0.5) * 2.2,
                            getY() + 7.5 + random.nextDouble() * 5.5,
                            getZ() + (random.nextDouble() - 0.5) * 2.2,
                            2, 0.2, 0.1, 0.2, 0.08);
                }
            } else {
                float ang = getCollapseAngle();
                if (ang < 48.0f) {
                    this.entityData.set(DATA_COLLAPSE_ANGLE, Math.min(48.0f, ang + 4.5f));
                }
                if (lifeTicks % 2 == 0 && ang < 48.0f) {
                    serverLevel.sendParticles(ModRegistries.PARTICLE_VOXEL_ASH.get(),
                            getX(), getY() + 3.0, getZ(), 6, 1.8, 1.5, 1.8, 0.08);
                }
            }
            if (lifeTicks > 620) {
                discard();
            }
        }
    }

    private void onImpact(ServerLevel serverLevel) {
        serverLevel.playSound(null, blockPosition(), ModRegistries.SOUND_PYLON_IMPACT.get(),
                SoundSource.HOSTILE, 3.4f, 0.94f + random.nextFloat() * 0.12f);

        // Dense billowing radial dust & ember shock ring on obelisk touchdown
        for (int i = 0; i < 48; i++) {
            double a = (i / 48.0) * Math.PI * 2.0;
            double vx = Math.cos(a) * 0.65;
            double vz = Math.sin(a) * 0.65;
            serverLevel.sendParticles(ModRegistries.PARTICLE_VOXEL_ASH.get(),
                    getX() + Math.cos(a) * 2.2, getY() + 0.6, getZ() + Math.sin(a) * 2.2,
                    2, vx, 0.25, vz, 0.22);
            if (i % 2 == 0) {
                serverLevel.sendParticles(ModRegistries.PARTICLE_APERTURE_EMBER.get(),
                        getX() + Math.cos(a) * 1.8, getY() + 0.9, getZ() + Math.sin(a) * 1.8,
                        1, vx * 0.9, 0.45, vz * 0.9, 0.25);
            }
        }

        // Scorch small dark basalt impact pad under pylon if terrain damage is on
        if (terrainDamage) {
            BlockPos base = blockPosition().below();
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (dx * dx + dz * dz <= 5) {
                        BlockPos p = base.offset(dx, 0, dz);
                        if (!serverLevel.getBlockState(p).isAir() && serverLevel.getBlockState(p).getDestroySpeed(serverLevel, p) >= 0) {
                            serverLevel.setBlock(p, (dx * dx + dz * dz <= 2) ? Blocks.POLISHED_BASALT.defaultBlockState() : Blocks.DEEPSLATE.defaultBlockState(), 3);
                        }
                    }
                }
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        targetY = tag.getDouble("TargetY");
        terrainDamage = tag.getBoolean("TerrainDamage");
        lifeTicks = tag.getInt("LifeTicks");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putDouble("TargetY", targetY);
        tag.putBoolean("TerrainDamage", terrainDamage);
        tag.putInt("LifeTicks", lifeTicks);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 420.0 * 420.0;
    }
}
