package io.github.landrcy.sa35pistol;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Springfield Armory SA-35 (Browning Hi-Power 9mm) semi-automatic pistol item.
 * - Right-click: Fire 9mm round (6.0 body / 9.0 headshot damage, 64-block range, recoil, muzzle flash & smoke).
 * - Shift + Right-click (or fire at 0 rounds): Reload 15-round magazine with mechanical sound cues.
 */
public final class Sa35PistolItem extends Item {

    public static final int MAX_AMMO = 15;
    private static final String TAG_AMMO = "sa35_ammo";
    private static final double RANGE = 64.0;
    private static final float BODY_DAMAGE = 6.0f;
    private static final float HEADSHOT_DAMAGE = 9.0f;
    private static final int FIRE_COOLDOWN_TICKS = 4;
    private static final int RELOAD_COOLDOWN_TICKS = 26;

    public Sa35PistolItem(Properties properties) {
        super(properties);
    }

    public static int getAmmo(ItemStack stack) {
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) {
            return MAX_AMMO;
        }
        CompoundTag tag = cd.copyTag();
        return tag.contains(TAG_AMMO) ? Math.max(0, Math.min(MAX_AMMO, tag.getIntOr(TAG_AMMO, MAX_AMMO))) : MAX_AMMO;
    }

    public static void setAmmo(ItemStack stack, int ammo) {
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        CompoundTag tag = cd != null ? cd.copyTag() : new CompoundTag();
        tag.putInt(TAG_AMMO, Math.max(0, Math.min(MAX_AMMO, ammo)));
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    private static void sendActionBar(Player player, Component msg) {
        if (player instanceof ServerPlayer sp) {
            sp.sendSystemMessage(msg, true);
        }
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int ammo = getAmmo(stack);

        // Shift + Right-Click or empty mag -> Reload
        if (player.isShiftKeyDown() || ammo <= 0) {
            if (ammo >= MAX_AMMO && player.isShiftKeyDown()) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide()) {
                setAmmo(stack, MAX_AMMO);
                player.getCooldowns().addCooldown(stack, RELOAD_COOLDOWN_TICKS);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), SoundSource.PLAYERS, 0.9f, 1.35f);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.65f, 1.75f);
                sendActionBar(player,
                        Component.literal("SA-35 Reloaded [15 / 15]").withStyle(ChatFormatting.GRAY));
            }
            return InteractionResult.SUCCESS;
        }

        // Client-side crisp upward recoil kick
        if (level.isClientSide()) {
            player.setXRot(player.getXRot() - 1.8f);
            return InteractionResult.SUCCESS;
        }

        // Server-side 9mm firing logic
        ServerLevel serverLevel = (ServerLevel) level;
        int nextAmmo = ammo - 1;
        setAmmo(stack, nextAmmo);
        player.getCooldowns().addCooldown(stack, FIRE_COOLDOWN_TICKS);

        // Layered punchy 9mm gunshot + metallic slide clack
        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.42f, 2.0f);
        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.85f, 1.85f);
        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.IRON_DOOR_CLOSE, SoundSource.PLAYERS, 0.35f, 2.0f);

        Vec3 eyePos = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 endPos = eyePos.add(look.scale(RANGE));

        // Muzzle flash & gunsmoke right in front of barrel
        Vec3 rightVec = look.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 muzzlePos = eyePos.add(look.scale(0.85)).add(rightVec.scale(hand == InteractionHand.MAIN_HAND ? 0.22 : -0.22)).add(0, -0.14, 0);
        serverLevel.sendParticles(ParticleTypes.FLAME, muzzlePos.x, muzzlePos.y, muzzlePos.z, 3, 0.03, 0.03, 0.03, 0.02);
        serverLevel.sendParticles(ParticleTypes.SMOKE, muzzlePos.x, muzzlePos.y, muzzlePos.z, 4, 0.05, 0.05, 0.05, 0.02);

        // Raycast blocks first
        BlockHitResult blockHit = serverLevel.clip(new ClipContext(
                eyePos, endPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 rayEnd = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : endPos;

        // Raycast entities along the clipped ray
        AABB searchBox = player.getBoundingBox().expandTowards(look.scale(RANGE)).inflate(1.0);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                player, eyePos, rayEnd, searchBox,
                e -> !e.isSpectator() && e.isPickable() && e != player,
                RANGE * RANGE
        );

        Vec3 hitPoint = rayEnd;
        if (entityHit != null) {
            Entity target = entityHit.getEntity();
            hitPoint = entityHit.getLocation();
            if (target instanceof LivingEntity living) {
                boolean headshot = hitPoint.y >= (target.getY() + target.getBbHeight() * 0.72);
                float dmg = headshot ? HEADSHOT_DAMAGE : BODY_DAMAGE;
                living.hurtServer(serverLevel, serverLevel.damageSources().playerAttack(player), dmg);
                if (headshot) {
                    serverLevel.sendParticles(ParticleTypes.CRIT, hitPoint.x, hitPoint.y, hitPoint.z, 8, 0.15, 0.15, 0.15, 0.12);
                    serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.45f, 1.85f);
                } else {
                    serverLevel.sendParticles(ParticleTypes.DAMAGE_INDICATOR, hitPoint.x, hitPoint.y, hitPoint.z, 3, 0.1, 0.1, 0.1, 0.05);
                }
            }
        } else if (blockHit.getType() != HitResult.Type.MISS) {
            // Bullet impact spark & dust on block
            serverLevel.sendParticles(ParticleTypes.SMOKE, hitPoint.x, hitPoint.y, hitPoint.z, 5, 0.08, 0.08, 0.08, 0.03);
            serverLevel.sendParticles(ParticleTypes.CRIT, hitPoint.x, hitPoint.y, hitPoint.z, 3, 0.06, 0.06, 0.06, 0.06);
        }

        // Subtle crisp tracer trail particles
        double dist = muzzlePos.distanceTo(hitPoint);
        int steps = Math.min(28, Math.max(2, (int) (dist / 2.2)));
        for (int i = 1; i < steps; i++) {
            double t = (double) i / steps;
            Vec3 pt = muzzlePos.lerp(hitPoint, t);
            serverLevel.sendParticles(ParticleTypes.WHITE_SMOKE, pt.x, pt.y, pt.z, 1, 0, 0, 0, 0);
        }

        // Action bar ammo counter
        ChatFormatting color = nextAmmo == 0 ? ChatFormatting.RED : (nextAmmo <= 4 ? ChatFormatting.GOLD : ChatFormatting.WHITE);
        sendActionBar(player,
                Component.literal("SA-35  [" + nextAmmo + " / " + MAX_AMMO + "]" + (nextAmmo == 0 ? "  (Reload!)" : ""))
                        .withStyle(color));

        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getAmmo(stack) < MAX_AMMO;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round((getAmmo(stack) * 13.0f) / MAX_AMMO);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        int ammo = getAmmo(stack);
        if (ammo <= 3) return 0xE04040;
        if (ammo <= 7) return 0xE6A832;
        return 0xC8CDD2;
    }
}
