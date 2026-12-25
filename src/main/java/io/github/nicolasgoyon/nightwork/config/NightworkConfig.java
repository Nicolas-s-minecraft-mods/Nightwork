package io.github.nicolasgoyon.nightwork.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server configuration of Nightwork: file {@code nightwork-server.toml}. */
public final class NightworkConfig {
    private static final String KEY_PREFIX = "nightwork.configuration.";

    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.IntValue NIGHT_SECONDS;
    public static final ModConfigSpec.IntValue SLEEP_TICK_RATE;
    public static final ModConfigSpec.DoubleValue MOVEMENT_FACTOR;
    public static final ModConfigSpec.DoubleValue CATCH_UP_FACTOR;
    public static final ModConfigSpec.IntValue CATCH_UP_BUDGET_MS;
    public static final ModConfigSpec.IntValue ATTACKERS_PER_PLAYER;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        NIGHT_SECONDS = builder
                .comment("Real time of a full night, in seconds. 0: the night jumps to the morning, as in Minecraft.")
                .translation(KEY_PREFIX + "nightSeconds")
                .defineInRange("nightSeconds", 40, 0, 600);
        SLEEP_TICK_RATE = builder
                .comment("Highest number of game ticks each second while all the players sleep. 20: no change.",
                        "A slow server uses a lower value.")
                .translation(KEY_PREFIX + "sleepTickRate")
                .defineInRange("sleepTickRate", 30, 20, 100);
        MOVEMENT_FACTOR = builder
                .comment("Movement speed of the villagers while all the players sleep. 1: no change.")
                .translation(KEY_PREFIX + "movementFactor")
                .defineInRange("movementFactor", 1.5, 1.0, 3.0);
        CATCH_UP_FACTOR = builder
                .comment("Part of the missing ticks that the furnaces, the crops and the animals get.",
                        "1: the same result as a full night.")
                .translation(KEY_PREFIX + "catchUpFactor")
                .defineInRange("catchUpFactor", 1.0, 0.0, 5.0);
        CATCH_UP_BUDGET_MS = builder
                .comment("Highest time for the missing ticks in one server tick, in milliseconds.")
                .translation(KEY_PREFIX + "catchUpBudgetMs")
                .defineInRange("catchUpBudgetMs", 5, 1, 50);
        ATTACKERS_PER_PLAYER = builder
                .comment("Highest number of monsters that attack one player who sleeps in a place that they can reach.",
                        "0: no attack.")
                .translation(KEY_PREFIX + "attackersPerPlayer")
                .defineInRange("attackersPerPlayer", 3, 0, 20);
        SPEC = builder.build();
    }

    private NightworkConfig() {
    }
}
