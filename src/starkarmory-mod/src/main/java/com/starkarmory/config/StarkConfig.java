package com.starkarmory.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class StarkConfig {
    public static final ForgeConfigSpec COMMON_SPEC;
    public static final ForgeConfigSpec CLIENT_SPEC;

    public static final ForgeConfigSpec.BooleanValue STRICT_FISK_NANITE_TIMER;
    public static final ForgeConfigSpec.IntValue NANITE_DURATION_TICKS;
    public static final ForgeConfigSpec.IntValue MAX_SENTRIES_PER_PLAYER;

    public static final ForgeConfigSpec.BooleanValue ENABLE_JARVIS_VISOR;
    public static final ForgeConfigSpec.DoubleValue VISOR_OPACITY;

    static {
        ForgeConfigSpec.Builder common = new ForgeConfigSpec.Builder();
        common.comment("Stark Armory — Fisk-Themed Iron Man Gameplay Settings").push("suits");
        STRICT_FISK_NANITE_TIMER = common
                .comment("If true, Mark 50 and Mark 85 Nanite Transformations drain over 300 seconds like strict FiskHeroes 2.4.0. If false (default), Nanites remain toggleable anytime.")
                .define("strictFiskNaniteTimer", false);
        NANITE_DURATION_TICKS = common
                .comment("Duration in ticks (6000 = 5 minutes) when strictFiskNaniteTimer is enabled.")
                .defineInRange("naniteDurationTicks", 6000, 600, 72000);
        MAX_SENTRIES_PER_PLAYER = common
                .comment("Maximum number of autonomous Mark 46 Sentries a player can deploy simultaneously.")
                .defineInRange("maxSentriesPerPlayer", 16, 1, 64);
        common.pop();
        COMMON_SPEC = common.build();

        ForgeConfigSpec.Builder client = new ForgeConfigSpec.Builder();
        client.comment("Stark Armory — JARVIS/FRIDAY HUD & Visor Settings").push("hud");
        ENABLE_JARVIS_VISOR = client
                .comment("Render the translucent JARVIS/FRIDAY visor overlay while your helmet faceplate is closed.")
                .define("enableJarvisVisor", true);
        VISOR_OPACITY = client
                .comment("Opacity multiplier for the JARVIS/FRIDAY visor overlay (0.0 to 1.0).")
                .defineInRange("visorOpacity", 0.85, 0.0, 1.0);
        client.pop();
        CLIENT_SPEC = client.build();
    }

    private StarkConfig() {}
}
