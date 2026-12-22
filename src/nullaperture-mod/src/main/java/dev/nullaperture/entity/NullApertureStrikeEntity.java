package dev.nullaperture.entity;

import dev.nullaperture.ModRegistries;
import dev.nullaperture.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.entity.item.FallingBlockEntity;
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
 * Master 36-second (720-tick) choreographer for P-07 "NULL APERTURE" v3.0 (Valley-Wiping Cataclysm).
 *
 * Timeline:
 *  Stage 1 (0-80):    3 tall Floating-Segment Dark Obelisks slam down (R=31) & detach upper rings.
 *  Stage 2 (80-190):  SEISMIC GROUND-CRACKING PRELUDE — glowing magma/obsidian/fire fault fissures
 *                     spider-web outward across the real terrain & boil up dust BEFORE any islands lift.
 *  Stage 3 (190-360): RELENTLESS ESCALATION — blazing beams lock, 14 massive Stink-O-scale islands tear
 *                     loose, tilt off-grid & spiral inward gripped by glowing tractor tethers.
 *  Stage 4 (360-408): VACUUM LOCK & 1.8s DEAD SILENCE — sky cools/dims, beams snap off, islands freeze,
 *                     inward suction filaments whip into the compressing pinpoint singularity.
 *  Stage 5 (408-520): VALLEY-WIPING CATACLYSM — Stratospheric Collapse Pillar punches 180+ blocks high,
 *                     3 razor-thin Mach shock rings race out at 68b/s, 52-block terraced lava-fissured chasm
 *                     + 92-block tree-stripping scorched blast wave + 32 raining burning debris blocks!
 *  Stage 6 (520-720): Dense 256px churning pyroclastic smoke wall settles over the scar & Dead Null Monolith.
 */
public class NullApertureStrikeEntity extends Entity {
    public static final int TOTAL_TICKS = 720;
    public static final int SEISMIC_START = 80;
    public static final int ACT2_START = 190;
    public static final int VACUUM_START = 360;
    public static final int DETONATION_TICK = 408;
    public static final int FALLOUT_START = 460;
    public static final double PYLON_RADIUS = 31.0;
    public static final double CORE_HEIGHT = 24.0;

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

        // STAGE 1: Staggered Floating-Segment Dark Obelisks (ticks 6, 20, 34)
        if (t == 6) spawnPylon(serverLevel, 0);
        if (t == 20) spawnPylon(serverLevel, 1);
        if (t == 34) spawnPylon(serverLevel, 2);

        // STAGE 2: SEISMIC GROUND-CRACKING PRELUDE (ticks 80..190) — BEFORE any islands lift!
        if (t == SEISMIC_START) {
            ModNetwork.broadcastCue(serverLevel, ModNetwork.CUE_SEISMIC, getId(), getX(), getY(), getZ());
            serverLevel.playSound(null, blockPosition(), ModRegistries.SOUND_FIELD_IGNITE.get(),
                    SoundSource.HOSTILE, 4.2f, 0.85f);
        }
        if (t >= SEISMIC_START && t < ACT2_START) {
            float preludeFrac = (t - SEISMIC_START) / (float) (ACT2_START - SEISMIC_START);
            for (NullPylonEntity p : pylons) {
                if (p.isAlive()) p.setBeamCharge(0.15f + preludeFrac * 0.45f);
            }
            // Progressively crack real glowing magma/obsidian/fire fault lines outward across the valley!
            if ((t - SEISMIC_START) % 4 == 0) {
                advanceSeismicGroundCracks(serverLevel, preludeFrac);
            }
            if ((t - SEISMIC_START) % 30 == 0) {
                serverLevel.playSound(null, blockPosition(), ModRegistries.SOUND_ROCK_SHEAR.get(),
                        SoundSource.HOSTILE, 3.8f, 0.78f + preludeFrac * 0.22f);
            }
        }

        // STAGE 3: RELENTLESS ESCALATION & MASSIVE ISLAND SHEAR (ticks 190..360)
        if (t == ACT2_START) {
            ModNetwork.broadcastCue(serverLevel, ModNetwork.CUE_DRONE, getId(), getX(), getY(), getZ());
        }
        if (t >= ACT2_START && t < VACUUM_START) {
            float esc = (t - ACT2_START) / (float) (VACUUM_START - ACT2_START);
            for (NullPylonEntity p : pylons) {
                if (p.isAlive()) p.setBeamCharge(Math.min(1.0f, 0.6f + esc * 0.4f));
            }
            // Tear loose 14 MASSIVE Stink-O-scale hillside & tree islands across the wide valley!
            if (slabsSpawned < 14 && (t - ACT2_START) % 10 == 0) {
                spawnNextTerrainSlab(serverLevel, slabsSpawned);
                slabsSpawned++;
            }
            if ((t - ACT2_START) % 34 == 0) {
                serverLevel.playSound(null, blockPosition(), ModRegistries.SOUND_ROCK_SHEAR.get(),
                        SoundSource.HOSTILE, 3.8f, 0.90f + random.nextFloat() * 0.22f);
            }
            spawnContainmentParticles(serverLevel, t);
            if (knockback) {
                applyInwardGravity(serverLevel, 0.040);
            }
        }

        // STAGE 4: VACUUM LOCK & 1.8s DEAD SILENCE (ticks 360..408)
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
            Vec3 core = getCorePos();
            for (int i = 0; i < 14; i++) {
                double a = random.nextDouble() * Math.PI * 2.0;
                double r = 10.0 + random.nextDouble() * 26.0;
                double dy = (random.nextDouble() - 0.5) * 18.0;
                double sx = core.x + Math.cos(a) * r;
                double sy = core.y + dy;
                double sz = core.z + Math.sin(a) * r;
                serverLevel.sendParticles(ModRegistries.PARTICLE_VOID_SHEAR.get(),
                        sx, sy, sz, 1,
                        (core.x - sx) * 0.14, (core.y - sy) * 0.14, (core.z - sz) * 0.14, 0.10);
            }
        }

        // STAGE 5: VALLEY-WIPING CATACLYSM DETONATION (ticks 408..413 staggered concentric wave!)
        if (t == DETONATION_TICK) {
            executePhaseCollapse(serverLevel);
        }
        if (terrainDamage && t >= DETONATION_TICK && t < DETONATION_TICK + 6) {
            carveValleyCataclysmSlice(serverLevel, t - DETONATION_TICK);
            if (t == DETONATION_TICK + 1) {
                buildDeadNullMonolith(serverLevel);
            }
        }

        // STAGE 6: PYROCLASTIC FALLOUT & RAINING EMBERS (ticks 410..700)
        if (t == FALLOUT_START) {
            ModNetwork.broadcastCue(serverLevel, ModNetwork.CUE_FALLOUT, getId(), getX(), getY(), getZ());
        }
        if (t > DETONATION_TICK && t < 680) {
            spawnFalloutCinders(serverLevel, t - DETONATION_TICK);
        }

        if (t >= TOTAL_TICKS) {
            ModNetwork.broadcastCue(serverLevel, ModNetwork.CUE_END, getId(), getX(), getY(), getZ());
            cleanupAndDiscard();
            return;
        }

        this.entityData.set(DATA_TICK, t + 1);
    }

    /**
     * Stage 2 Seismic Ground-Cracking Prelude:
     * Spider-webs 9 real jagged molten magma/obsidian/lava/fire fault cracks outward across solid terrain
     * and boils up sparks & rubble BEFORE any islands begin lifting!
     */
    private void advanceSeismicGroundCracks(ServerLevel level, float frac) {
        double maxR = 4.0 + frac * 35.0;
        double prevR = Math.max(2.0, maxR - 3.2);
        int arms = 9;
        for (int i = 0; i < arms; i++) {
            double baseAng = (i / (double) arms) * Math.PI * 2.0 + Math.PI / 6.0;
            for (double r = prevR; r <= maxR; r += 1.0) {
                double jag = Math.sin(r * 0.35 + i * 2.1) * 0.14;
                int bx = (int) Math.floor(getX() + Math.cos(baseAng + jag) * r);
                int bz = (int) Math.floor(getZ() + Math.sin(baseAng + jag) * r);
                int surfY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz) - 1;
                if (surfY <= level.getMinBuildHeight() + 4) continue;

                BlockPos crackPos = new BlockPos(bx, surfY, bz);
                BlockState existing = level.getBlockState(crackPos);
                if (!existing.getFluidState().isEmpty()) continue;

                if (terrainDamage && existing.getDestroySpeed(level, crackPos) >= 0) {
                    int h = Math.abs(i * 19 + (int) r * 7);
                    BlockState crackBlock = (r < 16.0 && h % 4 == 0)
                            ? Blocks.LAVA.defaultBlockState()
                            : ((h % 3 == 0) ? Blocks.MAGMA_BLOCK.defaultBlockState()
                            : ((h % 3 == 1) ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.BASALT.defaultBlockState()));
                    level.setBlock(crackPos, crackBlock, 2);
                    // Widen fissure near core for dramatic visual scar
                    if (r < 20.0) {
                        BlockPos side = crackPos.east();
                        if (level.getBlockState(side).getFluidState().isEmpty() && level.getBlockState(side).getDestroySpeed(level, side) >= 0) {
                            level.setBlock(side, Blocks.MAGMA_BLOCK.defaultBlockState(), 2);
                        }
                    }
                    if (!crackBlock.is(Blocks.LAVA) && ((int) r % 2 == 0) && level.getBlockState(crackPos.above()).isAir()) {
                        level.setBlock(crackPos.above(), Blocks.FIRE.defaultBlockState(), 2);
                    }
                }
                level.sendParticles(ModRegistries.PARTICLE_APERTURE_EMBER.get(),
                        bx + 0.5, surfY + 1.4, bz + 0.5, 3, 0.7, 0.5, 0.7, 0.14);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()),
                        bx + 0.5, surfY + 1.2, bz + 0.5, 4, 0.8, 0.4, 0.8, 0.12);
            }
        }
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
        boolean outer = index >= 4;
        double ringR = outer
                ? (16.5 + ((index - 4) / 10.0) * 12.5)
                : (9.0 + (index / 4.0) * 6.0);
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
            level.sendParticles(ModRegistries.PARTICLE_APERTURE_EMBER.get(), bx + 0.5, by + 0.8, bz + 0.5,
                    26, 4.2, 1.8, 4.2, 0.22);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()),
                    bx + 0.5, by + 1.0, bz + 0.5, 32, 4.0, 2.0, 4.0, 0.28);
        }
    }

    private void spawnContainmentParticles(ServerLevel level, int t) {
        Vec3 core = getCorePos();
        for (int i = 0; i < 12; i++) {
            double a = random.nextDouble() * Math.PI * 2.0;
            double r = 6.0 + random.nextDouble() * (PYLON_RADIUS - 2.0);
            double px = getX() + Math.cos(a) * r;
            double pz = getZ() + Math.sin(a) * r;
            double py = getY() + 1.0 + random.nextDouble() * 24.0;
            level.sendParticles(ModRegistries.PARTICLE_VOID_SHEAR.get(),
                    px, py, pz, 1,
                    (core.x - px) * 0.06, (core.y - py) * 0.06, (core.z - pz) * 0.06, 0.14);
        }
        for (int i = 0; i < 10; i++) {
            level.sendParticles(ModRegistries.PARTICLE_APERTURE_EMBER.get(),
                    core.x + (random.nextDouble() - 0.5) * 11.0,
                    core.y + (random.nextDouble() - 0.5) * 11.0,
                    core.z + (random.nextDouble() - 0.5) * 11.0,
                    1, 0, 0.10, 0, 0.12);
        }
    }

    private void applyInwardGravity(ServerLevel level, double pullStrength) {
        Vec3 core = getCorePos();
        AABB box = new AABB(core.x - 56, core.y - 36, core.z - 56, core.x + 56, core.y + 36, core.z + 56);
        for (LivingEntity ent : level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (ent instanceof Player p && p.getAbilities().flying) continue;
            Vec3 toCore = core.subtract(ent.position());
            double d = toCore.length();
            if (d > 4.0 && d < 56.0) {
                Vec3 impulse = toCore.normalize().scale(pullStrength * (1.0 - d / 58.0));
                ent.push(impulse.x, Math.max(0.01, impulse.y * 0.6), impulse.z);
                ent.hurtMarked = true;
            }
        }
    }

    private void executePhaseCollapse(ServerLevel level) {
        Vec3 core = getCorePos();

        // Broadcast detonation: triggers Stratospheric Collapse Pillar, 3 crisp Mach shock rings & distance-delayed boom!
        ModNetwork.broadcastCue(level, ModNetwork.CUE_DETONATE, getId(), core.x, core.y, core.z);

        for (NullPylonEntity p : pylons) {
            if (p.isAlive()) p.triggerCollapse();
        }
        for (TerrainSlabEntity s : slabs) {
            if (s.isAlive()) s.detonateFrom(core);
        }

        // Launch 32 real raining burning debris blocks (magma, basalt, obsidian) arcing across the 90-block valley!
        if (terrainDamage) {
            BlockState[] debrisTypes = {
                    Blocks.MAGMA_BLOCK.defaultBlockState(),
                    Blocks.BASALT.defaultBlockState(),
                    Blocks.BLACKSTONE.defaultBlockState(),
                    Blocks.OBSIDIAN.defaultBlockState()
            };
            for (int i = 0; i < 32; i++) {
                double a = (i / 32.0) * Math.PI * 2.0 + random.nextDouble() * 0.15;
                double spd = 0.75 + random.nextDouble() * 1.35;
                BlockPos spawnPos = BlockPos.containing(getX() + Math.cos(a) * 5.0, getY() + 10.0, getZ() + Math.sin(a) * 5.0);
                FallingBlockEntity fb = FallingBlockEntity.fall(level, spawnPos, debrisTypes[i % debrisTypes.length]);
                fb.setDeltaMovement(Math.cos(a) * spd, 0.95 + random.nextDouble() * 0.85, Math.sin(a) * spd);
                fb.dropItem = false;
            }
        }

        if (knockback) {
            AABB blastBox = new AABB(core.x - 85, core.y - 50, core.z - 85, core.x + 85, core.y + 50, core.z + 85);
            for (LivingEntity ent : level.getEntitiesOfClass(LivingEntity.class, blastBox)) {
                if (ent instanceof Player p && p.isCreative()) continue;
                Vec3 away = ent.position().subtract(core);
                double d = Math.max(2.0, away.length());
                if (d < 80.0) {
                    double factor = Math.pow(1.0 - d / 80.0, 1.2);
                    Vec3 dir = away.normalize();
                    ent.push(dir.x * 3.8 * factor, 0.85 + 1.2 * factor, dir.z * 3.8 * factor);
                    ent.hurtMarked = true;
                    if (d < 42.0) {
                        ent.hurt(level.damageSources().explosion(null, null), (float) (48.0 * factor));
                    }
                }
            }
        }

        // Dense ember & glowing cinder explosion wave
        level.sendParticles(ModRegistries.PARTICLE_APERTURE_EMBER.get(), core.x, core.y, core.z, 220, 10.0, 10.0, 10.0, 1.15);
        level.sendParticles(ModRegistries.PARTICLE_VOID_SHEAR.get(), core.x, core.y, core.z, 160, 12.0, 6.0, 12.0, 1.25);
        level.sendParticles(ModRegistries.PARTICLE_VOXEL_ASH.get(), getX(), getY() + 4.0, getZ(), 180, 16.0, 6.0, 16.0, 0.65);
    }

    /**
     * STAGGERED VALLEY-WIPING CATACLYSM (~108 blocks wide across 6 concentric tick slices!):
     * Staggering prevents single-tick chunk mesh stalls so the entire scar renders solid & clean!
     * - Inner Chasm (R = 30 -> 60 blocks across, up to 28 blocks deep): brutal terraced deepslate/basalt/obsidian chasm
     *   cut with glowing molten LAVA & MAGMA fault trenches radiating across the chasm floor!
     * - Outer Blast Wave (R = 30..54 -> 108 blocks across): strips ALL trees, logs, leaves, tall grass & flowers
     *   up to cy+46, scorches hills into charred basalt, blackstone, coarse dirt, magma pockets & scattered live fire!
     */
    private void carveValleyCataclysmSlice(ServerLevel level, int sliceIdx) {
        int cx = (int) Math.floor(getX());
        int cy = (int) Math.floor(getY());
        int cz = (int) Math.floor(getZ());
        int innerMaxR = 30;
        int outerBlastR = 54;

        double rMin = switch (sliceIdx) {
            case 0 -> 0.0;
            case 1 -> 15.0;
            case 2 -> 25.0;
            case 3 -> 35.0;
            case 4 -> 44.0;
            default -> 49.0;
        };
        double rMax = switch (sliceIdx) {
            case 0 -> 15.0;
            case 1 -> 25.0;
            case 2 -> 35.0;
            case 3 -> 44.0;
            case 4 -> 49.0;
            default -> outerBlastR + 2.0;
        };
        int bound = (int) Math.ceil(rMax);

        for (int dx = -bound; dx <= bound; dx++) {
            for (int dz = -bound; dz <= bound; dz++) {
                double dist = Math.hypot(dx, dz);
                if (dist < rMin || dist >= rMax) continue;

                double angle = Math.atan2(dz, dx);
                double lobe = 1.0 + 0.16 * Math.cos(3.0 * (angle - Math.PI / 6.0))
                        + 0.10 * Math.sin(7.0 * angle + 1.1)
                        + 0.05 * Math.cos(13.0 * angle);
                double effInner = innerMaxR * lobe;
                double effOuter = outerBlastR * (0.93 + 0.10 * Math.sin(5.0 * angle));
                if (dist > effOuter + 4.0) continue;

                int topY = Math.min(cy + 46, level.getHeight(Heightmap.Types.WORLD_SURFACE, cx + dx, cz + dz) + 2);
                boolean onFault = Math.abs(Math.sin(3.0 * (angle - Math.PI / 6.0))) < 0.14 && dist > 3.5;

                // Clean up stray overhanging canopy leaves just outside the scorched rim
                if (dist > effOuter) {
                    int groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + dx, cz + dz) - 1;
                    for (int y = Math.max(level.getMinBuildHeight() + 5, groundY); y <= topY; y++) {
                        BlockPos p = new BlockPos(cx + dx, y, cz + dz);
                        if (level.getBlockState(p).is(BlockTags.LEAVES)) {
                            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                    continue;
                }

                // Smooth organic volcanic noise (zero checkerboard patterns!)
                double n1 = Math.sin(dx * 0.28 + Math.cos(dz * 0.23) * 1.8) * Math.cos(dz * 0.26 - Math.sin(dx * 0.19) * 1.6);
                double n2 = Math.sin((dx + dz) * 0.45) * Math.cos((dx - dz) * 0.41);
                double noise = n1 * 0.65 + n2 * 0.35;

                if (dist <= effInner) {
                    double norm = dist / effInner;
                    double rawDepth = Math.pow(1.0 - norm, 1.18) * 26.0;
                    int steppedDepth = ((int) Math.round(rawDepth / 2.0)) * 2;
                    if (onFault) steppedDepth += 4;
                    if (steppedDepth <= 0) steppedDepth = 2;

                    int floorY = Math.max(level.getMinBuildHeight() + 6, cy - steppedDepth);
                    for (int y = floorY; y <= topY; y++) {
                        BlockPos p = new BlockPos(cx + dx, y, cz + dz);
                        BlockState st = level.getBlockState(p);
                        if (st.isAir() || st.getDestroySpeed(level, p) < 0) continue;
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                    }

                    BlockPos floorPos = new BlockPos(cx + dx, floorY - 1, cz + dz);
                    if (level.isInWorldBounds(floorPos) && level.getBlockState(floorPos).getDestroySpeed(level, floorPos) >= 0) {
                        BlockState scorch;
                        if (onFault && dist < effInner * 0.78) {
                            scorch = (noise > -0.15) ? Blocks.LAVA.defaultBlockState() : Blocks.MAGMA_BLOCK.defaultBlockState();
                        } else if (dist < 8.5) {
                            scorch = (noise > 0.05) ? Blocks.LAVA.defaultBlockState()
                                    : (noise > -0.35 ? Blocks.MAGMA_BLOCK.defaultBlockState() : Blocks.OBSIDIAN.defaultBlockState());
                        } else if (norm < 0.60) {
                            scorch = (noise > 0.48) ? Blocks.MAGMA_BLOCK.defaultBlockState()
                                    : (noise > 0.05 ? Blocks.BLACKSTONE.defaultBlockState()
                                    : (noise > -0.45 ? Blocks.BASALT.defaultBlockState() : Blocks.OBSIDIAN.defaultBlockState()));
                        } else {
                            scorch = (noise > 0.15) ? Blocks.BASALT.defaultBlockState() : Blocks.DEEPSLATE.defaultBlockState();
                        }
                        level.setBlock(floorPos, scorch, 2);
                        int fireHash = Math.abs((dx * 73856093) ^ (dz * 19349663));
                        if (!scorch.is(Blocks.LAVA) && (fireHash % 19 == 0) && level.getBlockState(floorPos.above()).isAir()) {
                            level.setBlock(floorPos.above(), Blocks.FIRE.defaultBlockState(), 2);
                        }
                    }
                } else {
                    double blastFrac = 1.0 - (dist - effInner) / Math.max(1.0, effOuter - effInner);
                    int groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + dx, cz + dz) - 1;

                    // Strip ALL trees, leaves, logs, vines, flowers & tall grass across the 108-block blast zone!
                    for (int y = Math.max(level.getMinBuildHeight() + 5, groundY - 2); y <= topY; y++) {
                        BlockPos p = new BlockPos(cx + dx, y, cz + dz);
                        BlockState st = level.getBlockState(p);
                        if (st.isAir()) continue;
                        if (st.is(BlockTags.LEAVES) || st.is(BlockTags.LOGS) || st.is(BlockTags.FLOWERS)
                                || st.is(BlockTags.REPLACEABLE_BY_TREES) || st.is(Blocks.VINE) || st.is(Blocks.SUGAR_CANE)) {
                            if (st.is(BlockTags.LOGS) && blastFrac < 0.30 && y <= groundY + 2) {
                                level.setBlock(p, Blocks.BASALT.defaultBlockState(), 2);
                            } else {
                                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                            }
                        }
                    }

                    BlockPos surfPos = new BlockPos(cx + dx, groundY, cz + dz);
                    if (level.isInWorldBounds(surfPos)) {
                        BlockState surf = level.getBlockState(surfPos);
                        int hash = Math.abs((dx * 73856093) ^ (dz * 19349663));
                        if (surf.getDestroySpeed(level, surfPos) >= 0 && surf.getFluidState().isEmpty() && !surf.isAir()) {
                            if (onFault && blastFrac > 0.25) {
                                scorchFaultSurface(level, surfPos, noise);
                            } else if (blastFrac > 0.38 || (hash % 100) < (int) (blastFrac * 100)) {
                                BlockState charred = (noise > 0.32) ? Blocks.BASALT.defaultBlockState()
                                        : (noise > -0.05 ? Blocks.BLACKSTONE.defaultBlockState()
                                        : (noise > -0.40 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRAVEL.defaultBlockState()));
                                level.setBlock(surfPos, charred, 2);
                            }
                            if (blastFrac > 0.18 && (hash % 23 == 0) && level.getBlockState(surfPos.above()).isAir()) {
                                level.setBlock(surfPos.above(), Blocks.FIRE.defaultBlockState(), 2);
                            }
                        }
                    }
                }
            }
        }
    }

    private static void scorchFaultSurface(ServerLevel level, BlockPos pos, double noise) {
        BlockState st = (noise > 0.1) ? Blocks.MAGMA_BLOCK.defaultBlockState() : Blocks.OBSIDIAN.defaultBlockState();
        level.setBlock(pos, st, 2);
    }

    private void buildDeadNullMonolith(ServerLevel level) {
        BlockPos center = BlockPos.containing(getX(), getY() + 6.0, getZ());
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

    private void spawnFalloutCinders(ServerLevel level, int elapsed) {
        if (elapsed % 2 != 0) return;
        double fade = Math.max(0.0, 1.0 - elapsed / 260.0);
        int count = (int) Math.ceil(36 * fade);
        double spread = 12.0 + Math.min(34.0, elapsed * 0.22);
        for (int i = 0; i < count; i++) {
            double a = random.nextDouble() * Math.PI * 2.0;
            double r = random.nextDouble() * spread;
            double px = getX() + Math.cos(a) * r;
            double pz = getZ() + Math.sin(a) * r;
            double py = getY() - 3.0 + random.nextDouble() * (14.0 + elapsed * 0.08);
            level.sendParticles((i % 2 == 0) ? ModRegistries.PARTICLE_APERTURE_EMBER.get() : ModRegistries.PARTICLE_VOXEL_ASH.get(),
                    px, py, pz, 1,
                    Math.cos(a) * 0.08, 0.06 + random.nextDouble() * 0.08, Math.sin(a) * 0.08, 0.06);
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
