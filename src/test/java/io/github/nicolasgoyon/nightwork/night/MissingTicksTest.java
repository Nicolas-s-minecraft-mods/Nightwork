package io.github.nicolasgoyon.nightwork.night;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MissingTicksTest {
    @Test
    void theTickThatTheGameRunsIsNotMissing() {
        MissingTicks missing = new MissingTicks(1.0F, 1.0);
        assertEquals(0, missing.next(1));
        assertEquals(9, missing.next(10));
    }

    @Test
    void theFractionStaysForTheNextTick() {
        MissingTicks missing = new MissingTicks(1.0F, 0.5);
        assertEquals(1, missing.next(4));
        assertEquals(2, missing.next(4));
    }

    @Test
    void aSlowClockGivesTheTicksOfALongNight() {
        assertEquals(19, new MissingTicks(0.5F, 1.0).next(10));
    }
}
