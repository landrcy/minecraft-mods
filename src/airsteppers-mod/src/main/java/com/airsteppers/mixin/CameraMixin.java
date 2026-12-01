package com.airsteppers.mixin;

import com.airsteppers.item.AirSteppersItem;
import com.airsteppers.logic.AirPlayerData;
import com.airsteppers.registry.ModAttachments;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Smoothly elevates the camera eye position when suspended high inside the towering Full-Body Wind Monster,
 * so switching between F5 third-person and normal first-person POV is 100% seamless with zero height jump!
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private Vec3 position;

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "setup", at = @At("TAIL"))
    private void airsteppers$elevateMonsterCamera(
            BlockGetter level,
            Entity entity,
            boolean detached,
            boolean thirdPersonReverse,
            float partialTick,
            CallbackInfo ci
    ) {
        if (!(entity instanceof Player player) || !AirSteppersItem.isWearing(player)) {
            return;
        }
        AirPlayerData data = player.getData(ModAttachments.AIR_DATA);
        if (!data.monsterActive || data.flightState == AirPlayerData.FLIGHT_ROCKET) {
            return;
        }
        float emerge = Mth.clamp((data.ghostEmergeTicks + partialTick) / 14.0F, 0.0F, 1.0F);
        float ease = 1.0F - (1.0F - emerge) * (1.0F - emerge);
        float hoverBob = Mth.sin((player.tickCount + partialTick) * 0.14F) * 0.05F;
        double liftY = (1.15 * ease) + hoverBob * ease;
        this.setPosition(this.position.x, this.position.y + liftY, this.position.z);
    }
}
