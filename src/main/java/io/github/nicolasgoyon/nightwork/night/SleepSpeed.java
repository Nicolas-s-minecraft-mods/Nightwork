package io.github.nicolasgoyon.nightwork.night;

import io.github.nicolasgoyon.nightwork.Nightwork;
import io.github.nicolasgoyon.nightwork.NightworkTags;
import io.github.nicolasgoyon.nightwork.config.NightworkConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerTickRateManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * The speed of the game while all the players sleep: a higher tick rate, and a higher movement speed for the mobs of
 * the tag {@code nightwork:faster_movement}. The class changes only the normal tick rate: a rate of the command
 * {@code /tick} stays.
 */
final class SleepSpeed {
    private static final float NORMAL_TICK_RATE = 20.0F;
    private static final Identifier MODIFIER = Nightwork.id("sleep_movement");

    private final MinecraftServer server;
    private final List<LivingEntity> faster = new ArrayList<>();
    private float tickRate = NORMAL_TICK_RATE;

    SleepSpeed(MinecraftServer server) {
        this.server = server;
    }

    /** Applies the speed, or removes it when a player is awake. */
    void update(boolean allPlayersSleep) {
        if (!allPlayersSleep) {
            stop();
            return;
        }
        setTickRate(NightMath.sleepTickRate(NightworkConfig.SLEEP_TICK_RATE.get(), server.getAverageTickTimeNanos()));
        double bonus = NightworkConfig.MOVEMENT_FACTOR.get() - 1.0;
        if (bonus <= 0.0) {
            return;
        }
        AttributeModifier modifier = new AttributeModifier(MODIFIER, bonus,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof LivingEntity living && entity.is(NightworkTags.FASTER_MOVEMENT)) {
                    AttributeInstance movement = living.getAttribute(Attributes.MOVEMENT_SPEED);
                    if (movement != null && !movement.hasModifier(MODIFIER)) {
                        movement.addTransientModifier(modifier);
                        faster.add(living);
                    }
                }
            }
        }
    }

    /** Restores the normal speed. */
    void stop() {
        setTickRate(NORMAL_TICK_RATE);
        for (LivingEntity living : faster) {
            AttributeInstance movement = living.getAttribute(Attributes.MOVEMENT_SPEED);
            if (movement != null) {
                movement.removeModifier(MODIFIER);
            }
        }
        faster.clear();
    }

    private void setTickRate(float rate) {
        ServerTickRateManager manager = server.tickRateManager();
        if (manager.tickrate() == tickRate && rate != tickRate) {
            manager.setTickRate(rate);
            tickRate = rate;
        }
    }
}
