package com.airsteppers.logic;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Per-player state synced between server and tracking clients for Air Steppers abilities.
 * Kept minimalist — no HUD bars; all feedback is visual/diegetic in-world.
 */
public final class AirPlayerData {
    public static final int FLIGHT_IDLE = 0;
    public static final int FLIGHT_FLOAT = 1;
    public static final int FLIGHT_ROCKET = 2;

    public int flightState = FLIGHT_IDLE;
    public int airJumpsUsed = 0;
    public boolean monsterActive = false;
    public float monsterEnergy = 100.0F; // Internal energy (0..100), refilled by souls & passive regen

    public int leftChargeTicks = 0; // Diegetic hand-swirl charge indicator

    public boolean tendrilActive = false;
    public float tendrilLength = 8.0F; // Adjustable via scroll wheel (3..20 normal, 3..28 in V mode)
    public int grabbedEntityId = -1;
    public int chokeTicks = 0;
    public float soulHandProgress = 0.0F; // 0..1 second hand emerging & pulling soul from throat

    public int grabbedBlockStateId = 0; // 0 = none
    public double tendrilTipX = 0.0;
    public double tendrilTipY = 0.0;
    public double tendrilTipZ = 0.0;

    public float bankingRoll = 0.0F; // Visual Superman roll banking (-35..+35 deg)

    // Non-synced server helper state
    public int soulRipCooldown = 0;

    public boolean hasGrabbedBlock() {
        return grabbedBlockStateId != 0 && !Block.stateById(grabbedBlockStateId).isAir();
    }

    public BlockState getGrabbedBlockState() {
        if (grabbedBlockStateId == 0) {
            return Blocks.AIR.defaultBlockState();
        }
        return Block.stateById(grabbedBlockStateId);
    }

    public void setGrabbedBlockState(BlockState state) {
        if (state == null || state.isAir()) {
            this.grabbedBlockStateId = 0;
        } else {
            this.grabbedBlockStateId = Block.getId(state);
        }
    }

    public float getMaxTendrilLength() {
        return monsterActive ? 28.0F : 20.0F;
    }

    public void resetCombatStates() {
        this.flightState = FLIGHT_IDLE;
        this.leftChargeTicks = 0;
        this.tendrilActive = false;
        this.grabbedEntityId = -1;
        this.chokeTicks = 0;
        this.soulHandProgress = 0.0F;
        this.grabbedBlockStateId = 0;
        this.bankingRoll = 0.0F;
    }

    public void copyFrom(AirPlayerData other) {
        this.flightState = other.flightState;
        this.airJumpsUsed = other.airJumpsUsed;
        this.monsterActive = other.monsterActive;
        this.monsterEnergy = other.monsterEnergy;
        this.leftChargeTicks = other.leftChargeTicks;
        this.tendrilActive = other.tendrilActive;
        this.tendrilLength = other.tendrilLength;
        this.grabbedEntityId = other.grabbedEntityId;
        this.chokeTicks = other.chokeTicks;
        this.soulHandProgress = other.soulHandProgress;
        this.grabbedBlockStateId = other.grabbedBlockStateId;
        this.tendrilTipX = other.tendrilTipX;
        this.tendrilTipY = other.tendrilTipY;
        this.tendrilTipZ = other.tendrilTipZ;
        this.bankingRoll = other.bankingRoll;
    }
}
