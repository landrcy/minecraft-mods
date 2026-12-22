package dev.nullaperture.entity;

import dev.nullaperture.ModRegistries;
import dev.nullaperture.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Master 28-second (560-tick) choreographer for P-07 "NULL APERTURE" (Phase Collapse).
 *
 * Timeline:
 *  Act 1 (0-80):    3 sleek orbital drop-pylons impact in an equilateral triangle & ignite the voxel containment prism.
 *  Act 2 (80-230):  22 real multi-block terrain slabs tear loose, tilt off-grid, and spiral inward as drone swells.
 *  Act 3 (230-276): Vacuum drain cuts all sound -> 1.6s of chilling DEAD SILENCE while slabs freeze & core contracts.
 *  Act 4 (276-360): Phase Collapse detonation! Voxel shockwave ring expands outward (distance-delayed boom + shake),
 *                   jagged fractured crater carves, outer slabs fling & crash permanently, Dead Null Monolith forms.
 *  Act 5 (360-560): Dense stepped voxel ash/dust plumes billow across the scar before letterbox bars cleanly withdraw.
 */
public class NullApertureStrikeEntity extends Entity {
    public static final int TOTAL_TICKS = 560;
    public static final int ACT2_START = 80;
    public static final int VACUUM_START = 230;
    public static final int DETONATION_TICK = 276;
    public static final int FALLOUT_START = 340;
    public static final double PYLON_RADIUS = 25.0;
    public static final double CORE_HEIGHT = 21.0;

    private static final EntityDataAccessor<Integer> DATA_TICK =
            SynchedEntityData.defineId(NullApertureStrikeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_PYLON_Y0 =
            SynchedEntityData.defineId(NullApertureStrikeEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_PYLON_Y1 =
            SynchedEntityData.defineId(NullApertureStrikeEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_PYLON_Y2 =
            SynchedEntityData.defineId(NullApertureStrikeEntity.class, EntityDataSerializers.FLOAT);

    private boolean terrainDamage = true;
    private boolean knockback = true;
    private boolean cinemaMode = true;

    private final List<NullPylonEntity> pylons = new ArrayList<>();
    private final List<TerrainSlabEntity> slabs = new ArrayList<>();
    private int slabsSpawned = 0;

    public NullApertureStrikeEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public NullApertureStrikeEntity(ServerLevel level, Vec3 target, boolean terrainDamage, boolean knockback, boolean cinemaMode) {
        this(ModRegistries.NULL_APERTURE_STRIKE.get(), level);
        this.setPos(target.x, target.y, target.z);
        this.terrainDamage = terrainDamage;
        this.knockback = knockback;
        this.cinemaMode = cinemaMode;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_TICK, 0);
        builder.define(DATA_PYLON_Y0, 0.0f);
        builder.define(DATA_PYLON_Y1, 0.0f);
        builder.define(DATA_PYLON_Y2, 0.0f);
    }

    public int getStrikeTick() { return this.entityData.get(DATA_TICK); }

    public Vec3 getCorePos() {
        return new Vec3(getX(), getY() + CORE_HEIGHT, getZ());
    }

    public Vec3 getPylonCornerTip(int index) {
        double angle = index * (Math.PI * 2.0 / 3.0) + Math.PI / 6.0;
        double px = getX() + Math.cos(angle) * PYLON_RADIUS;
        double pz = getZ() + Math.sin(angle) * PYLON_RADIUS;
        float py = switch (index) {
            case 0 -> this.entityData.get(DATA_PYLON_Y0);
            case 1 -> this.entityData.get(DATA_PYLON_Y1);
            default -> this.entityData.get(DATA_PYLON_Y2);
        };
        if (py == 0.0f) py = (float) getY();
        return new Vec3(px, py + 13.8, pz);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        ServerLevel serverLevel = (ServerLevel) level();

        int t = getStrikeTick();
        if (t == 0) {
            ModNetwork.broadcastCue(serverLevel, ModNetwork.CUE_START, getId(), getX(), getY(), getZ());
        }

        // ACT 1: Staggered Floating-Segment Dark Obelisks (ticks 4, 14, 24) & Field Ignition (tick 46)
        if (t == 4) spawnPylon(serverLevel, 0);
        if (t == 14) spawnPylon(serverLevel, 1);
        if (t == 24) spawnPylon(serverLevel, 2);

        if (t == 46) {
            serverLevel.playSound(null, blockPosition(), ModRegistries.SOUND_FIELD_IGNITE.get(),
                    SoundSource.HOSTILE, 4.0f, 1.0f);
        }
        if (t >= 46 && t < VACUUM_START) {
            float chg = Math.min(1.0f, (t - 46) / 30.0f);
            for (NullPylonEntity p : pylons) {
                if (p.isAlive()) p.setBeamCharge(chg);
            }
        }

        // ACT 2: Massive Tectonic Shear & Inward Spiral (ticks 80..230)
        if (t == ACT2_START) {
            ModNetwork.broadcastCue(serverLevel, ModNetwork.CUE_DRONE, getId(), getX(), getY(), getZ());
        }
        if (t >= ACT2_START && t < VACUUM_START) {
            // Tear loose 11 MASSIVE Stink-O-scale hillside & tree islands cleanly spaced!
            if (slabsSpawned < 11 && (t - ACT2_START) % 11 == 0) {
                spawnNextTerrainSlab(serverLevel, slabsSpawned);
                slabsSpawned++;
            }
            if ((t - ACT2_START) % 34 == 0) {
                serverLevel.playSound(null, blockPosition(), ModRegistries.SOUND_ROCK_SHEAR.get(),
                        SoundSource.HOSTILE, 3.5f, 0.86f + random.nextFloat() * 0.22f);
            }
            spawnContainmentParticles(serverLevel, t);
            if (knockback) {
                applyInwardGravity(serverLevel, 0.036);
            }
        }

        // ACT 3: Vacuum Drain -> 1.6s of DEAD SILENCE (ticks 230..276)
        if (t == VACUUM_START) {
            ModNetwork.broadcastCue(serverLevel, ModNetwork.CUE_VACUUM_SILENCE, getId(), getX(), getY(), getZ());
            for (NullPylonEntity p : pylons) {
                if (p.isAlive()) p.setBeamCharge(0.0f);
            }
            for (TerrainSlabEntity s : slabs) {
                if (s.isAlive()) s.freezeForVacuum();
            }
        }
        if (t > VACUUM_START && t < DETONATION_TICK) {
            // Intense silent inward suction particles whipping toward the shrinking singularity
            Vec3 core = getCorePos();
            for (int i = 0; i < 12; i++) {
                double a = random.nextDouble() * Math.PI * 2.0;
                double r = 9.0 + random.nextDouble() * 20.0;
                double dy = (random.nextDouble() - 0.5) * 16.0;
                double sx = core.x + Math.cos(a) * r;
                double sy = core.y + dy;
                double sz = core.z + Math.sin(a) * r;
                serverLevel.sendParticles(ModRegistries.PARTICLE_VACUUM_SHIMMER.get(),
                        sx, sy, sz, 1,
                        (core.x - sx) * 0.12, (core.y - sy) * 0.12, (core.z - sz) * 0.12, 0.08);
                if (i % 3 == 0) {
                    serverLevel.sendParticles(ModRegistries.PARTICLE_VOID_SHEAR.get(),
                            sx, sy, sz, 1,
                            (core.x - sx) * 0.15, (core.y - sy) * 0.15, (core.z - sz) * 0.15, 0.10);
                }
            }
        }

        // ACT 4: PHASE COLLAPSE DETONATION (tick 276)
        if (t == DETONATION_TICK) {
            executePhaseCollapse(serverLevel);
        }

        // ACT 5: Rolling Volumetric Fallout Plumes (ticks 278..520)
        if (t == 315) {
            ModNetwork.broadcastCue(serverLevel, ModNetwork.CUE_FALLOUT, getId(), getX(), getY(), getZ());
        }
        if (t > DETONATION_TICK && t < 515) {
            spawnFalloutPlumes(serverLevel, t - DETONATION_TICK);
        }

        if (t >= TOTAL_TICKS) {
            ModNetwork.broadcastCue(serverLevel, ModNetwork.CUE_END, getId(), getX(), getY(), getZ());
            cleanupAndDiscard();
            return;
        }

        this.entityData.set(DATA_TICK, t + 1);
    }

    private void spawnPylon(ServerLevel level, int idx) {
        double angle = idx * (Math.PI * 2.0 / 3.0) + Math.PI / 6.0;
        double px = getX() + Math.cos(angle) * PYLON_RADIUS;
        double pz = getZ() + Math.sin(angle) * PYLON_RADIUS;
        int surfY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(px), (int) Math.floor(pz));
        if (surfY <= level.getMinBuildHeight()) surfY = (int) getY();

        switch (idx) {
            case 0 -> this.entityData.set(DATA_PYLON_Y0, (float) surfY);
            case 1 -> this.entityData.set(DATA_PYLON_Y1, (float) surfY);
            default -> this.entityData.set(DATA_PYLON_Y2, (float) surfY);
        }

        float facingYaw = (float) Math.toDegrees(Math.atan2(getZ() - pz, getX() - px)) - 90.0f;
        NullPylonEntity pylon = new NullPylonEntity(level, px, pz, surfY, facingYaw, terrainDamage);
        level.addFreshEntity(pylon);
        pylons.add(pylon);
    }

    private void spawnNextTerrainSlab(ServerLevel level, int index) {
        // 4 massive inner islands (radius 4) + 7 colossal outer hillside islands (radius 5)
        boolean outer = index >= 4;
        double ringR = outer
                ? (15.5 + ((index - 4) / 7.0) * 7.5)
                : (9.0 + (index / 4.0) * 4.5);
        double angle = index * 2.39996323;
        int bx = (int) Math.floor(getX() + Math.cos(angle) * ringR);
        int bz = (int) Math.floor(getZ() + Math.sin(angle) * ringR);
        int by = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz) - 1;
        if (by <= level.getMinBuildHeight() + 6) return;

        int islandRadius = outer ? 5 : 4;
        BlockPos capturePos = new BlockPos(bx, by, bz);
        TerrainSlabEntity slab = new TerrainSlabEntity(level, capturePos, position(), outer, terrainDamage, islandRadius);
        if (!slab.isEmpty()) {
            level.addFreshEntity(slab);
            slabs.add(slab);
            // Massive billowing dust + amber fracture eruption where the island rips out of the earth!
            level.sendParticles(ModRegistries.PARTICLE_VOXEL_ASH.get(), bx + 0.5, by + 1.0, bz + 0.5,
                    28, 4.2, 1.8, 4.2, 0.12);
            level.sendParticles(ModRegistries.PARTICLE_APERTURE_EMBER.get(), bx + 0.5, by + 0.5, bz + 0.5,
                    18, 3.8, 1.4, 3.8, 0.18);
        }
    }

    private void spawnContainmentParticles(ServerLevel level, int t) {
        Vec3 core = getCorePos();
        for (int i = 0; i < 10; i++) {
            double a = random.nextDouble() * Math.PI * 2.0;
            double r = 6.0 + random.nextDouble() * (PYLON_RADIUS - 2.0);
            double px = getX() + Math.cos(a) * r;
            double pz = getZ() + Math.sin(a) * r;
            double py = getY() + 1.0 + random.nextDouble() * 20.0;
            level.sendParticles(ModRegistries.PARTICLE_VOID_SHEAR.get(),
                    px, py, pz, 1,
                    (core.x - px) * 0.06, (core.y - py) * 0.06, (core.z - pz) * 0.06, 0.12);
        }
        for (int i = 0; i < 8; i++) {
            level.sendParticles(ModRegistries.PARTICLE_APERTURE_EMBER.get(),
                    core.x + (random.nextDouble() - 0.5) * 9.0,
                    core.y + (random.nextDouble() - 0.5) * 9.0,
                    core.z + (random.nextDouble() - 0.5) * 9.0,
                    1, 0, 0.08, 0, 0.10);
        }
        if (t % 2 == 0) {
            // Rising ground-tear billowing dust storm across the fracture zone
            for (int i = 0; i < 8; i++) {
                double a = random.nextDouble() * Math.PI * 2.0;
                double r = 4.0 + random.nextDouble() * 20.0;
                level.sendParticles(ModRegistries.PARTICLE_VOXEL_ASH.get(),
                        getX() + Math.cos(a) * r, getY() + 1.0, getZ() + Math.sin(a) * r,
                        1, 0, 0.18, 0, 0.05);
            }
        }
    }

    private void applyInwardGravity(ServerLevel level, double pullStrength) {
        Vec3 core = getCorePos();
        AABB box = new AABB(core.x - 42, core.y - 30, core.z - 42, core.x + 42, core.y + 30, core.z + 42);
        for (LivingEntity ent : level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (ent instanceof Player p && p.getAbilities().flying) continue;
            Vec3 toCore = core.subtract(ent.position());
            double d = toCore.length();
            if (d > 4.0 && d < 42.0) {
                Vec3 impulse = toCore.normalize().scale(pullStrength * (1.0 - d / 44.0));
                ent.push(impulse.x, Math.max(0.01, impulse.y * 0.6), impulse.z);
                ent.hurtMarked = true;
            }
        }
    }

    private void executePhaseCollapse(ServerLevel level) {
        Vec3 core = getCorePos();

        // Notify all clients: starts expanding stepped voxel shockwave ring + schedules distance-delayed boom/shake!
        ModNetwork.broadcastCue(level, ModNetwork.CUE_DETONATE, getId(), core.x, core.y, core.z);

        // Collapse all 3 drop-pylons
        for (NullPylonEntity p : pylons) {
            if (p.isAlive()) p.triggerCollapse();
        }

        // Detonate / fling all suspended terrain slabs
        for (TerrainSlabEntity s : slabs) {
            if (s.isAlive()) s.detonateFrom(core);
        }

        // Physical outward shockwave & damage to entities inside blast zone
        if (knockback) {
            AABB blastBox = new AABB(core.x - 60, core.y - 40, core.z - 60, core.x + 60, core.y + 40, core.z + 60);
            for (LivingEntity ent : level.getEntitiesOfClass(LivingEntity.class, blastBox)) {
                if (ent instanceof Player p && p.isCreative()) continue;
                Vec3 away = ent.position().subtract(core);
                double d = Math.max(2.0, away.length());
                if (d < 56.0) {
                    double factor = Math.pow(1.0 - d / 56.0, 1.3);
                    Vec3 dir = away.normalize();
                    ent.push(dir.x * 2.8 * factor, (0.65 + 0.9 * factor), dir.z * 2.8 * factor);
                    ent.hurtMarked = true;
                    if (d < 26.0) {
                        ent.hurt(level.damageSources().explosion(null, null), (float) (32.0 * factor));
                    }
                }
            }
        }

        // Massive glowing shard + ember + billowing ash burst at core
        level.sendParticles(ModRegistries.PARTICLE_APERTURE_EMBER.get(), core.x, core.y, core.z, 180, 7.5, 6.5, 7.5, 0.85);
        level.sendParticles(ModRegistries.PARTICLE_VOID_SHEAR.get(), core.x, core.y, core.z, 140, 9.0, 4.5, 9.0, 0.95);
        level.sendParticles(ModRegistries.PARTICLE_VOXEL_ASH.get(), getX(), getY() + 3.0, getZ(), 120, 12.0, 4.5, 12.0, 0.35);

        if (terrainDamage) {
            carveFracturedCrater(level);
            buildDeadNullMonolith(level);
        }
    }

    /**
     * Carves a brutal, non-spherical terraced geological scar:
     * jagged radial fault fissures, stepped basalt/deepslate ledges, and obsidian fracture veins.
     */
    private void carveFracturedCrater(ServerLevel level) {
        int cx = (int) Math.floor(getX());
        int cy = (int) Math.floor(getY());
        int cz = (int) Math.floor(getZ());
        int maxR = 27;

        for (int dx = -maxR; dx <= maxR; dx++) {
            for (int dz = -maxR; dz <= maxR; dz++) {
                double dist = Math.hypot(dx, dz);
                double angle = Math.atan2(dz, dx);
                // 3-fold symmetry aligned to the 3 drop-pylons + jagged fault modulation (never a smooth circle!)
                double lobe = 1.0 + 0.22 * Math.cos(3.0 * (angle - Math.PI / 6.0))
                        + 0.12 * Math.sin(7.0 * angle + 1.1)
                        + 0.07 * Math.cos(13.0 * angle);
                double effR = maxR * lobe;
                if (dist > effR) continue;

                double norm = dist / effR;
                // Terraced stepped depth profile (brutal fractured steps, not a smooth hemisphere)
                double rawDepth = Math.pow(1.0 - norm, 1.35) * 16.0;
                int steppedDepth = ((int) Math.round(rawDepth / 2.0)) * 2;
                if (steppedDepth <= 0) continue;

                // Radial fault fissure trenches along the 3 pylon axes
                boolean onFault = Math.abs(Math.sin(1.5 * (angle - Math.PI / 6.0))) < 0.14 && dist > 5.0;
                if (onFault) steppedDepth += 3;

                int topY = Math.min(cy + 14, level.getHeight(Heightmap.Types.WORLD_SURFACE, cx + dx, cz + dz));
                int floorY = Math.max(level.getMinBuildHeight() + 5, cy - steppedDepth);

                for (int y = floorY; y <= topY; y++) {
                    BlockPos p = new BlockPos(cx + dx, y, cz + dz);
                    BlockState st = level.getBlockState(p);
                    if (st.isAir() || st.getDestroySpeed(level, p) < 0) continue;
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                }

                // Scorch and vitrify the fractured floor strata
                BlockPos floorPos = new BlockPos(cx + dx, floorY - 1, cz + dz);
                if (level.isInWorldBounds(floorPos) && level.getBlockState(floorPos).getDestroySpeed(level, floorPos) >= 0) {
                    BlockState scorch;
                    if (dist < 4.5 || onFault) {
                        scorch = ((dx + dz) & 1) == 0 ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.CRYING_OBSIDIAN.defaultBlockState();
                    } else if (norm < 0.55) {
                        scorch = Blocks.BASALT.defaultBlockState();
                    } else {
                        scorch = Blocks.DEEPSLATE.defaultBlockState();
                    }
                    level.setBlock(floorPos, scorch, 2);
                }
            }
        }
    }

    /**
     * Rare eerie weapon-specific remnant: a compact stepped dark-glass & obsidian Dead Null Monolith
     * hovering silently above the fractured pit.
     */
    private void buildDeadNullMonolith(ServerLevel level) {
        BlockPos center = BlockPos.containing(getX(), getY() + 5.0, getZ());
        for (int dy = -4; dy <= 4; dy++) {
            int rad = Math.max(0, 2 - Math.abs(dy) / 2);
            for (int dx = -rad; dx <= rad; dx++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) > (Math.abs(dy) <= 1 ? 3 : rad)) continue;
                    BlockPos p = center.offset(dx, dy, dz);
                    BlockState st;
                    if (dx == 0 && dz == 0 && Math.abs(dy) <= 2) {
                        st = ModRegistries.NULL_MONOLITH_BLOCK.get().defaultBlockState();
                    } else if (dy == 0 && (Math.abs(dx) == 2 || Math.abs(dz) == 2)) {
                        st = Blocks.CRYING_OBSIDIAN.defaultBlockState();
                    } else if (Math.abs(dy) <= 1) {
                        st = Blocks.OBSIDIAN.defaultBlockState();
                    } else {
                        st = Blocks.TINTED_GLASS.defaultBlockState();
                    }
                    level.setBlock(p, st, 3);
                }
            }
        }
    }

    private void spawnFalloutPlumes(ServerLevel level, int elapsed) {
        if (elapsed % 2 != 0) return;
        double fade = Math.max(0.0, 1.0 - elapsed / 235.0);
        int count = (int) Math.ceil(34 * fade);
        double spread = 8.0 + Math.min(28.0, elapsed * 0.22);
        for (int i = 0; i < count; i++) {
            double a = random.nextDouble() * Math.PI * 2.0;
            double r = random.nextDouble() * spread;
            double px = getX() + Math.cos(a) * r;
            double pz = getZ() + Math.sin(a) * r;
            double py = getY() - 2.0 + random.nextDouble() * (8.0 + elapsed * 0.08);
            level.sendParticles(ModRegistries.PARTICLE_VOXEL_ASH.get(),
                    px, py, pz, 1,
                    Math.cos(a) * 0.09, 0.11 + random.nextDouble() * 0.10, Math.sin(a) * 0.09, 0.06);
        }
        if (elapsed < 120) {
            for (int i = 0; i < 8; i++) {
                double a = random.nextDouble() * Math.PI * 2.0;
                double r = random.nextDouble() * 20.0;
                level.sendParticles(ModRegistries.PARTICLE_APERTURE_EMBER.get(),
                        getX() + Math.cos(a) * r, getY() + 1.0 + random.nextDouble() * 14.0, getZ() + Math.sin(a) * r,
                        1, 0, 0.08, 0, 0.12);
            }
        }
    }

    public void forceStop(ServerLevel level) {
        ModNetwork.broadcastCue(level, ModNetwork.CUE_STOP_ALL, getId(), getX(), getY(), getZ());
        cleanupAndDiscard();
    }

    private void cleanupAndDiscard() {
        for (NullPylonEntity p : pylons) {
            if (p.isAlive()) p.discard();
        }
        for (TerrainSlabEntity s : slabs) {
            if (s.isAlive()) s.discard();
        }
        discard();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_TICK, tag.getInt("StrikeTick"));
        terrainDamage = tag.getBoolean("TerrainDamage");
        knockback = tag.getBoolean("Knockback");
        cinemaMode = tag.getBoolean("CinemaMode");
        slabsSpawned = tag.getInt("SlabsSpawned");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("StrikeTick", getStrikeTick());
        tag.putBoolean("TerrainDamage", terrainDamage);
        tag.putBoolean("Knockback", knockback);
        tag.putBoolean("CinemaMode", cinemaMode);
        tag.putInt("SlabsSpawned", slabsSpawned);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 512.0 * 512.0;
    }
}
