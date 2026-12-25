package io.github.nicolasgoyon.nightwork.api;

import io.github.nicolasgoyon.nightwork.Nightwork;
import net.neoforged.neoforge.capabilities.BlockCapability;
import org.jspecify.annotations.Nullable;

/**
 * A block entity that calculates its own state after missing ticks. During a fast night, the clock advances by more
 * ticks than the game runs. A block entity with this capability gets the difference in place of the calls of its ticker.
 */
@FunctionalInterface
public interface SleepCatchUp {
    /** The capability of a block entity. Register it with {@code RegisterCapabilitiesEvent}. */
    BlockCapability<SleepCatchUp, @Nullable Void> CAPABILITY =
            BlockCapability.createVoid(Nightwork.id("sleep_catch_up"), SleepCatchUp.class);

    /**
     * Advances the block entity. The call comes on the server thread, one time at most in each server tick.
     *
     * @param missingTicks the number of ticks that the game did not run (1 or more)
     */
    void advance(int missingTicks);
}
