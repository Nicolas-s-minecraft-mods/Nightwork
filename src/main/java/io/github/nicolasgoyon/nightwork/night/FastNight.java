package io.github.nicolasgoyon.nightwork.night;

import io.github.nicolasgoyon.nightwork.Nightwork;
import io.github.nicolasgoyon.nightwork.api.SleepTimeEvent;
import io.github.nicolasgoyon.nightwork.catchup.CatchUp;
import io.github.nicolasgoyon.nightwork.config.NightworkConfig;
import io.github.nicolasgoyon.nightwork.danger.NightDanger;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.clock.ClockTimeMarker;
import net.minecraft.world.clock.ClockTimeMarkers;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import net.neoforged.neoforge.common.NeoForge;
import org.jspecify.annotations.Nullable;

/**
 * One fast night: the clock of a level goes fast until the morning, and the game time stays normal. The missing ticks
 * are the advance of the clock less the ticks that the game runs.
 */
public final class FastNight {
    private static final int UPDATE_TICKS = 20;
    private static final double NANOS_PER_SECOND = 1.0e9;

    private final ServerLevel level;
    private final MinecraftServer server;
    private final Holder<WorldClock> clock;
    private final ClockTimeMarker morning;
    private final float initialRate;
    private final MissingTicks missing;
    private final CatchUp catchUp;
    private final SleepSpeed speed;
    private final NightDanger danger;
    private final double targetSeconds;

    private double elapsedSeconds;
    private long windowNanos = System.nanoTime();
    private long lastClock;
    private int ticks;
    private boolean sleepers;
    private boolean ended;
    private boolean isMorning;
    private boolean endPosted;

    private FastNight(ServerLevel level, Holder<WorldClock> clock, ClockTimeMarker morning) {
        this.level = level;
        this.server = level.getServer();
        this.clock = clock;
        this.morning = morning;
        ServerClockManager clocks = server.clockManager();
        this.initialRate = clocks.getRate(clock);
        this.missing = new MissingTicks(initialRate, NightworkConfig.CATCH_UP_FACTOR.get());
        this.catchUp = new CatchUp(server);
        this.speed = new SleepSpeed(server);
        this.danger = new NightDanger(level);
        this.lastClock = clocks.getTotalTicks(clock);
        this.targetSeconds = NightMath.targetSeconds(ticksToMorning(), NightworkConfig.NIGHT_SECONDS.get());
    }

    /** Starts a fast night, or gives null when the clock has no morning. */
    static @Nullable FastNight start(ServerLevel level, Holder<WorldClock> clock) {
        ClockTimeMarker morning = morningOf(level, clock);
        if (morning == null) {
            return null;
        }
        FastNight night = new FastNight(level, clock, morning);
        SavedClockRate.save(night.server, clock, night.initialRate);
        night.sleepers = true;
        night.updateSpeed();
        NeoForge.EVENT_BUS.post(new SleepTimeEvent.Start(level));
        Nightwork.LOGGER.debug("Fast night: {} clock ticks in {} s", night.ticksToMorning(), night.targetSeconds);
        return night;
    }

    private static @Nullable ClockTimeMarker morningOf(ServerLevel level, Holder<WorldClock> clock) {
        ClockTimeMarker[] found = new ClockTimeMarker[1];
        level.registryAccess().lookupOrThrow(Registries.TIMELINE).listElements()
                .forEach(timeline -> timeline.value().registerTimeMarkers((key, marker) -> {
                    if (key == ClockTimeMarkers.WAKE_UP_FROM_SLEEP && marker.clock().equals(clock)) {
                        found[0] = marker;
                    }
                }));
        return found[0];
    }

    /** The level where the players sleep. */
    public ServerLevel level() {
        return level;
    }

    /** True until the morning or until the players wake. */
    public boolean isRunning() {
        return !ended;
    }

    /** The clock ticks to the morning. */
    public long ticksToMorning() {
        long now = server.clockManager().getTotalTicks(clock);
        return morning.resolveTimeToMoveTo(now) - now;
    }

    /**
     * One tick of the level in which enough players sleep.
     *
     * @return true when the next tick would reach the morning: Minecraft then moves the clock and wakes the players
     */
    boolean sleepTick() {
        sleepers = true;
        if (!ended && ticksToMorning() <= Math.ceil(server.clockManager().getRate(clock)) + 1) {
            end(true);
        }
        return ended;
    }

    /**
     * The end of a server tick: gives the missing ticks.
     *
     * @return true when the fast night has no more work
     */
    boolean endTick() {
        long now = server.clockManager().getTotalTicks(clock);
        if (now > lastClock) {
            int count = missing.next(now - lastClock);
            if (count > 0) {
                catchUp.add(count);
                NeoForge.EVENT_BUS.post(new SleepTimeEvent.Advance(level, count));
            }
        }
        lastClock = now;
        if (!ended && !sleepers) {
            end(false);
        }
        sleepers = false;
        if (ended && !endPosted) {
            // After the last missing ticks: the jump of the clock to the morning is a part of them.
            endPosted = true;
            NeoForge.EVENT_BUS.post(new SleepTimeEvent.End(level, isMorning));
        }
        boolean done = catchUp.run(NightworkConfig.CATCH_UP_BUDGET_MS.get() * 1_000_000L);
        if (ended) {
            // From here, the clock has its initial rate: only the work that stays is necessary.
            return done;
        }
        danger.tick();
        if (++ticks % UPDATE_TICKS == 0) {
            addWindow();
            updateSpeed();
        }
        return false;
    }

    /** Stops the fast night now, and finishes its work. */
    void abort() {
        if (!ended) {
            end(false);
        }
        endTick();
        catchUp.run(Long.MAX_VALUE);
    }

    private void end(boolean morningReached) {
        ended = true;
        isMorning = morningReached;
        speed.stop();
        SavedClockRate.restore(server);
        Nightwork.LOGGER.debug("Fast night: end after {} s and {} game ticks, morning: {}", elapsedSeconds, ticks,
                isMorning);
    }

    private void updateSpeed() {
        speed.update(allPlayersSleep());
        double ticksPerSecond = NightMath.ticksPerSecond(server.tickRateManager().tickrate(),
                server.getAverageTickTimeNanos());
        server.clockManager().setRate(clock, NightMath.clockRate(ticksToMorning(), targetSeconds - elapsedSeconds,
                ticksPerSecond, initialRate));
    }

    /**
     * Adds the time of the last {@value #UPDATE_TICKS} ticks. A server that runs its ticks with no wait, for example with
     * {@code /tick sprint}, counts the normal time of the ticks.
     */
    private void addWindow() {
        long now = System.nanoTime();
        double normal = UPDATE_TICKS / (double) server.tickRateManager().tickrate();
        elapsedSeconds += Math.max(normal, (now - windowNanos) / NANOS_PER_SECOND);
        windowNanos = now;
    }

    private boolean allPlayersSleep() {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.isSpectator() && !player.isSleeping()) {
                return false;
            }
        }
        return true;
    }
}
