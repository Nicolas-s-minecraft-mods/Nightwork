package io.github.nicolasgoyon.nightwork.night;

/**
 * Counts the missing ticks of a fast night: the advance of the clock less the ticks that the game runs. The result is
 * a whole number, and the counter keeps the fraction for the next tick.
 */
public final class MissingTicks {
    private final float initialRate;
    private final double factor;
    private double fraction;

    /**
     * Makes a counter.
     *
     * @param initialRate the rate of the clock with no sleep
     * @param factor      the part of the missing ticks to give
     */
    public MissingTicks(float initialRate, double factor) {
        this.initialRate = initialRate;
        this.factor = factor;
    }

    /** The missing ticks of one game tick in which the clock advanced by a number of clock ticks. */
    public int next(long clockTicks) {
        fraction += Math.max(0.0, clockTicks / (double) initialRate - 1.0) * factor;
        int whole = (int) Math.min(Integer.MAX_VALUE, Math.floor(fraction));
        fraction -= whole;
        return whole;
    }
}
