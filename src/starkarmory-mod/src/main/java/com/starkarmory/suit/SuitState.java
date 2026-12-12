package com.starkarmory.suit;

import net.minecraft.network.FriendlyByteBuf;

/**
 * Synchronized per-player Iron Man suit state driving flight physics, abilities,
 * 3D animations (folding faceplate, nanite wave, Crab Cannon, Nano Blade/Shield,
 * Lightning Refocuser beam), and the Fisk JARVIS/FRIDAY HUD.
 */
public final class SuitState {
    public static final int WEAPON_NONE = 0;
    public static final int WEAPON_BLADE = 1;
    public static final int WEAPON_SHIELD = 2;

    public SuitType suit = SuitType.NONE;
    public boolean transformed = false;
    public float transformProgress = 0.0f;

    public boolean maskOpen = false;
    public float maskOpenProgress = 0.0f;

    public boolean flying = false;
    public boolean boosting = false;
    public boolean hovering = false;
    public boolean diving = false;
    public int barrelRollTicks = 0; // negative = left roll, positive = right roll
    public int landingAnimTicks = 0;
    public float flightSpeed = 0.0f;

    public boolean aiming = false;
    public int primaryCooldown = 0;
    public int beamChargeTicks = 0; // 0..20 (1.0s charge on Mk85)
    public int beamFireTicks = 0;   // 0..40 (2.0s continuous beam on Mk85)

    public int weaponMode = WEAPON_NONE;
    public boolean blockingShield = false;
    public float shieldHealth = 100.0f;

    public float metalSkinCharge = 100.0f;
    public float naniteEnergy = 100.0f;
    public int activeSentryCount = 0;

    // Server-side transient helpers (not serialized)
    public boolean dirty = false;
    public int syncCooldown = 0;
    public float lastFallSpeed = 0.0f;

    public boolean isSuitActive() {
        return suit != SuitType.NONE && (!suit.nanotech || transformed);
    }

    public boolean isMaskClosed() {
        return isSuitActive() && !maskOpen;
    }

    public float effectiveDamageReduction() {
        if (!isSuitActive()) return 0.0f;
        if (suit == SuitType.MARK50 && weaponMode == WEAPON_SHIELD) {
            return 0.948f; // Exact Fisk 2.4.0 rule: Mk50 shield lowers DR tier to 94.8%
        }
        return suit.damageReduction;
    }

    public void resetWhenUnequipped() {
        suit = SuitType.NONE;
        transformed = false;
        transformProgress = 0.0f;
        maskOpen = false;
        maskOpenProgress = 0.0f;
        flying = false;
        boosting = false;
        hovering = false;
        diving = false;
        barrelRollTicks = 0;
        landingAnimTicks = 0;
        flightSpeed = 0.0f;
        aiming = false;
        primaryCooldown = 0;
        beamChargeTicks = 0;
        beamFireTicks = 0;
        weaponMode = WEAPON_NONE;
        blockingShield = false;
        dirty = true;
    }

    public void copyFrom(SuitState o) {
        this.suit = o.suit;
        this.transformed = o.transformed;
        this.transformProgress = o.transformProgress;
        this.maskOpen = o.maskOpen;
        this.maskOpenProgress = o.maskOpenProgress;
        this.flying = o.flying;
        this.boosting = o.boosting;
        this.hovering = o.hovering;
        this.diving = o.diving;
        this.barrelRollTicks = o.barrelRollTicks;
        this.landingAnimTicks = o.landingAnimTicks;
        this.flightSpeed = o.flightSpeed;
        this.aiming = o.aiming;
        this.primaryCooldown = o.primaryCooldown;
        this.beamChargeTicks = o.beamChargeTicks;
        this.beamFireTicks = o.beamFireTicks;
        this.weaponMode = o.weaponMode;
        this.blockingShield = o.blockingShield;
        this.shieldHealth = o.shieldHealth;
        this.metalSkinCharge = o.metalSkinCharge;
        this.naniteEnergy = o.naniteEnergy;
        this.activeSentryCount = o.activeSentryCount;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeByte(suit.ordinal());
        int flags = 0;
        if (transformed) flags |= 1;
        if (maskOpen) flags |= 2;
        if (flying) flags |= 4;
        if (boosting) flags |= 8;
        if (hovering) flags |= 16;
        if (diving) flags |= 32;
        if (aiming) flags |= 64;
        if (blockingShield) flags |= 128;
        buf.writeByte(flags);
        buf.writeFloat(transformProgress);
        buf.writeFloat(maskOpenProgress);
        buf.writeByte(barrelRollTicks);
        buf.writeByte(landingAnimTicks);
        buf.writeFloat(flightSpeed);
        buf.writeVarInt(primaryCooldown);
        buf.writeByte(beamChargeTicks);
        buf.writeByte(beamFireTicks);
        buf.writeByte(weaponMode);
        buf.writeFloat(shieldHealth);
        buf.writeFloat(metalSkinCharge);
        buf.writeFloat(naniteEnergy);
        buf.writeVarInt(activeSentryCount);
    }

    public static SuitState read(FriendlyByteBuf buf) {
        SuitState s = new SuitState();
        s.suit = SuitType.fromOrdinal(buf.readByte());
        int flags = buf.readUnsignedByte();
        s.transformed = (flags & 1) != 0;
        s.maskOpen = (flags & 2) != 0;
        s.flying = (flags & 4) != 0;
        s.boosting = (flags & 8) != 0;
        s.hovering = (flags & 16) != 0;
        s.diving = (flags & 32) != 0;
        s.aiming = (flags & 64) != 0;
        s.blockingShield = (flags & 128) != 0;
        s.transformProgress = buf.readFloat();
        s.maskOpenProgress = buf.readFloat();
        s.barrelRollTicks = buf.readByte();
        s.landingAnimTicks = buf.readByte();
        s.flightSpeed = buf.readFloat();
        s.primaryCooldown = buf.readVarInt();
        s.beamChargeTicks = buf.readByte();
        s.beamFireTicks = buf.readByte();
        s.weaponMode = buf.readByte();
        s.shieldHealth = buf.readFloat();
        s.metalSkinCharge = buf.readFloat();
        s.naniteEnergy = buf.readFloat();
        s.activeSentryCount = buf.readVarInt();
        return s;
    }
}
