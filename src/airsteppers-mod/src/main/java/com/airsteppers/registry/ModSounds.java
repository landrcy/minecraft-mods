package com.airsteppers.registry;

import com.airsteppers.AirSteppersMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, AirSteppersMod.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> AIR_JUMP = reg("air_jump");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOVER_HUM = reg("hover_hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_LAUNCH = reg("rocket_launch");
    public static final DeferredHolder<SoundEvent, SoundEvent> AIR_BRAKE = reg("air_brake");
    public static final DeferredHolder<SoundEvent, SoundEvent> WIND_LANCE = reg("wind_lance");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRESCENT_SLASH = reg("crescent_slash");
    public static final DeferredHolder<SoundEvent, SoundEvent> GHOST_EMERGE = reg("ghost_emerge");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_RIP = reg("soul_rip");
    public static final DeferredHolder<SoundEvent, SoundEvent> GALE_BLINK = reg("gale_blink");
    public static final DeferredHolder<SoundEvent, SoundEvent> CYCLONE_PULL = reg("cyclone_pull");

    private static DeferredHolder<SoundEvent, SoundEvent> reg(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(AirSteppersMod.id(name)));
    }

    private ModSounds() {
    }

    public static void register(IEventBus eventBus) {
        SOUNDS.register(eventBus);
    }
}
