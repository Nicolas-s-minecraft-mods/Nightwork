package io.github.nicolasgoyon.nightwork.api;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * The events of a fast night, on the NeoForge event bus and on the server thread. They are for the systems with no
 * block, for example the simulation of a world.
 */
public abstract class SleepTimeEvent extends Event {
    private final ServerLevel level;

    protected SleepTimeEvent(ServerLevel level) {
        this.level = level;
    }

    /** The level where the players sleep. */
    public ServerLevel getLevel() {
        return level;
    }

    /** A fast night starts. */
    public static final class Start extends SleepTimeEvent {
        public Start(ServerLevel level) {
            super(level);
        }
    }

    /** The clock advanced by more ticks than the game ran. The event comes one time at most in each server tick. */
    public static final class Advance extends SleepTimeEvent {
        private final int missingTicks;

        public Advance(ServerLevel level, int missingTicks) {
            super(level);
            this.missingTicks = missingTicks;
        }

        /** The number of ticks that the game did not run (1 or more). */
        public int getMissingTicks() {
            return missingTicks;
        }
    }

    /** A fast night ends. */
    public static final class End extends SleepTimeEvent {
        private final boolean morning;

        public End(ServerLevel level, boolean morning) {
            super(level);
            this.morning = morning;
        }

        /** True in the morning. False when the fast night stops early, for example because a player wakes. */
        public boolean isMorning() {
            return morning;
        }
    }
}
