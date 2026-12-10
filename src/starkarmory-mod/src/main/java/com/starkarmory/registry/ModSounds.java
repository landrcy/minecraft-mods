package com.starkarmory.registry;

import com.starkarmory.StarkArmoryMod;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, StarkArmoryMod.MOD_ID);

    public static final RegistryObject<SoundEvent> REPULSOR_AIM = reg("repulsor_aim");
    public static final RegistryObject<SoundEvent> REPULSOR_FIRE = reg("repulsor_fire");
    public static final RegistryObject<SoundEvent> CRAB_CANNON_FIRE = reg("crab_cannon_fire");
    public static final RegistryObject<SoundEvent> UNIBEAM_CHARGE = reg("unibeam_charge");
    public static final RegistryObject<SoundEvent> UNIBEAM_FIRE = reg("unibeam_fire");
    public static final RegistryObject<SoundEvent> FACEPLATE_OPEN = reg("faceplate_open");
    public static final RegistryObject<SoundEvent> FACEPLATE_CLOSE = reg("faceplate_close");
    public static final RegistryObject<SoundEvent> NANITE_EQUIP = reg("nanite_equip");
    public static final RegistryObject<SoundEvent> NANITE_RETRACT = reg("nanite_retract");
    public static final RegistryObject<SoundEvent> NANO_WEAPON_DEPLOY = reg("nano_weapon_deploy");
    public static final RegistryObject<SoundEvent> THRUSTER_BOOST = reg("thruster_boost");
    public static final RegistryObject<SoundEvent> THRUSTER_HOVER = reg("thruster_hover");
    public static final RegistryObject<SoundEvent> SUPERHERO_LANDING = reg("superhero_landing");
    public static final RegistryObject<SoundEvent> SENTRY_EJECT = reg("sentry_eject");
    public static final RegistryObject<SoundEvent> ARMOR_DEFLECT = reg("armor_deflect");

    private static RegistryObject<SoundEvent> reg(String name) {
        return SOUNDS.register(name,
                () -> SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(StarkArmoryMod.MOD_ID, name)));
    }

    private ModSounds() {}
}
