package com.starkarmory.entity;

import com.starkarmory.registry.ModItems;
import com.starkarmory.registry.ModParticles;
import com.starkarmory.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Fisk's Superheroes 2.4.0 Mark 46 Sentry Mode Entity:
 * - Autonomous flying/hovering Iron Man Mark 46 armor that follows & guards its owner.
 * - Fires Repulsor Blasts at any mob attacking the owner, attacked by the owner, or nearby hostile threats.
 * - Right-click toggles Open Entry Mode (deactivates thrusters, dims reactor/eyes, swings dorsal hatches open).
 * - Walking into an Open Entry Sentry re-equips your stored Mark 46 armor instantly!
 */
public class IronManSentryEntity extends PathfinderMob {
    private static final EntityDataAccessor<Boolean> DATA_OPEN_MODE =
            SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_AIMING =
            SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_HOVERING =
            SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private UUID ownerUuid;
    private final ItemStack[] storedArmor = new ItemStack[] {
            ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY
    };
    private int repulsorCooldown = 0;
    private int reentryGraceTicks = 25; // Prevents instant re-entry during eject
    public float clientHatchProgress = 0.0f;

    public IronManSentryEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 120.0)
                .add(Attributes.ARMOR, 20.0)
                .add(Attributes.ARMOR_TOUGHNESS, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.38)
                .add(Attributes.FOLLOW_RANGE, 36.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_OPEN_MODE, false);
        builder.define(DATA_AIMING, false);
        builder.define(DATA_HOVERING, false);
    }

    public void configureFromPlayer(Player owner, ItemStack[] armor4) {
        this.ownerUuid = owner.getUUID();
        for (int i = 0; i < 4; i++) {
            this.storedArmor[i] = (armor4 != null && i < armor4.length && !armor4[i].isEmpty())
                    ? armor4[i].copy() : defaultMark46Piece(i);
        }
        this.reentryGraceTicks = 30;
        this.setOpenMode(false);
    }

    private static ItemStack defaultMark46Piece(int slotIdx) {
        return switch (slotIdx) {
            case 0 -> new ItemStack(ModItems.MARK46_HELMET.get());
            case 1 -> new ItemStack(ModItems.MARK46_CHESTPLATE.get());
            case 2 -> new ItemStack(ModItems.MARK46_LEGGINGS.get());
            default -> new ItemStack(ModItems.MARK46_BOOTS.get());
        };
    }

    public boolean isOwnedBy(UUID uuid) {
        return ownerUuid != null && ownerUuid.equals(uuid);
    }

    @Nullable
    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public boolean isOpenMode() {
        return this.entityData.get(DATA_OPEN_MODE);
    }

    public void setOpenMode(boolean open) {
        this.entityData.set(DATA_OPEN_MODE, open);
        if (open) {
            this.entityData.set(DATA_AIMING, false);
            this.entityData.set(DATA_HOVERING, false);
            this.setNoGravity(false);
        }
    }

    public boolean isAiming() {
        return this.entityData.get(DATA_AIMING);
    }

    public boolean isHovering() {
        return this.entityData.get(DATA_HOVERING);
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float damageMultiplier, DamageSource source) {
        return false; // Powered Mark 46 thrusters negate fall damage
    }

    @Override
    public void tick() {
        super.tick();

        // Smooth client-side dorsal hatch swing animation
        float targetHatch = isOpenMode() ? 1.0f : 0.0f;
        clientHatchProgress += (targetHatch - clientHatchProgress) * 0.22f;

        if (level().isClientSide()) {
            if (!isOpenMode() && isHovering() && tickCount % 2 == 0) {
                level().addParticle(ModParticles.THRUSTER_FLAME.get(),
                        getX() + (random.nextDouble() - 0.5) * 0.35,
                        getY() + 0.05,
                        getZ() + (random.nextDouble() - 0.5) * 0.35,
                        0, -0.16, 0);
            }
            return;
        }

        if (reentryGraceTicks > 0) reentryGraceTicks--;
        if (repulsorCooldown > 0) repulsorCooldown--;

        ServerLevel sl = (ServerLevel) level();
        Player owner = (ownerUuid != null) ? sl.getServer().getPlayerList().getPlayer(ownerUuid) : null;

        if (isOpenMode()) {
            // Stationary open-back Iron Man suit awaiting pilot entry!
            setDeltaMovement(getDeltaMovement().multiply(0.5, 1.0, 0.5));
            if (reentryGraceTicks <= 0) {
                List<Player> nearby = sl.getEntitiesOfClass(Player.class, getBoundingBox().inflate(0.55));
                for (Player p : nearby) {
                    if (ownerUuid == null || ownerUuid.equals(p.getUUID())) {
                        reEquipIntoPlayer(p);
                        return;
                    }
                }
            }
            return;
        }

        // ---- ACTIVE AUTONOMOUS GUARD & FLIGHT AI ----
        LivingEntity target = resolveTarget(sl, owner);
        if (target != null && target.isAlive()) {
            // Aim & hover at tactical combat distance (7-12 blocks)
            this.entityData.set(DATA_AIMING, true);
            lookAtEntity(target);
            Vec3 toTarget = target.position().subtract(position());
            double dist = toTarget.length();
            Vec3 desiredPos;
            if (dist > 11.0) {
                desiredPos = target.position().add(toTarget.normalize().scale(-9.0)).add(0, 2.2, 0);
            } else if (dist < 4.5) {
                desiredPos = target.position().add(toTarget.normalize().scale(-6.5)).add(0, 2.4, 0);
            } else {
                desiredPos = position().add(0, (target.getY() + 2.0 - getY()) * 0.2, 0);
            }
            flyToward(desiredPos, 0.52);

            if (repulsorCooldown <= 0 && dist <= 28.0 && hasLineOfSight(target)) {
                fireSentryRepulsor(sl, target);
                repulsorCooldown = 26;
            }
        } else {
            this.entityData.set(DATA_AIMING, false);
            if (owner != null && owner.level() == level()) {
                double distToOwner = distanceTo(owner);
                if (distToOwner > 32.0) {
                    // Rapid thruster catch-up teleport behind owner
                    Vec3 behind = owner.position().subtract(owner.getLookAngle().scale(2.5)).add(0, 1.2, 0);
                    teleportTo(behind.x, behind.y, behind.z);
                    sl.sendParticles(ModParticles.SUPERSONIC_SHIMMER.get(), behind.x, behind.y + 1.0, behind.z, 8, 0.3, 0.4, 0.3, 0.05);
                } else if (distToOwner > 3.8) {
                    // Hover gracefully alongside owner's flank
                    Vec3 sideOffset = new Vec3(-owner.getLookAngle().z, 0, owner.getLookAngle().x).normalize().scale(2.2);
                    Vec3 hoverTarget = owner.position().add(sideOffset).add(0, 1.35 + Math.sin(tickCount * 0.08) * 0.25, 0);
                    flyToward(hoverTarget, 0.48);
                    lookAtEntity(owner);
                } else {
                    // Gentle hover idle near owner
                    this.setNoGravity(true);
                    this.entityData.set(DATA_HOVERING, true);
                    double bob = Math.sin(tickCount * 0.09) * 0.025;
                    setDeltaMovement(getDeltaMovement().scale(0.75).add(0, bob, 0));
                }
            } else {
                this.setNoGravity(false);
                this.entityData.set(DATA_HOVERING, false);
            }
        }
    }

    private void flyToward(Vec3 targetPos, double maxSpeed) {
        this.setNoGravity(true);
        this.entityData.set(DATA_HOVERING, true);
        Vec3 diff = targetPos.subtract(position());
        double dist = diff.length();
        if (dist > 0.2) {
            Vec3 desiredVel = diff.normalize().scale(Math.min(maxSpeed, dist * 0.22));
            setDeltaMovement(getDeltaMovement().lerp(desiredVel, 0.28));
        }
    }

    private void lookAtEntity(LivingEntity target) {
        double dx = target.getX() - getX();
        double dy = target.getEyeY() - getEyeY();
        double dz = target.getZ() - getZ();
        double horiz = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) (-Math.toDegrees(Math.atan2(dy, horiz)));
        setYRot(yaw);
        setYHeadRot(yaw);
        yBodyRot = yaw;
        setXRot(pitch);
    }

    @Nullable
    private LivingEntity resolveTarget(ServerLevel sl, @Nullable Player owner) {
        // 1. Prioritize whoever hurt the owner or whom the owner last attacked (authentic Fisk Sentry AI!)
        if (owner != null && owner.level() == level()) {
            LivingEntity hurtBy = owner.getLastHurtByMob();
            if (isValidTarget(hurtBy, owner) && distanceTo(hurtBy) < 28.0) {
                return hurtBy;
            }
            LivingEntity attacked = owner.getLastHurtMob();
            if (isValidTarget(attacked, owner) && distanceTo(attacked) < 28.0) {
                return attacked;
            }
        }
        // 2. Retaliate against whoever attacked this Sentry
        LivingEntity selfAttacker = getLastHurtByMob();
        if (isValidTarget(selfAttacker, owner) && distanceTo(selfAttacker) < 28.0) {
            return selfAttacker;
        }
        // 3. Proactively defend owner against hostile monsters within 16 blocks
        Vec3 center = (owner != null && owner.level() == level()) ? owner.position() : position();
        List<Mob> hostiles = sl.getEntitiesOfClass(Mob.class, AABB.ofSize(center, 32, 16, 32),
                m -> m instanceof Enemy && isValidTarget(m, owner));
        Mob nearest = null;
        double bestDist = Double.MAX_VALUE;
        for (Mob m : hostiles) {
            double d = m.distanceToSqr(center);
            if (d < bestDist) {
                bestDist = d;
                nearest = m;
            }
        }
        return nearest;
    }

    private boolean isValidTarget(@Nullable LivingEntity e, @Nullable Player owner) {
        if (e == null || !e.isAlive() || e == this || e == owner) return false;
        if (e instanceof IronManSentryEntity other && ownerUuid != null && other.isOwnedBy(ownerUuid)) return false;
        return !(e instanceof Player p && p.isCreative());
    }

    private void fireSentryRepulsor(ServerLevel sl, LivingEntity target) {
        Vec3 origin = getEyePosition().add(0, -0.25, 0);
        Vec3 aimDir = target.getBoundingBox().getCenter().subtract(origin).normalize();
        RepulsorBoltEntity bolt = RepulsorBoltEntity.create(sl, this, origin.add(aimDir.scale(0.6)), aimDir, 10.0f, false);
        sl.addFreshEntity(bolt);
        sl.playSound(null, getX(), getY(), getZ(), ModSounds.REPULSOR_FIRE.get(), SoundSource.NEUTRAL, 0.9f, 1.05f);
        sl.sendParticles(ModParticles.REPULSOR_SPARK.get(), origin.x, origin.y, origin.z, 6, 0.1, 0.1, 0.1, 0.08);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (ownerUuid != null && !ownerUuid.equals(player.getUUID())) {
            player.sendOverlayMessage(Component.literal("Access Denied — Stark Biometric Lock.")
                    .withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        boolean nowOpen = !isOpenMode();
        setOpenMode(nowOpen);
        reentryGraceTicks = 15;
        level().playSound(null, getX(), getY(), getZ(),
                nowOpen ? ModSounds.FACEPLATE_OPEN.get() : ModSounds.FACEPLATE_CLOSE.get(),
                SoundSource.PLAYERS, 0.9f, 1.0f);
        player.sendOverlayMessage(Component.literal(nowOpen
                        ? "Mark 46 Sentry: OPEN ENTRY MODE — walk into suit to equip."
                        : "Mark 46 Sentry: ACTIVE GUARD MODE engaged.")
                .withStyle(nowOpen ? ChatFormatting.YELLOW : ChatFormatting.AQUA));
        return InteractionResult.CONSUME;
    }

    private void reEquipIntoPlayer(Player player) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < 4; i++) {
            ItemStack existing = player.getItemBySlot(slots[i]);
            if (!existing.isEmpty()) {
                if (!player.getInventory().add(existing.copy())) {
                    player.drop(existing.copy(), false, net.minecraft.util.Prediction.SERVER_ONLY);
                }
            }
            ItemStack piece = storedArmor[i].isEmpty() ? defaultMark46Piece(i) : storedArmor[i].copy();
            player.setItemSlot(slots[i], piece);
            storedArmor[i] = ItemStack.EMPTY;
        }
        level().playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.FACEPLATE_CLOSE.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ModParticles.REPULSOR_SPARK.get(), player.getX(), player.getY() + 1.0, player.getZ(),
                    14, 0.4, 0.6, 0.4, 0.08);
        }
        player.sendOverlayMessage(Component.literal("Mark 46 Armor re-equipped — Welcome back, Sir.")
                .withStyle(ChatFormatting.AQUA));
        discard();
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        for (int i = 0; i < 4; i++) {
            if (!storedArmor[i].isEmpty()) {
                spawnAtLocation(level, storedArmor[i].copy());
                storedArmor[i] = ItemStack.EMPTY;
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (ownerUuid != null) {
            output.putString("owner", ownerUuid.toString());
        }
        output.putBoolean("open_mode", isOpenMode());
        for (int i = 0; i < 4; i++) {
            if (!storedArmor[i].isEmpty()) {
                output.store("armor_" + i, ItemStack.CODEC, storedArmor[i]);
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        input.getString("owner").ifPresent(s -> {
            try {
                this.ownerUuid = UUID.fromString(s);
            } catch (IllegalArgumentException ignored) {}
        });
        this.setOpenMode(input.getBooleanOr("open_mode", false));
        for (int i = 0; i < 4; i++) {
            this.storedArmor[i] = input.read("armor_" + i, ItemStack.CODEC).orElse(ItemStack.EMPTY);
        }
    }
}
