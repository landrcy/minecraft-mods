package com.airsteppers.entity;

import com.airsteppers.logic.AirPlayerData;
import com.airsteppers.network.ModNetworking;
import com.airsteppers.registry.ModAttachments;
import com.airsteppers.registry.ModEntities;
import com.airsteppers.registry.ModParticles;
import com.airsteppers.registry.ModSounds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.UUID;

/**
 * Pure ghostly luminous white Soul orb ripped from a choked mob's throat.
 * Uses custom ghost_mist particles & custom soul_rip sound!
 */
public class ExtractedSoulEntity extends Entity {
    private static final EntityDataAccessor<Optional<UUID>> OWNER_UUID =
            SynchedEntityData.defineId(ExtractedSoulEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    private int ageTicks = 0;

    public ExtractedSoulEntity(EntityType<? extends ExtractedSoulEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public ExtractedSoulEntity(Level level, Player owner, Vec3 startPos) {
        this(ModEntities.EXTRACTED_SOUL.get(), level);
        this.entityData.set(OWNER_UUID, Optional.of(owner.getUUID()));
        this.setPos(startPos);
        this.setDeltaMovement(0.0, 0.25, 0.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(OWNER_UUID, Optional.empty());
    }

    @Override
    public void tick() {
        super.tick();
        ageTicks++;
        if (ageTicks > 100) {
            this.discard();
            return;
        }

        Optional<UUID> ownerId = this.entityData.get(OWNER_UUID);
        Player target = ownerId.map(uuid -> this.level().getPlayerByUUID(uuid)).orElse(null);

        if (this.level().isClientSide) {
            this.level().addParticle(ModParticles.GHOST_MIST.get(), getX(), getY() + 0.15, getZ(), 0, 0.02, 0);
            if (ageTicks % 2 == 0) {
                this.level().addParticle(ModParticles.WIND_WISP.get(), getX(), getY() + 0.15, getZ(),
                        (random.nextDouble() - 0.5) * 0.05, 0.03, (random.nextDouble() - 0.5) * 0.05);
            }
        }

        if (target == null || !target.isAlive()) {
            this.setPos(this.position().add(this.getDeltaMovement()));
            return;
        }

        Vec3 goal = target.position().add(0.0, target.getBbHeight() * 0.6, 0.0);
        Vec3 diff = goal.subtract(this.position());
        double dist = diff.length();

        if (!this.level().isClientSide && dist < 1.2 && ageTicks >= 6) {
            target.heal(5.0F);
            AirPlayerData data = target.getData(ModAttachments.AIR_DATA);
            data.monsterEnergy = Math.min(100.0F, data.monsterEnergy + 40.0F);
            if (target instanceof ServerPlayer sp) {
                ModNetworking.syncToTrackingAndSelf(sp);
            }
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ModParticles.GHOST_MIST.get(), target.getX(), target.getY() + 1.0, target.getZ(),
                        16, 0.45, 0.55, 0.45, 0.06);
                sl.playSound(null, target.blockPosition(), ModSounds.SOUL_RIP.get(),
                        SoundSource.PLAYERS, 0.9F, 1.35F);
            }
            this.discard();
            return;
        }

        double steer = ageTicks < 8 ? 0.08 : Math.min(0.45, 0.16 + ageTicks * 0.015);
        Vec3 desired = diff.normalize().scale(Math.min(1.65, 0.60 + ageTicks * 0.04));
        Vec3 vel = this.getDeltaMovement().lerp(desired, steer);
        this.setDeltaMovement(vel);
        this.setPos(this.position().add(vel));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) {
            this.entityData.set(OWNER_UUID, Optional.of(tag.getUUID("Owner")));
        }
        this.ageTicks = tag.getInt("Age");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        this.entityData.get(OWNER_UUID).ifPresent(uuid -> tag.putUUID("Owner", uuid));
        tag.putInt("Age", this.ageTicks);
    }
}
