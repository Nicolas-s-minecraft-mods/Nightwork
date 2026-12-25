package io.github.nicolasgoyon.nightwork.client;

/**
 * Measures the speed of the clock on the client: clock ticks for each real second. The measure uses windows of about
 * one second.
 */
final class ClockSpeed {
    private static final long WINDOW_NANOS = 1_000_000_000L;
    private static final double NANOS_PER_SECOND = 1.0e9;

    private boolean started;
    private long startNanos;
    private long startTicks;
    private double speed;

    /** Adds a sample, and gives the last measure (0 with no measure). */
    double sample(long nanos, long clockTicks) {
        if (!started || clockTicks < startTicks || nanos - startNanos > 2 * WINDOW_NANOS) {
            started = true;
            speed = 0.0;
        } else if (nanos - startNanos < WINDOW_NANOS) {
            return speed;
        } else {
            speed = (clockTicks - startTicks) * NANOS_PER_SECOND / (nanos - startNanos);
        }
        startNanos = nanos;
        startTicks = clockTicks;
        return speed;
    }
}
