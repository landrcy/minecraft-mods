package com.airsteppers.registry;

import com.airsteppers.AirSteppersMod;
import com.airsteppers.logic.AirPlayerData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, AirSteppersMod.MOD_ID);

    public static final Supplier<AttachmentType<AirPlayerData>> AIR_DATA = ATTACHMENTS.register(
            "air_data",
            () -> AttachmentType.builder(AirPlayerData::new).build()
    );

    private ModAttachments() {
    }

    public static void register(IEventBus eventBus) {
        ATTACHMENTS.register(eventBus);
    }
}
