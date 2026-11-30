package com.nanomultitool.registry;

import com.nanomultitool.NanoMultiToolMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, NanoMultiToolMod.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> MORPH_SHIFT = reg("morph_shift");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHARGE_HUM = reg("charge_hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> NANO_STRIKE = reg("nano_strike");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOW_DRAW = reg("bow_draw");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOW_FIRE = reg("bow_fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEGA_BOW_FIRE = reg("mega_bow_fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEGA_PLASMA_BOOM = reg("mega_plasma_boom");

    private static DeferredHolder<SoundEvent, SoundEvent> reg(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(NanoMultiToolMod.id(name)));
    }

    private ModSounds() {
    }

    public static void register(IEventBus eventBus) {
        SOUNDS.register(eventBus);
    }
}
