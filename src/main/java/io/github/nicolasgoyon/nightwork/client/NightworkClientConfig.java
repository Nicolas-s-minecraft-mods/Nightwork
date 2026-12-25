package io.github.nicolasgoyon.nightwork.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client configuration of Nightwork: file {@code nightwork-client.toml}. */
final class NightworkClientConfig {
    static final ModConfigSpec SPEC;
    static final ModConfigSpec.BooleanValue SHOW_MOON;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        SHOW_MOON = builder
                .comment("Shows the position of the moon and the time to the morning while the player is in bed.")
                .translation("nightwork.configuration.showMoon")
                .define("showMoon", true);
        SPEC = builder.build();
    }

    private NightworkClientConfig() {
    }
}
