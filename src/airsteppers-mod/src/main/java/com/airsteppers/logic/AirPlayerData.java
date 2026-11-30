package com.airsteppers.logic;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Per-player state synced between server and tracking clients for Air Steppers v2.0.
 * Minimalist — zero HUD bars; includes smooth emergence & Q/Z/X/C ability animation timers.
 */
public final class AirPlayerData {
    public static final int FLIGHT_IDLE = 0;
    public static final int FLIGHT_HOVER = 1;
    public static final int FLIGHT_ROCKET = 2;

    public static final int CAST_NONE = 0;
    public static final int CAST_LANCE = 1;
    public static final int CAST_CRESCENT = 2;
    public static final int CAST_Q_SURGE = 3;
    public static final int CAST_Z_BLINK = 4;
    public static final int CAST_X_CYCLONE = 5;
    public static final int CAST_C_BARRAGE = 6;
    public static final int CAST_TENDRIL_THROW = 7;
    public static final int CAST_AIR_DASH = 8;

    public int flightState = FLIGHT_IDLE;
    public boolean monsterActive = false;
    public float monsterEnergy = 100.0F;
    public int ghostEmergeTicks = 0; // 0..16 smooth animation as Wind Monster emerges out of you!
    public int qSurgeTicks = 0;      // 0..24 animation as Wind Monster erupts forward on [Q]
    public int castAnimType = CAST_NONE;
    public int castAnimTicks = 0;

    public int leftChargeTicks = 0;

    public boolean tendrilActive = false;
    public float tendrilLength = 6.5F; // 2.5..12 normal, 2.5..24 Colossal Monster Form!
    public int grabbedEntityId = -1;
    public int chokeTicks = 0;
    public float soulHandProgress = 0.0F;

    public int grabbedBlockStateId = 0;
    public double tendrilTipX = 0.0;
    public double tendrilTipY = 0.0;
    public double tendrilTipZ = 0.0;

    public float bankingRoll = 0.0F;

    // Tiny anti-bounce server timers (unlimited spam!)
    public int soulRipCooldown = 0;
    public int qCooldown = 0;
    public int zCooldown = 0;
    public int xCooldown = 0;
    public int cCooldown = 0;
    public int dashCooldown = 0;

    public boolean hasGrabbedBlock() {
        return grabbedBlockStateId != 0 && !Block.stateById(grabbedBlockStateId).isAir();
    }

    public BlockState getGrabbedBlockState() {
        if (grabbedBlockStateId == 0) return Blocks.AIR.defaultBlockState();
        return Block.stateById(grabbedBlockStateId);
    }

    public void setGrabbedBlockState(BlockState state) {
        this.grabbedBlockStateId = (state == null || state.isAir()) ? 0 : Block.getId(state);
    }

    public float getMaxTendrilLength() {
        return monsterActive ? 24.0F : 12.0F;
    }

    public void triggerCastAnim(int type, int ticks) {
        this.castAnimType = type;
        this.castAnimTicks = ticks;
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
        this.ghostEmergeTicks = 0;
        this.qSurgeTicks = 0;
        this.castAnimType = CAST_NONE;
        this.castAnimTicks = 0;
    }
}
