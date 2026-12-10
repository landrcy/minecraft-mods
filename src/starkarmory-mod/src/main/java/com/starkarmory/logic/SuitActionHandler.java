package com.starkarmory.logic;

import com.starkarmory.config.StarkConfig;
import com.starkarmory.entity.IronManSentryEntity;
import com.starkarmory.entity.RepulsorBoltEntity;
import com.starkarmory.network.SuitActionPacket;
import com.starkarmory.registry.ModEntities;
import com.starkarmory.registry.ModParticles;
import com.starkarmory.registry.ModSounds;
import com.starkarmory.suit.SuitState;
import com.starkarmory.suit.SuitStateManager;
import com.starkarmory.suit.SuitType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Server-authoritative handler for all Fisk-themed Iron Man abilities, Sentry eject,
 * Nanite transformation, Controlled Flight maneuvers, Repulsors, Crab Cannon, and Unibeam.
 */
public final class SuitActionHandler {
    private SuitActionHandler() {}

    public static void handleAction(ServerPlayer player, SuitActionPacket.Action action, boolean flag) {
        SuitState state = SuitStateManager.getServer(player);
        SuitType equipped = SuitType.detectEquipped(player);
        if (equipped == SuitType.NONE) {
            return;
        }
        state.suit = equipped;
        ServerLevel level = player.level();

        switch (action) {
            case TOGGLE_TRANSFORM -> {
                if (equipped == SuitType.MARK46) {
                    ejectMark46Sentry(player, state, level);
                } else if (equipped.nanotech) {
                    if (!state.transformed) {
                        if (StarkConfig.STRICT_FISK_NANITE_TIMER.get() && state.naniteEnergy < 5.0f) {
                            player.sendOverlayMessage(Component.literal("Nanites recharging...")
                                    .withStyle(ChatFormatting.RED));
                            return;
                        }
                        state.transformed = true;
                        state.maskOpen = false;
                        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                                ModSounds.NANITE_EQUIP.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
                        level.sendParticles(ModParticles.NANITE_HEX.get(),
                                player.getX(), player.getY() + 1.0, player.getZ(),
                                28, 0.45, 0.75, 0.45, 0.06);
                    } else {
                        state.transformed = false;
                        state.flying = false;
                        state.boosting = false;
                        state.hovering = false;
                        state.diving = false;
                        state.aiming = false;
                        state.beamChargeTicks = 0;
                        state.beamFireTicks = 0;
                        state.weaponMode = SuitState.WEAPON_NONE;
                        state.blockingShield = false;
                        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                                ModSounds.NANITE_RETRACT.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
                        level.sendParticles(ModParticles.NANITE_HEX.get(),
                                player.getX(), player.getY() + 1.0, player.getZ(),
                                20, 0.4, 0.65, 0.4, 0.05);
                    }
                    state.dirty = true;
                }
            }

            case TOGGLE_MASK -> {
                if (!state.isSuitActive()) return;
                state.maskOpen = !state.maskOpen;
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        state.maskOpen ? ModSounds.FACEPLATE_OPEN.get() : ModSounds.FACEPLATE_CLOSE.get(),
                        SoundSource.PLAYERS, 0.9f, 1.0f);
                state.dirty = true;
            }

            case TOGGLE_HOVER -> {
                if (!state.isSuitActive()) return;
                state.hovering = !state.hovering;
                if (state.hovering) {
                    state.flying = false;
                    state.boosting = false;
                    state.diving = false;
                    if (player.getAbilities().flying) {
                        player.getAbilities().flying = false;
                        player.onUpdateAbilities();
                    }
                    if (player.onGround()) {
                        player.setDeltaMovement(player.getDeltaMovement().x, 0.34, player.getDeltaMovement().z);
                        player.setOnGround(false);
                        player.syncVelocity = true;
                    }
                    player.setNoGravity(true);
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            ModSounds.THRUSTER_HOVER.get(), SoundSource.PLAYERS, 0.85f, 1.05f);
                } else {
                    player.setNoGravity(false);
                }
                state.dirty = true;
            }

            case SET_AIMING -> {
                if (!state.isSuitActive()) {
                    state.aiming = false;
                    return;
                }
                if (flag && !state.aiming) {
                    if (equipped == SuitType.MARK85) {
                        if (state.primaryCooldown <= 0 && state.beamFireTicks <= 0) {
                            state.aiming = true;
                            state.beamChargeTicks = 1;
                            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                                    ModSounds.UNIBEAM_CHARGE.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
                        }
                    } else {
                        state.aiming = true;
                        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                                ModSounds.REPULSOR_AIM.get(), SoundSource.PLAYERS, 0.75f, 1.0f);
                    }
                    state.dirty = true;
                } else if (!flag && state.aiming) {
                    state.aiming = false;
                    if (state.beamFireTicks <= 0) {
                        state.beamChargeTicks = 0;
                    }
                    state.dirty = true;
                }
            }

            case FIRE_PRIMARY -> {
                if (!state.isSuitActive() || !state.aiming || state.primaryCooldown > 0) return;
                if (equipped == SuitType.MARK46 || equipped == SuitType.MARK50) {
                    fireRepulsorOrCrabCannon(player, state, level, equipped);
                }
            }

            case SECONDARY_WEAPON -> {
                if (!state.isSuitActive() || !equipped.nanotech) return;
                int prev = state.weaponMode;
                if (equipped == SuitType.MARK50) {
                    if (flag) {
                        state.weaponMode = (state.weaponMode == SuitState.WEAPON_SHIELD)
                                ? SuitState.WEAPON_NONE : SuitState.WEAPON_SHIELD;
                    } else {
                        state.weaponMode = (state.weaponMode == SuitState.WEAPON_BLADE)
                                ? SuitState.WEAPON_NONE : SuitState.WEAPON_BLADE;
                    }
                } else if (equipped == SuitType.MARK85) {
                    state.weaponMode = switch (state.weaponMode) {
                        case SuitState.WEAPON_NONE -> SuitState.WEAPON_SHIELD;
                        case SuitState.WEAPON_SHIELD -> SuitState.WEAPON_BLADE;
                        default -> SuitState.WEAPON_NONE;
                    };
                }
                if (state.weaponMode != SuitState.WEAPON_SHIELD) {
                    state.blockingShield = false;
                }
                if (prev != state.weaponMode) {
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            ModSounds.NANO_WEAPON_DEPLOY.get(), SoundSource.PLAYERS, 0.9f,
                            state.weaponMode == SuitState.WEAPON_NONE ? 0.78f : 1.12f);
                    level.sendParticles(ModParticles.NANITE_HEX.get(),
                            player.getX(), player.getY() + 1.1, player.getZ(),
                            12, 0.35, 0.35, 0.35, 0.05);
                    state.dirty = true;
                }
            }

            case SET_BLOCKING -> {
                boolean canBlock = state.isSuitActive()
                        && state.weaponMode == SuitState.WEAPON_SHIELD
                        && state.shieldHealth > 1.0f;
                boolean next = flag && canBlock;
                if (state.blockingShield != next) {
                    state.blockingShield = next;
                    state.dirty = true;
                }
            }

            case FLIGHT_START -> {
                if (!state.isSuitActive()) return;
                state.flying = true;
                state.hovering = false;
                state.diving = false;
                if (player.getAbilities().flying) {
                    player.getAbilities().flying = false;
                    player.onUpdateAbilities();
                }
                Vec3 look = player.getLookAngle().normalize();
                if (player.onGround()) {
                    player.setDeltaMovement(look.x * 0.45, Math.max(0.56, look.y * 0.65 + 0.36), look.z * 0.45);
                    player.setOnGround(false);
                    player.syncVelocity = true;
                }
                player.setNoGravity(true);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.THRUSTER_BOOST.get(), SoundSource.PLAYERS, 0.85f, 1.15f);
                state.dirty = true;
            }

            case FLIGHT_STOP -> {
                if (state.flying || state.diving || state.boosting) {
                    state.flying = false;
                    state.boosting = false;
                    state.diving = false;
                    player.setNoGravity(state.hovering);
                    state.dirty = true;
                }
            }

            case FLIGHT_BOOST -> {
                if (!state.isSuitActive() || !state.flying) {
                    if (state.boosting) {
                        state.boosting = false;
                        state.dirty = true;
                    }
                    return;
                }
                if (flag && !state.boosting) {
                    state.boosting = true;
                    state.diving = false;
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            ModSounds.THRUSTER_BOOST.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
                    state.dirty = true;
                } else if (!flag && state.boosting) {
                    state.boosting = false;
                    state.dirty = true;
                }
            }

            case FLIGHT_DIVE -> {
                if (!state.isSuitActive()) return;
                state.flying = false;
                state.boosting = false;
                state.hovering = false;
                state.diving = true;
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.THRUSTER_BOOST.get(), SoundSource.PLAYERS, 0.7f, 0.75f);
                state.dirty = true;
            }

            case BARREL_ROLL_LEFT, BARREL_ROLL_RIGHT -> {
                if (!state.isSuitActive() || !state.flying || state.barrelRollTicks != 0) return;
                boolean right = (action == SuitActionPacket.Action.BARREL_ROLL_RIGHT);
                state.barrelRollTicks = right ? 14 : -14;
                Vec3 look = player.getLookAngle();
                Vec3 side = new Vec3(-look.z, 0, look.x);
                if (side.lengthSqr() > 1e-4) {
                    side = side.normalize().scale(right ? 1.15 : -1.15);
                    player.setDeltaMovement(player.getDeltaMovement().add(side));
                    player.syncVelocity = true;
                }
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.THRUSTER_BOOST.get(), SoundSource.PLAYERS, 0.75f, 1.35f);
                state.dirty = true;
            }
        }

        if (state.dirty) {
            SuitStateManager.syncToTracking(player);
        }
    }

    private static void fireRepulsorOrCrabCannon(ServerPlayer player, SuitState state, ServerLevel level, SuitType suit) {
        boolean explosive = (suit == SuitType.MARK50);
        Vec3 look = player.getLookAngle().normalize();
        Vec3 rightVec = look.cross(new Vec3(0, 1, 0));
        if (rightVec.lengthSqr() < 1e-4) rightVec = new Vec3(1, 0, 0);
        rightVec = rightVec.normalize();
        Vec3 origin = player.getEyePosition().add(look.scale(0.85)).add(rightVec.scale(0.32)).add(0, -0.18, 0);

        RepulsorBoltEntity bolt = RepulsorBoltEntity.create(level, player, origin, look, suit.primaryDamage, explosive);
        level.addFreshEntity(bolt);

        state.primaryCooldown = suit.primaryCooldownTicks;
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                explosive ? ModSounds.CRAB_CANNON_FIRE.get() : ModSounds.REPULSOR_FIRE.get(),
                SoundSource.PLAYERS, 1.0f, 0.96f + level.getRandom().nextFloat() * 0.08f);
        level.sendParticles(ModParticles.REPULSOR_SPARK.get(), origin.x, origin.y, origin.z,
                explosive ? 12 : 7, 0.12, 0.12, 0.12, 0.08);

        if (state.flying || state.hovering) {
            player.setDeltaMovement(player.getDeltaMovement().add(look.scale(-0.18)));
            player.syncVelocity = true;
        }
        state.dirty = true;
    }

    private static void ejectMark46Sentry(ServerPlayer player, SuitState state, ServerLevel level) {
        int currentCount = countActiveSentries(player, level);
        if (currentCount >= StarkConfig.MAX_SENTRIES_PER_PLAYER.get()) {
            player.sendOverlayMessage(Component.literal("Maximum active Mark 46 Sentries reached (" + currentCount + ").")
                    .withStyle(ChatFormatting.RED));
            return;
        }

        ItemStack[] armor4 = new ItemStack[] {
                player.getItemBySlot(EquipmentSlot.HEAD).copy(),
                player.getItemBySlot(EquipmentSlot.CHEST).copy(),
                player.getItemBySlot(EquipmentSlot.LEGS).copy(),
                player.getItemBySlot(EquipmentSlot.FEET).copy()
        };

        IronManSentryEntity sentry = ModEntities.IRON_MAN_SENTRY.get().create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
        if (sentry == null) return;

        sentry.setPos(player.getX(), player.getY(), player.getZ());
        sentry.setYRot(player.getYRot());
        sentry.setYHeadRot(player.getYRot());
        sentry.yBodyRot = player.getYRot();
        sentry.configureFromPlayer(player, armor4);
        level.addFreshEntity(sentry);

        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);

        Vec3 back = player.getLookAngle().multiply(1, 0, 1);
        if (back.lengthSqr() > 1e-4) {
            back = back.normalize().scale(-0.75);
            player.setDeltaMovement(back.x, 0.28, back.z);
            player.syncVelocity = true;
        }

        state.resetWhenUnequipped();
        state.activeSentryCount = currentCount + 1;
        level.playSound(null, sentry.getX(), sentry.getY(), sentry.getZ(),
                ModSounds.SENTRY_EJECT.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
        level.sendParticles(ModParticles.REPULSOR_SPARK.get(), sentry.getX(), sentry.getY() + 1.0, sentry.getZ(),
                18, 0.35, 0.6, 0.35, 0.08);
        player.sendOverlayMessage(Component.literal("Mark 46 Sentry Mode engaged — Right-click suit to open back & re-enter!")
                .withStyle(ChatFormatting.AQUA));
    }

    public static int countActiveSentries(ServerPlayer player, ServerLevel level) {
        AABB search = player.getBoundingBox().inflate(128.0);
        return level.getEntitiesOfClass(IronManSentryEntity.class, search, s -> s.isOwnedBy(player.getUUID())).size();
    }
}
