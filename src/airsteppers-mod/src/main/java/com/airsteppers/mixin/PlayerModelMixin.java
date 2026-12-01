package com.airsteppers.mixin;

import com.airsteppers.item.AirSteppersItem;
import com.airsteppers.logic.AirPlayerData;
import com.airsteppers.registry.ModAttachments;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Third-person (F5) player arm animations for Air Steppers v2.4:
 * - Rocket Flight: Both arms outstretched straight ahead in aerodynamic Superman flight pose!
 * - Every Attack Animation (Lance punch, Crescent slash, Q surge, Z blink, X cyclone heave,
 *   C barrage combo, Tendril grip/throw, Air Dash) mirrored cleanly on both arms & sleeves!
 */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin<T extends LivingEntity> extends HumanoidModel<T> {
    @Shadow
    @Final
    public ModelPart leftSleeve;

    @Shadow
    @Final
    public ModelPart rightSleeve;

    protected PlayerModelMixin(ModelPart root) {
        super(root);
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void airsteppers$applyThirdPersonArmAnimations(
            T entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo ci
    ) {
        if (!(entity instanceof Player player) || !AirSteppersItem.isWearing(player)) {
            return;
        }
        if (!player.getMainHandItem().isEmpty()) {
            return;
        }

        AirPlayerData data = player.getData(ModAttachments.AIR_DATA);
        boolean modified = false;

        // 1. Superman Rocket Flight: BOTH arms locked boldly straight ahead in front of the player!
        if (data.flightState == AirPlayerData.FLIGHT_ROCKET) {
            float micro = Mth.sin(ageInTicks * 0.35F) * 0.03F;
            this.leftArm.xRot = -3.02F + micro;
            this.rightArm.xRot = -3.02F - micro;
            this.leftArm.yRot = 0.06F;
            this.rightArm.yRot = -0.06F;
            this.leftArm.zRot = -0.10F;
            this.rightArm.zRot = 0.10F;
            modified = true;
        }
        // 2. Active Wind Tendril gripping reach
        else if (data.tendrilActive) {
            float pitchRad = headPitch * Mth.DEG_TO_RAD;
            this.rightArm.xRot = -1.52F + pitchRad * 0.75F;
            this.rightArm.yRot = -0.12F;
            this.rightArm.zRot = 0.12F;
            this.leftArm.xRot = -0.35F;
            this.leftArm.zRot = -0.22F;
            modified = true;
        }
        // 3. Charging Crescent Slash wind-up
        else if (data.leftChargeTicks > 0) {
            float cf = Mth.clamp(data.leftChargeTicks / 12.0F, 0.0F, 1.0F);
            this.rightArm.xRot = Mth.lerp(cf, -0.4F, -2.15F);
            this.rightArm.yRot = Mth.lerp(cf, 0.0F, -0.75F);
            this.rightArm.zRot = Mth.lerp(cf, 0.1F, 0.55F);
            this.leftArm.xRot = Mth.lerp(cf, -0.3F, -1.25F);
            this.leftArm.yRot = 0.25F * cf;
            modified = true;
        }

        // 4. Active Cast Animations in Third-Person (F5)!
        if (data.castAnimTicks > 0 && data.castAnimType != AirPlayerData.CAST_NONE) {
            float dur = switch (data.castAnimType) {
                case AirPlayerData.CAST_Q_SURGE -> 22.0F;
                case AirPlayerData.CAST_X_CYCLONE, AirPlayerData.CAST_C_BARRAGE -> 16.0F;
                case AirPlayerData.CAST_CRESCENT -> 14.0F;
                case AirPlayerData.CAST_TENDRIL_THROW -> 11.0F;
                default -> 10.0F;
            };
            float p = Mth.clamp(1.0F - (data.castAnimTicks / dur), 0.0F, 1.0F);
            float snap = Mth.sin(p * Mth.PI);
            float fastOut = p < 0.35F ? (p / 0.35F) : Mth.clamp(1.0F - (p - 0.35F) / 0.65F, 0.0F, 1.0F);
            float ease = 1.0F - (1.0F - fastOut) * (1.0F - fastOut);

            switch (data.castAnimType) {
                case AirPlayerData.CAST_LANCE -> {
                    this.rightArm.xRot = -1.68F * ease - 0.25F * (1.0F - ease);
                    this.rightArm.yRot = 0.18F * ease;
                    this.leftArm.xRot = 0.45F * ease;
                    this.leftArm.zRot = -0.22F * ease;
                }
                case AirPlayerData.CAST_CRESCENT -> {
                    this.rightArm.xRot = -1.48F;
                    this.rightArm.yRot = Mth.lerp(p, -1.15F, 1.15F);
                    this.rightArm.zRot = 0.42F * snap;
                    this.leftArm.xRot = 0.35F * snap;
                }
                case AirPlayerData.CAST_Q_SURGE -> {
                    if (p < 0.28F) {
                        float k = p / 0.28F;
                        this.leftArm.xRot = -1.35F * k;
                        this.rightArm.xRot = -1.35F * k;
                        this.leftArm.yRot = -0.65F * k;
                        this.rightArm.yRot = 0.65F * k;
                    } else {
                        float k = Mth.sin(((p - 0.28F) / 0.72F) * Mth.PI);
                        this.leftArm.xRot = -1.78F * k - 0.3F;
                        this.rightArm.xRot = -1.78F * k - 0.3F;
                        this.leftArm.zRot = -0.55F * k;
                        this.rightArm.zRot = 0.55F * k;
                    }
                }
                case AirPlayerData.CAST_Z_BLINK, AirPlayerData.CAST_AIR_DASH -> {
                    this.leftArm.xRot = 0.95F * snap;
                    this.rightArm.xRot = 0.95F * snap;
                    this.leftArm.zRot = -0.40F * snap;
                    this.rightArm.zRot = 0.40F * snap;
                }
                case AirPlayerData.CAST_X_CYCLONE -> {
                    if (p < 0.35F) {
                        float k = p / 0.35F;
                        this.leftArm.xRot = -0.65F * k;
                        this.rightArm.xRot = -0.65F * k;
                    } else {
                        float heave = Mth.sin(((p - 0.35F) / 0.65F) * Mth.PI);
                        this.leftArm.xRot = -2.65F * heave - 0.35F;
                        this.rightArm.xRot = -2.65F * heave - 0.35F;
                        this.leftArm.zRot = -0.38F * heave;
                        this.rightArm.zRot = 0.38F * heave;
                    }
                }
                case AirPlayerData.CAST_C_BARRAGE -> {
                    float alt = Mth.sin(p * Mth.TWO_PI * 1.5F);
                    this.leftArm.xRot = -1.45F + alt * 0.45F;
                    this.rightArm.xRot = -1.45F - alt * 0.45F;
                    this.leftArm.yRot = alt * 0.85F;
                    this.rightArm.yRot = -alt * 0.85F;
                }
                case AirPlayerData.CAST_TENDRIL_THROW -> {
                    this.rightArm.xRot = Mth.lerp(p, -2.05F, -0.55F);
                    this.rightArm.yRot = snap * 0.95F;
                }
                default -> {
                }
            }
            modified = true;
        }

        if (modified) {
            this.leftSleeve.copyFrom(this.leftArm);
            this.rightSleeve.copyFrom(this.rightArm);
        }
    }
}
