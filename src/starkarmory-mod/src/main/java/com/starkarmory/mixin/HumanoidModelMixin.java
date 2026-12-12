package com.starkarmory.mixin;

import com.starkarmory.suit.SuitState;
import com.starkarmory.suit.SuitStateManager;
import com.starkarmory.suit.SuitType;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies iconic Fisk's Superheroes 3rd-person poses for Iron Man:
 * - Aerodynamic Supersonic Jet Flight & Dive
 * - Stabilized Hover Mode
 * - Repulsor / Crab Cannon single-arm aim
 * - Mark 85 dual-arm Continuous Repulsor / Unibeam stance
 * - Nano/Holographic Shield defensive block stance
 * - 3-point knee-down Superhero Landing crouch!
 */
@Mixin(value = HumanoidModel.class, remap = false)
public abstract class HumanoidModelMixin<T extends HumanoidRenderState> {
    @Shadow(remap = false) @Final public ModelPart head;
    @Shadow(remap = false) @Final public ModelPart body;
    @Shadow(remap = false) @Final public ModelPart rightArm;
    @Shadow(remap = false) @Final public ModelPart leftArm;
    @Shadow(remap = false) @Final public ModelPart rightLeg;
    @Shadow(remap = false) @Final public ModelPart leftLeg;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"), remap = false)
    private void starkarmory$applyIronManPoses(T state, CallbackInfo ci) {
        if (!(state instanceof AvatarRenderState avatar)) return;
        SuitState st = SuitStateManager.getClient(avatar.id);
        if (st == null || !st.isSuitActive()) return;

        float t = state.ageInTicks;

        if (st.landingAnimTicks > 0) {
            // Iconic 3-point Superhero Landing pose (right fist slamming ground, knee bent!)
            float w = Mth.clamp(st.landingAnimTicks / 10.0f, 0.0f, 1.0f);
            this.body.xRot = Mth.lerp(w, this.body.xRot, 0.58f);
            this.head.xRot = Mth.lerp(w, this.head.xRot, -0.25f);
            this.rightArm.xRot = Mth.lerp(w, this.rightArm.xRot, -0.95f);
            this.rightArm.zRot = Mth.lerp(w, this.rightArm.zRot, 0.18f);
            this.leftArm.xRot = Mth.lerp(w, this.leftArm.xRot, 0.65f);
            this.leftArm.zRot = Mth.lerp(w, this.leftArm.zRot, -0.55f);
            this.rightLeg.xRot = Mth.lerp(w, this.rightLeg.xRot, -0.85f);
            this.leftLeg.xRot = Mth.lerp(w, this.leftLeg.xRot, 0.95f);
            return;
        }

        if (st.flying || st.diving) {
            // Swept-back supersonic Iron Man jet pose!
            this.head.xRot = -0.55f;
            this.rightArm.xRot = 0.24f;
            this.rightArm.zRot = 0.26f;
            this.leftArm.xRot = 0.24f;
            this.leftArm.zRot = -0.26f;
            this.rightLeg.xRot = 0.08f + Mth.sin(t * 0.25f) * 0.03f;
            this.leftLeg.xRot = 0.08f - Mth.sin(t * 0.25f) * 0.03f;
            this.rightLeg.zRot = 0.05f;
            this.leftLeg.zRot = -0.05f;
        } else if (st.hovering) {
            // Stabilized Iron Man palm-out hover stance!
            float bob = Mth.sin(t * 0.16f) * 0.06f;
            this.rightArm.xRot = 0.15f + bob;
            this.rightArm.zRot = 0.34f;
            this.leftArm.xRot = 0.15f - bob;
            this.leftArm.zRot = -0.34f;
            this.rightLeg.xRot = 0.12f;
            this.leftLeg.xRot = -0.06f;
        }

        // Aiming / Continuous Repulsor Beam overrides arm rotation cleanly even mid-flight!
        if (st.aiming || st.beamChargeTicks > 0 || st.beamFireTicks > 0) {
            float pitchRad = state.xRot * Mth.DEG_TO_RAD;
            float yawRad = state.yRot * Mth.DEG_TO_RAD;
            this.rightArm.xRot = -Mth.HALF_PI + pitchRad;
            this.rightArm.yRot = yawRad * 0.65f;
            this.rightArm.zRot = 0.0f;
            if (st.suit == SuitType.MARK85 && (st.beamChargeTicks > 0 || st.beamFireTicks > 0)) {
                this.leftArm.xRot = -Mth.HALF_PI + pitchRad;
                this.leftArm.yRot = yawRad * 0.65f;
                this.leftArm.zRot = 0.0f;
            }
        }

        // Nano / Holographic Shield defensive raise
        if (st.weaponMode == SuitState.WEAPON_SHIELD && st.blockingShield) {
            this.leftArm.xRot = -0.95f;
            this.leftArm.yRot = 0.62f;
            this.leftArm.zRot = 0.0f;
        }
    }
}
