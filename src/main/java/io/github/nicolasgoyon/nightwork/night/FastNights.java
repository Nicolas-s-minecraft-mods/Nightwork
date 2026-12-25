package io.github.nicolasgoyon.nightwork.night;

import io.github.nicolasgoyon.nightwork.config.NightworkConfig;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/** Starts and stops the fast night. There is one fast night at most at the same time on a server. */
public final class FastNights {
    private static @Nullable FastNight current;

    private FastNights() {
    }

    /**
     * Tells if Minecraft can end the night of a level now. The mixin of the level calls this method in each tick in
     * which enough players sleep for a sufficient time.
     *
     * @return false while the fast night runs, true when it reaches the morning or when there is no fast night
     */
    public static boolean canEndNight(ServerLevel level) {
        if (current != null) {
            return current.level() != level || current.sleepTick();
        }
        Optional<Holder<WorldClock>> clock = level.dimensionType().defaultClock();
        if (NightworkConfig.NIGHT_SECONDS.get() == 0 || clock.isEmpty()
                || !level.getGameRules().get(GameRules.ADVANCE_TIME) || !level.tickRateManager().runsNormally()) {
            return true;
        }
        current = FastNight.start(level, clock.get());
        return current == null;
    }

    /** The fast night of a level, or null. */
    public static @Nullable FastNight in(ServerLevel level) {
        return current != null && current.level() == level ? current : null;
    }

    /** Gives the missing ticks of the server tick, and stops the fast night when the players wake. */
    public static void onServerTick(ServerTickEvent.Post event) {
        if (current != null && current.endTick()) {
            current = null;
        }
    }

    /** Restores the rate of the clock after a crash. */
    public static void onServerStarted(ServerStartedEvent event) {
        current = null;
        SavedClockRate.restore(event.getServer());
    }

    /** Stops the fast night before the server saves the world. */
    public static void onServerStopping(ServerStoppingEvent event) {
        if (current != null) {
            current.abort();
            current = null;
        }
    }

    /** Keeps the players asleep until the end of the fast night, also when the sky is no longer dark. */
    public static void onContinueSleeping(CanContinueSleepingEvent event) {
        if (current != null && current.isRunning() && event.getEntity() instanceof Player player
                && player.level() == current.level()
                && event.getProblem() == Player.BedSleepingProblem.OTHER_PROBLEM) {
            event.setContinueSleeping(true);
        }
    }
}
