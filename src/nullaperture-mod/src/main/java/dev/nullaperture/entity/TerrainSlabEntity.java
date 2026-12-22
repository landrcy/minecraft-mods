package dev.nullaperture.entity;

import dev.nullaperture.ModRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Massive Stink-O-scale off-grid rigid-body terrain island (9x11x9 to 11x12x11).
 * Captures intact hillsides, cliff strata, and full trees with deep tapered rocky undersides
 * (surface-shell culled so 11 colossal islands sync & render smoothly), pours constant cascading
 * falling rock debris & billowing dust trails, and exposes anchor coords for glowing tractor tethers.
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
    private static final EntityDataAccessor<Float> DATA_CORE_X =
            SynchedEntityData.defineId(TerrainSlabEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_CORE_Y =
            SynchedEntityData.defineId(TerrainSlabEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_CORE_Z =
            SynchedEntityData.defineId(TerrainSlabEntity.class, EntityDataSerializers.FLOAT);

    public static final int STATE_SPIRAL = 0;
    public static final int STATE_FROZEN = 1;
    public static final int STATE_FLUNG = 2;

    public record LocalBlock(int dx, int dy, int dz, BlockState state) {}

    private List<LocalBlock> cachedBlocks = null;
    private CompoundTag lastTagRef = null;

    private Vec3 epicenter = Vec3.ZERO;
    private double orbitRadius = 15.0;
    private double orbitAngle = 0.0;
    private double orbitHeight = 4.0;
    private double targetHeight = 14.0;
    private double angularSpeed = 0.028;
    private float rx, ry, rz;
    private float vrX, vrY, vrZ;
    private boolean outerSlab = true;
    private boolean terrainDamage = true;
    private int ageTicks = 0;
    private BlockState debrisSample = Blocks.COBBLESTONE.defaultBlockState();

    public TerrainSlabEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public TerrainSlabEntity(ServerLevel level, BlockPos captureCenter, Vec3 epicenter,
                             boolean outerSlab, boolean terrainDamage, int islandRadius) {
        this(ModRegistries.TERRAIN_SLAB.get(), level);
        this.epicenter = epicenter;
        this.outerSlab = outerSlab;
        this.terrainDamage = terrainDamage;
        this.setPos(captureCenter.getX() + 0.5, captureCenter.getY() + 0.5, captureCenter.getZ() + 0.5);
        this.entityData.set(DATA_CORE_X, (float) epicenter.x);
        this.entityData.set(DATA_CORE_Y, (float) (epicenter.y + NullApertureStrikeEntity.CORE_HEIGHT));
        this.entityData.set(DATA_CORE_Z, (float) epicenter.z);

        double dx = getX() - epicenter.x;
        double dz = getZ() - epicenter.z;
        this.orbitRadius = Math.max(9.5, Math.hypot(dx, dz));
        this.orbitAngle = Math.atan2(dz, dx);
        this.orbitHeight = getY() - epicenter.y;
        this.targetHeight = outerSlab ? (12.0 + random.nextDouble() * 8.0) : (16.5 + random.nextDouble() * 6.5);
        this.angularSpeed = (outerSlab ? 0.022 : 0.036) * (0.85 + random.nextDouble() * 0.30);

        // Weighty monumental tilt (not frantic spinning!)
        this.vrX = (random.nextFloat() - 0.5f) * 0.55f;
        this.vrY = (random.nextFloat() - 0.5f) * 0.85f;
        this.vrZ = (random.nextFloat() - 0.5f) * 0.55f;

        captureMassiveIsland(level, captureCenter, terrainDamage, islandRadius);
    }

    private void captureMassiveIsland(ServerLevel level, BlockPos center, boolean removeSource, int maxRad) {
        Map<BlockPos, BlockState> raw = new HashMap<>();
        long seed = center.asLong() * 31L;

        // Capture massive tapered island: wide grass/cliff top + trees up to +6, jagged tapering rocky spike down to -5!
        for (int dy = -5; dy <= 6; dy++) {
            double rad;
            if (dy >= 1) {
                rad = Math.max(2.2, maxRad - (dy - 1) * 0.35);
            } else if (dy == 0) {
                rad = maxRad + 0.3;
            } else {
                // Dramatic jagged rocky cone underside
                rad = Math.max(0.9, (maxRad + 0.2) * (1.0 + dy / 5.8));
            }
            int ir = (int) Math.ceil(rad + 1);
            for (int dx = -ir; dx <= ir; dx++) {
                for (int dz = -ir; dz <= ir; dz++) {
                    double dist = Math.hypot(dx, dz);
                    double ang = Math.atan2(dz, dx);
                    double jag = 0.82 + 0.26 * Math.sin(ang * 3.0 + seed) + 0.14 * Math.cos(ang * 5.0 - dy);
                    if (dist > rad * jag) continue;

                    BlockPos p = center.offset(dx, dy, dz);
                    BlockState st = level.getBlockState(p);
                    if (st.isAir() || !st.getFluidState().isEmpty()) continue;
                    if (st.getDestroySpeed(level, p) < 0 || st.hasBlockEntity()) continue;
                    if (st.is(ModRegistries.NULL_MONOLITH_BLOCK.get())) continue;

                    raw.put(new BlockPos(dx, dy, dz), st);
                    if (dy <= -1 && st.isSolid()) {
                        debrisSample = st;
                    }
                    if (removeSource) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }

        // Surface-shell cull interior hidden solid cubes so huge 11x12x11 islands sync fast & render cleanly!
        ListTag list = new ListTag();
        for (var e : raw.entrySet()) {
            BlockPos lp = e.getKey();
            BlockState st = e.getValue();
            if (st.canOcclude()
                    && isOccluding(raw.get(lp.above()))
                    && isOccluding(raw.get(lp.below()))
                    && isOccluding(raw.get(lp.north()))
                    && isOccluding(raw.get(lp.south()))
                    && isOccluding(raw.get(lp.east()))
                    && isOccluding(raw.get(lp.west()))) {
                continue;
            }
            CompoundTag entry = new CompoundTag();
            entry.putByte("x", (byte) lp.getX());
            entry.putByte("y", (byte) lp.getY());
            entry.putByte("z", (byte) lp.getZ());
            entry.put("s", NbtUtils.writeBlockState(st));
            list.add(entry);
        }

        CompoundTag root = new CompoundTag();
        root.put("b", list);
        this.entityData.set(DATA_BLOCKS, root);
    }

    private static boolean isOccluding(BlockState st) {
        return st != null && st.canOcclude();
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
        return !tag.contains("b", Tag.TAG_LIST) || tag.getList("b", Tag.TAG_COMPOUND).size() < 8;
    }

    public float getRotX() { return this.entityData.get(DATA_ROT_X); }
    public float getRotY() { return this.entityData.get(DATA_ROT_Y); }
    public float getRotZ() { return this.entityData.get(DATA_ROT_Z); }
    public int getSlabState() { return this.entityData.get(DATA_STATE); }
    public Vec3 getSyncedCorePos() {
        return new Vec3(this.entityData.get(DATA_CORE_X), this.entityData.get(DATA_CORE_Y), this.entityData.get(DATA_CORE_Z));
    }

    public void freezeForVacuum() {
        this.entityData.set(DATA_STATE, STATE_FROZEN);
        setDeltaMovement(Vec3.ZERO);
    }

    public void detonateFrom(Vec3 coreCenter) {
        if (!outerSlab) {
            if (level() instanceof ServerLevel sl) {
                sl.sendParticles(ModRegistries.PARTICLE_VOXEL_ASH.get(), getX(), getY(), getZ(), 28, 3.2, 2.8, 3.2, 0.18);
                sl.sendParticles(ModRegistries.PARTICLE_APERTURE_EMBER.get(), getX(), getY(), getZ(), 24, 2.5, 2.5, 2.5, 0.35);
                sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, debrisSample),
                        getX(), getY(), getZ(), 32, 3.0, 2.5, 3.0, 0.45);
            }
            discard();
            return;
        }

        this.entityData.set(DATA_STATE, STATE_FLUNG);
        Vec3 dir = position().subtract(coreCenter);
        double horiz = Math.max(0.01, Math.hypot(dir.x, dir.z));
        double nx = dir.x / horiz;
        double nz = dir.z / horiz;
        double speed = 1.05 + random.nextDouble() * 0.65;
        setDeltaMovement(nx * speed, 0.48 + random.nextDouble() * 0.38, nz * speed);
        vrX = (random.nextFloat() - 0.5f) * 5.2f;
        vrY = (random.nextFloat() - 0.5f) * 4.5f;
        vrZ = (random.nextFloat() - 0.5f) * 5.2f;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_BLOCKS, new CompoundTag());
        builder.define(DATA_ROT_X, 0.0f);
        builder.define(DATA_ROT_Y, 0.0f);
        builder.define(DATA_ROT_Z, 0.0f);
        builder.define(DATA_STATE, STATE_SPIRAL);
        builder.define(DATA_CORE_X, 0.0f);
        builder.define(DATA_CORE_Y, 0.0f);
        builder.define(DATA_CORE_Z, 0.0f);
    }

    @Override
    public void tick() {
        super.tick();
        ageTicks++;

        if (level().isClientSide) return;
        ServerLevel serverLevel = (ServerLevel) level();
        int state = getSlabState();

        if (state == STATE_SPIRAL) {
            orbitAngle += angularSpeed;
            angularSpeed = Math.min(0.072, angularSpeed + 0.00028);
            orbitRadius = Math.max(outerSlab ? 13.0 : 8.2, orbitRadius - 0.036);
            orbitHeight += (targetHeight - orbitHeight) * 0.024 + 0.035;

            double nx = epicenter.x + Math.cos(orbitAngle) * orbitRadius;
            double ny = epicenter.y + orbitHeight;
            double nz = epicenter.z + Math.sin(orbitAngle) * orbitRadius;
            setPos(nx, ny, nz);

            // Tilt gently up to realistic dramatic island angles
            rx = clampAngle(rx + vrX, 28.0f);
            ry += vrY;
            rz = clampAngle(rz + vrZ, 28.0f);
            syncRot();

            // Constant waterfalls of crumbling rock rubble, billowing dust & tractor-grip embers!
            if (ageTicks % 2 == 0) {
                serverLevel.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, debrisSample),
                        nx + (random.nextDouble() - 0.5) * 4.5, ny - 2.6, nz + (random.nextDouble() - 0.5) * 4.5,
                        5, 1.4, 0.5, 1.4, 0.08);
                serverLevel.sendParticles(ModRegistries.PARTICLE_VOXEL_ASH.get(),
                        nx + (random.nextDouble() - 0.5) * 3.5, ny - 2.4, nz + (random.nextDouble() - 0.5) * 3.5,
                        3, 1.8, 0.7, 1.8, 0.03);
                serverLevel.sendParticles(ModRegistries.PARTICLE_APERTURE_EMBER.get(),
                        nx, ny - 2.8, nz, 2, 1.0, 0.5, 1.0, 0.09);
            }
        } else if (state == STATE_FROZEN) {
            float jitter = (random.nextFloat() - 0.5f) * 0.35f;
            this.entityData.set(DATA_ROT_X, rx + jitter);
            this.entityData.set(DATA_ROT_Z, rz - jitter);
        } else if (state == STATE_FLUNG) {
            Vec3 vel = getDeltaMovement();
            vel = new Vec3(vel.x * 0.985, vel.y - 0.072, vel.z * 0.985);
            setDeltaMovement(vel);
            setPos(getX() + vel.x, getY() + vel.y, getZ() + vel.z);

            rx += vrX;
            ry += vrY;
            rz += vrZ;
            syncRot();

            if (ageTicks % 2 == 0) {
                serverLevel.sendParticles(ModRegistries.PARTICLE_VOXEL_ASH.get(),
                        getX(), getY(), getZ(), 6, 2.2, 1.8, 2.2, 0.06);
                serverLevel.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, debrisSample),
                        getX(), getY() - 1.5, getZ(), 6, 2.0, 1.2, 2.0, 0.16);
            }

            BlockPos below = BlockPos.containing(getX(), getY() - 2.2, getZ());
            if (vel.y < 0 && !serverLevel.getBlockState(below).isAir() && serverLevel.getBlockState(below).isSolid()) {
                crashIntoLandscape(serverLevel);
                discard();
                return;
            }
            if (getY() < serverLevel.getMinBuildHeight() + 2 || ageTicks > 650) {
                discard();
            }
        }

        if (ageTicks > 650) discard();
    }

    private static float clampAngle(float a, float max) {
        return Math.max(-max, Math.min(max, a));
    }

    private void syncRot() {
        this.entityData.set(DATA_ROT_X, rx);
        this.entityData.set(DATA_ROT_Y, ry);
        this.entityData.set(DATA_ROT_Z, rz);
    }

    private void crashIntoLandscape(ServerLevel level) {
        level.sendParticles(ModRegistries.PARTICLE_VOXEL_ASH.get(), getX(), getY() + 1.0, getZ(), 36, 4.2, 2.4, 4.2, 0.16);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, debrisSample),
                getX(), getY() + 0.5, getZ(), 40, 3.8, 2.0, 3.8, 0.25);
        if (!terrainDamage) return;

        List<LocalBlock> blocks = getBlocks(level);
        double radX = Math.toRadians(rx), radY = Math.toRadians(ry), radZ = Math.toRadians(rz);
        double cx = Math.cos(radX), sx = Math.sin(radX);
        double cy = Math.cos(radY), sy = Math.sin(radY);
        double cz = Math.cos(radZ), sz = Math.sin(radZ);

        BlockPos origin = BlockPos.containing(getX(), getY() + 0.5, getZ());
        for (LocalBlock b : blocks) {
            double x = b.dx(), y = b.dy(), z = b.dz();
            double y1 = y * cx - z * sx, z1 = y * sx + z * cx;
            double x2 = x * cy + z1 * sy, z2 = -x * sy + z1 * cy;
            double x3 = x2 * cz - y1 * sz, y3 = x2 * sz + y1 * cz;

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
        return distance < 480.0 * 480.0;
    }
}
