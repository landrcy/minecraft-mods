package dev.nullaperture.entity;

import dev.nullaperture.ModRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Impossible off-grid rigid-body terrain slab.
 * Captures a real tapered multi-block cluster (grass, trees, stone, ores) from the world,
 * syncs the exact block states to clients, orbits/spirals at arbitrary 3D tilt angles,
 * freezes during dead silence, and slams back into the landscape permanently on Phase Collapse.
 */
public class TerrainSlabEntity extends Entity {
    private static final EntityDataAccessor<CompoundTag> DATA_BLOCKS =
            SynchedEntityData.defineId(TerrainSlabEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Float> DATA_ROT_X =
            SynchedEntityData.defineId(TerrainSlabEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_ROT_Y =
            SynchedEntityData.defineId(TerrainSlabEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_ROT_Z =
            SynchedEntityData.defineId(TerrainSlabEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(TerrainSlabEntity.class, EntityDataSerializers.INT);

    public static final int STATE_SPIRAL = 0;
    public static final int STATE_FROZEN = 1;
    public static final int STATE_FLUNG = 2;

    public record LocalBlock(int dx, int dy, int dz, BlockState state) {}

    // Client-side decoded block cache
    private List<LocalBlock> cachedBlocks = null;
    private CompoundTag lastTagRef = null;

    // Server-side orbital/physics state
    private Vec3 epicenter = Vec3.ZERO;
    private double orbitRadius = 14.0;
    private double orbitAngle = 0.0;
    private double orbitHeight = 4.0;
    private double angularSpeed = 0.04;
    private float rx, ry, rz;
    private float vrX, vrY, vrZ;
    private boolean outerSlab = true;
    private boolean terrainDamage = true;
    private int ageTicks = 0;

    public TerrainSlabEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public TerrainSlabEntity(ServerLevel level, BlockPos captureCenter, Vec3 epicenter,
                             boolean outerSlab, boolean terrainDamage) {
        this(ModRegistries.TERRAIN_SLAB.get(), level);
        this.epicenter = epicenter;
        this.outerSlab = outerSlab;
        this.terrainDamage = terrainDamage;
        this.setPos(captureCenter.getX() + 0.5, captureCenter.getY() + 0.5, captureCenter.getZ() + 0.5);

        double dx = getX() - epicenter.x;
        double dz = getZ() - epicenter.z;
        this.orbitRadius = Math.max(5.5, Math.hypot(dx, dz));
        this.orbitAngle = Math.atan2(dz, dx);
        this.orbitHeight = getY() - epicenter.y;
        this.angularSpeed = (outerSlab ? 0.032 : 0.052) * (0.85 + random.nextDouble() * 0.35);

        this.vrX = (random.nextFloat() - 0.5f) * 1.4f;
        this.vrY = (random.nextFloat() - 0.5f) * 1.8f;
        this.vrZ = (random.nextFloat() - 0.5f) * 1.4f;

        captureFromWorld(level, captureCenter, terrainDamage);
    }

    private void captureFromWorld(ServerLevel level, BlockPos center, boolean removeSource) {
        ListTag list = new ListTag();
        // Tapered jagged island shape: wider grass/surface cap (radius 2), narrower rocky underside!
        for (int dy = -2; dy <= 3; dy++) {
            int rad = (dy >= 0) ? 2 : (dy == -1 ? 1 : 1);
            for (int dx = -rad; dx <= rad; dx++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    int distSq = dx * dx + dz * dz;
                    if (dy >= 2 && distSq > 2) continue;
                    if (dy == -2 && distSq > 1) continue;
                    if (distSq > rad * rad + 1) continue;

                    BlockPos p = center.offset(dx, dy, dz);
                    BlockState st = level.getBlockState(p);
                    if (st.isAir() || !st.getFluidState().isEmpty()) continue;
                    if (st.getDestroySpeed(level, p) < 0 || st.hasBlockEntity()) continue;
                    if (st.is(ModRegistries.NULL_MONOLITH_BLOCK.get())) continue;

                    CompoundTag entry = new CompoundTag();
                    entry.putByte("x", (byte) dx);
                    entry.putByte("y", (byte) dy);
                    entry.putByte("z", (byte) dz);
                    entry.put("s", NbtUtils.writeBlockState(st));
                    list.add(entry);

                    if (removeSource) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
        CompoundTag root = new CompoundTag();
        root.put("b", list);
        this.entityData.set(DATA_BLOCKS, root);
    }

    public List<LocalBlock> getBlocks(Level level) {
        CompoundTag tag = this.entityData.get(DATA_BLOCKS);
        if (cachedBlocks != null && tag == lastTagRef) {
            return cachedBlocks;
        }
        lastTagRef = tag;
        List<LocalBlock> out = new ArrayList<>();
        if (tag.contains("b", Tag.TAG_LIST)) {
            ListTag list = tag.getList("b", Tag.TAG_COMPOUND);
            var lookup = level.holderLookup(Registries.BLOCK);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag e = list.getCompound(i);
                BlockState st = NbtUtils.readBlockState(lookup, e.getCompound("s"));
                if (!st.isAir()) {
                    out.add(new LocalBlock(e.getByte("x"), e.getByte("y"), e.getByte("z"), st));
                }
            }
        }
        cachedBlocks = out;
        return out;
    }

    public boolean isEmpty() {
        CompoundTag tag = this.entityData.get(DATA_BLOCKS);
        return !tag.contains("b", Tag.TAG_LIST) || tag.getList("b", Tag.TAG_COMPOUND).isEmpty();
    }

    public float getRotX() { return this.entityData.get(DATA_ROT_X); }
    public float getRotY() { return this.entityData.get(DATA_ROT_Y); }
    public float getRotZ() { return this.entityData.get(DATA_ROT_Z); }
    public int getSlabState() { return this.entityData.get(DATA_STATE); }

    public void freezeForVacuum() {
        this.entityData.set(DATA_STATE, STATE_FROZEN);
        setDeltaMovement(Vec3.ZERO);
    }

    public void detonateFrom(Vec3 coreCenter) {
        if (!outerSlab) {
            // Inner slabs are crushed into voxel ash & embers at the singularity
            if (level() instanceof ServerLevel sl) {
                sl.sendParticles(ModRegistries.PARTICLE_VOXEL_ASH.get(), getX(), getY(), getZ(), 10, 1.4, 1.4, 1.4, 0.14);
                sl.sendParticles(ModRegistries.PARTICLE_APERTURE_EMBER.get(), getX(), getY(), getZ(), 6, 1.0, 1.0, 1.0, 0.22);
            }
            discard();
            return;
        }

        // Outer slabs are violently hurled outward across the perimeter to crash permanently!
        this.entityData.set(DATA_STATE, STATE_FLUNG);
        Vec3 dir = position().subtract(coreCenter);
        double horiz = Math.max(0.01, Math.hypot(dir.x, dir.z));
        double nx = dir.x / horiz;
        double nz = dir.z / horiz;
        double speed = 1.15 + random.nextDouble() * 0.75;
        setDeltaMovement(nx * speed, 0.55 + random.nextDouble() * 0.45, nz * speed);
        vrX = (random.nextFloat() - 0.5f) * 9.5f;
        vrY = (random.nextFloat() - 0.5f) * 8.0f;
        vrZ = (random.nextFloat() - 0.5f) * 9.5f;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_BLOCKS, new CompoundTag());
        builder.define(DATA_ROT_X, 0.0f);
        builder.define(DATA_ROT_Y, 0.0f);
        builder.define(DATA_ROT_Z, 0.0f);
        builder.define(DATA_STATE, STATE_SPIRAL);
    }

    @Override
    public void tick() {
        super.tick();
        ageTicks++;

        if (level().isClientSide) return;
        ServerLevel serverLevel = (ServerLevel) level();
        int state = getSlabState();

        if (state == STATE_SPIRAL) {
            // Smoothly pull inward, lift off the earth, accelerate orbit, and tilt off-grid
            orbitAngle += angularSpeed;
            angularSpeed = Math.min(0.115, angularSpeed + 0.00045);
            orbitRadius = Math.max(outerSlab ? 9.5 : 4.2, orbitRadius - 0.048);
            double targetH = outerSlab ? 11.5 : 14.5;
            orbitHeight += (targetH - orbitHeight) * 0.025 + 0.04;

            double nx = epicenter.x + Math.cos(orbitAngle) * orbitRadius;
            double ny = epicenter.y + orbitHeight;
            double nz = epicenter.z + Math.sin(orbitAngle) * orbitRadius;
            setPos(nx, ny, nz);

            rx += vrX;
            ry += vrY;
            rz += vrZ;
            syncRot();

            if (ageTicks % 6 == 0) {
                serverLevel.sendParticles(ModRegistries.PARTICLE_VOXEL_ASH.get(),
                        nx, ny - 1.5, nz, 1, 0.6, 0.3, 0.6, 0.02);
            }
        } else if (state == STATE_FROZEN) {
            // Dead silence: suspended mid-air with eerie micro-tremor
            float jitter = (random.nextFloat() - 0.5f) * 0.45f;
            this.entityData.set(DATA_ROT_X, rx + jitter);
            this.entityData.set(DATA_ROT_Z, rz - jitter);
        } else if (state == STATE_FLUNG) {
            Vec3 vel = getDeltaMovement();
            vel = new Vec3(vel.x * 0.985, vel.y - 0.075, vel.z * 0.985);
            setDeltaMovement(vel);
            setPos(getX() + vel.x, getY() + vel.y, getZ() + vel.z);

            rx += vrX;
            ry += vrY;
            rz += vrZ;
            syncRot();

            if (ageTicks % 2 == 0) {
                serverLevel.sendParticles(ModRegistries.PARTICLE_VOXEL_ASH.get(),
                        getX(), getY(), getZ(), 2, 0.9, 0.9, 0.9, 0.04);
            }

            // Check ground impact
            BlockPos below = BlockPos.containing(getX(), getY() - 1.2, getZ());
            if (vel.y < 0 && !serverLevel.getBlockState(below).isAir() && serverLevel.getBlockState(below).isSolid()) {
                crashIntoLandscape(serverLevel);
                discard();
                return;
            }
            if (getY() < serverLevel.getMinBuildHeight() + 2 || ageTicks > 650) {
                discard();
            }
        }

        if (ageTicks > 650) {
            discard();
        }
    }

    private void syncRot() {
        this.entityData.set(DATA_ROT_X, rx);
        this.entityData.set(DATA_ROT_Y, ry);
        this.entityData.set(DATA_ROT_Z, rz);
    }

    /**
     * Permanently bakes the tumbled, tilted terrain slab into the world as a jagged crashed island ridge.
     */
    private void crashIntoLandscape(ServerLevel level) {
        level.sendParticles(ModRegistries.PARTICLE_VOXEL_ASH.get(), getX(), getY() + 0.5, getZ(), 18, 2.2, 1.4, 2.2, 0.14);
        if (!terrainDamage) return;

        List<LocalBlock> blocks = getBlocks(level);
        double radX = Math.toRadians(rx);
        double radY = Math.toRadians(ry);
        double radZ = Math.toRadians(rz);
        double cx = Math.cos(radX), sx = Math.sin(radX);
        double cy = Math.cos(radY), sy = Math.sin(radY);
        double cz = Math.cos(radZ), sz = Math.sin(radZ);

        BlockPos origin = BlockPos.containing(getX(), getY() + 0.5, getZ());
        for (LocalBlock b : blocks) {
            // Apply full 3D rotation matrix so crashed slabs bake into genuinely tilted jagged formations!
            double x = b.dx(), y = b.dy(), z = b.dz();
            // Rotate X
            double y1 = y * cx - z * sx;
            double z1 = y * sx + z * cx;
            // Rotate Y
            double x2 = x * cy + z1 * sy;
            double z2 = -x * sy + z1 * cy;
            // Rotate Z
            double x3 = x2 * cz - y1 * sz;
            double y3 = x2 * sz + y1 * cz;

            BlockPos place = origin.offset((int) Math.round(x3), (int) Math.round(y3), (int) Math.round(z2));
            if (level.isInWorldBounds(place)) {
                BlockState cur = level.getBlockState(place);
                if (cur.getDestroySpeed(level, place) >= 0 && !cur.is(ModRegistries.NULL_MONOLITH_BLOCK.get())) {
                    level.setBlock(place, b.state(), 2);
                }
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Blocks")) this.entityData.set(DATA_BLOCKS, tag.getCompound("Blocks"));
        ageTicks = tag.getInt("Age");
        terrainDamage = tag.getBoolean("TerrainDamage");
        outerSlab = tag.getBoolean("OuterSlab");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("Blocks", this.entityData.get(DATA_BLOCKS));
        tag.putInt("Age", ageTicks);
        tag.putBoolean("TerrainDamage", terrainDamage);
        tag.putBoolean("OuterSlab", outerSlab);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 420.0 * 420.0;
    }
}
