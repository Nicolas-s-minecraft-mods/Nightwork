package io.github.nicolasgoyon.nightwork.night;

/** The calculations of the speed of a fast night. */
public final class NightMath {
    /** The clock ticks from the first moment when a player can sleep (12,542) to the morning (24,000). */
    public static final int FULL_NIGHT_TICKS = 24000 - 12542;
    /** The part of the time of a tick that the server can use when the tick rate is higher than the normal rate. */
    private static final double MAX_LOAD = 0.8;
    private static final double NANOS_PER_SECOND = 1.0e9;
    private static final int NORMAL_TICK_RATE = 20;
    /** The shortest time that stays, in seconds. It limits the rate when the night takes more time than its target. */
    private static final double MIN_SECONDS = 1.0;

    private NightMath() {
    }

    /** The real time of a sleep, in seconds, for the clock ticks to the morning. */
    public static double targetSeconds(long ticksToMorning, int nightSeconds) {
        return (double) nightSeconds * ticksToMorning / FULL_NIGHT_TICKS;
    }

    /**
     * The rate of the clock: clock ticks for each game tick.
     *
     * @param ticksToMorning the clock ticks to the morning
     * @param secondsLeft    the real time that stays, in seconds
     * @param ticksPerSecond the game ticks that the server runs each second
     * @param initialRate    the rate of the clock with no sleep: the result is never lower
     */
    public static float clockRate(long ticksToMorning, double secondsLeft, double ticksPerSecond, float initialRate) {
        double rate = ticksToMorning / (Math.max(MIN_SECONDS, secondsLeft) * ticksPerSecond);
        return (float) Math.max(initialRate, rate);
    }

    /** The game ticks that a server runs each second, from its tick rate and the mean time of a tick. */
    public static double ticksPerSecond(double tickRate, long meanTickNanos) {
        return meanTickNanos <= 0L ? tickRate : Math.min(tickRate, NANOS_PER_SECOND / meanTickNanos);
    }

    /** The tick rate while all the players sleep: the highest rate that the server can run, 20 at least. */
    public static float sleepTickRate(int highest, long meanTickNanos) {
        double possible = meanTickNanos <= 0L ? highest : Math.floor(MAX_LOAD * NANOS_PER_SECOND / meanTickNanos);
        return (float) Math.max(NORMAL_TICK_RATE, Math.min(highest, possible));
    }
}
