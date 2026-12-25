package io.github.nicolasgoyon.nightwork.night;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class NightMathTest {
    @Test
    void aPartOfTheNightTakesTheSamePartOfTheTime() {
        assertEquals(40.0, NightMath.targetSeconds(NightMath.FULL_NIGHT_TICKS, 40), 1.0e-6);
        assertEquals(20.0, NightMath.targetSeconds(NightMath.FULL_NIGHT_TICKS / 2, 40), 1.0e-6);
    }

    @Test
    void aSlowServerGetsAFasterClock() {
        assertEquals(10.0F, NightMath.clockRate(12000, 40.0, 30.0, 1.0F), 1.0e-4F);
        assertEquals(30.0F, NightMath.clockRate(12000, 40.0, 10.0, 1.0F), 1.0e-4F);
    }

    @Test
    void theClockIsNeverSlowerThanWithNoSleep() {
        assertEquals(2.0F, NightMath.clockRate(10, 40.0, 20.0, 2.0F), 1.0e-4F);
    }

    @Test
    void aLateNightKeepsAFiniteRate() {
        assertEquals(15.0F, NightMath.clockRate(300, -5.0, 20.0, 1.0F), 1.0e-4F);
    }

    @Test
    void theTickRateFollowsTheLoadOfTheServer() {
        assertEquals(30.0F, NightMath.sleepTickRate(30, 5_000_000L));
        assertEquals(27.0F, NightMath.sleepTickRate(30, 29_000_000L));
        assertEquals(20.0F, NightMath.sleepTickRate(30, 60_000_000L));
    }

    @Test
    void theServerRunsFewerTicksWhenATickIsSlow() {
        assertEquals(20.0, NightMath.ticksPerSecond(20.0, 10_000_000L), 1.0e-6);
        assertEquals(10.0, NightMath.ticksPerSecond(20.0, 100_000_000L), 1.0e-6);
    }
}
