package io.github.nicolasgoyon.nightwork.catchup;

import io.github.nicolasgoyon.nightwork.NightworkTags;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;

/**
 * Gives the missing ticks to the age of the animals: the growth of a baby and the time before the next birth. The work
 * runs one time for each {@value #STEP_TICKS} missing ticks.
 */
final class AnimalCatchUp {
    private static final int STEP_TICKS = 200;

    private final ServerLevel level;
    private int waiting;

    AnimalCatchUp(ServerLevel level) {
        this.level = level;
    }

    void add(int ticks) {
        waiting += ticks;
    }

    void run() {
        if (waiting < STEP_TICKS) {
            return;
        }
        int ticks = waiting;
        waiting = 0;
        List<AgeableMob> mobs = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof AgeableMob mob && mob.getAge() != 0 && !mob.isAgeLocked()
                    && entity.is(NightworkTags.AGES) && level.isPositionEntityTicking(entity.blockPosition())) {
                mobs.add(mob);
            }
        }
        for (AgeableMob mob : mobs) {
            int age = mob.getAge();
            mob.setAge(age < 0 ? Math.min(0, age + ticks) : Math.max(0, age - ticks));
        }
    }
}
