package io.github.nicolasgoyon.nightwork.danger;

import io.github.nicolasgoyon.nightwork.Nightwork;
import io.github.nicolasgoyon.nightwork.config.NightworkConfig;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.pathfinder.Path;
import net.neoforged.neoforge.event.EventHooks;
import org.jspecify.annotations.Nullable;

/**
 * The danger of the sleep: monsters come to a player who sleeps in a place that they can reach. A monster attacks only
 * when it has a path to the bed. Thus a closed house or a wall is a protection, and a bed in a plain is not.
 */
public final class NightDanger {
    /** The time between two examinations of the players, in game ticks. */
    private static final int INTERVAL_TICKS = 60;
    /** The distance of the monsters that can attack, in blocks. */
    private static final int RANGE = 40;
    /** The shortest distance between a new monster and a player, in blocks. This is the distance of Minecraft. */
    private static final int MIN_SPAWN_DISTANCE = 24;
    /** The number of positions that the mod examines for a new monster. */
    private static final int SPAWN_ATTEMPTS = 12;
    /** The vertical distance between the bed and the position of a new monster, in blocks. */
    private static final int SPAWN_HEIGHT = 12;
    /** The highest number of paths that the mod calculates for one player in one examination. */
    private static final int MAX_PATHS = 6;
    private static final int PATH_LENGTH = 80;
    private static final Identifier HUNT_RANGE = Nightwork.id("hunt_range");

    private final ServerLevel level;
    private int ticks;

    public NightDanger(ServerLevel level) {
        this.level = level;
    }

    /** One game tick of the fast night. */
    public void tick() {
        if (ticks++ % INTERVAL_TICKS != 0 || NightworkConfig.ATTACKERS_PER_PLAYER.get() == 0
                || level.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        for (ServerPlayer player : List.copyOf(level.players())) {
            if (player.isSleeping() && player.canBeSeenAsEnemy()) {
                sendMonster(level, player);
            }
        }
    }

    /**
     * Sends one monster to a player, if a monster can reach the player.
     *
     * @return the monster, or null
     */
    public static @Nullable Mob sendMonster(ServerLevel level, ServerPlayer player) {
        List<Monster> near = level.getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(RANGE),
                monster -> monster.isAlive() && !(monster instanceof NeutralMob));
        long attackers = near.stream().filter(monster -> monster.getTarget() == player).count();
        if (attackers >= NightworkConfig.ATTACKERS_PER_PLAYER.get()) {
            return null;
        }
        Optional<Monster> hunter = near.stream().filter(monster -> monster.getTarget() == null && !monster.isNoAi())
                .sorted(Comparator.comparingDouble(monster -> monster.distanceToSqr(player))).limit(MAX_PATHS)
                .filter(monster -> canReach(monster, player)).findFirst();
        if (hunter.isPresent()) {
            hunt(hunter.get(), player);
            return hunter.get();
        }
        return newMonster(level, player);
    }

    /** Makes a monster with the spawn rules of Minecraft, if it has a path to the player. */
    private static @Nullable Mob newMonster(ServerLevel level, ServerPlayer player) {
        if (!level.getGameRules().get(GameRules.SPAWN_MOBS) || !level.getGameRules().get(GameRules.SPAWN_MONSTERS)) {
            return null;
        }
        RandomSource random = level.getRandom();
        int paths = 0;
        for (int i = 0; i < SPAWN_ATTEMPTS && paths < MAX_PATHS; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = Mth.nextDouble(random, MIN_SPAWN_DISTANCE + 1.0, RANGE - 2.0);
            BlockPos start = BlockPos.containing(player.getX() + Math.cos(angle) * distance, player.getY(),
                    player.getZ() + Math.sin(angle) * distance);
            if (!level.isPositionEntityTicking(start)) {
                continue;
            }
            Mob mob = mobInColumn(level, start, random);
            if (mob == null) {
                continue;
            }
            paths++;
            if (canReach(mob, player)) {
                EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()),
                        EntitySpawnReason.NATURAL, null);
                level.addFreshEntityWithPassengers(mob);
                hunt(mob, player);
                return mob;
            }
            mob.discard();
        }
        return null;
    }

    /** A monster at the nearest valid position of a column, or null. The monster is not in the level. */
    private static @Nullable Mob mobInColumn(ServerLevel level, BlockPos start, RandomSource random) {
        for (int step = 0; step <= 2 * SPAWN_HEIGHT; step++) {
            // 0, 1, -1, 2, -2: the height of the bed first.
            BlockPos pos = start.above(step % 2 == 0 ? -step / 2 : (step + 1) / 2);
            if (level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()
                    || !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                    || level.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), MIN_SPAWN_DISTANCE, false) != null) {
                continue;
            }
            var spawns = EventHooks.getPotentialSpawns(level, MobCategory.MONSTER, pos,
                    level.getChunkSource().getGenerator().getMobsAt(level.getBiome(pos), level.structureManager(),
                            MobCategory.MONSTER, pos));
            Optional<MobSpawnSettings.SpawnerData> data = spawns.getRandom(random);
            if (data.isPresent()) {
                return mobAt(level, data.get().type(), pos, random);
            }
        }
        return null;
    }

    private static @Nullable Mob mobAt(ServerLevel level, EntityType<?> type, BlockPos pos, RandomSource random) {
        double x = pos.getX() + 0.5;
        double z = pos.getZ() + 0.5;
        if (!type.canSummon() || !SpawnPlacements.isSpawnPositionOk(type, level, pos)
                || !SpawnPlacements.checkSpawnRules(type, level, EntitySpawnReason.NATURAL, pos, random)
                || !level.noCollision(type.getSpawnAABB(x, pos.getY(), z))
                || !(type.create(level, EntitySpawnReason.NATURAL) instanceof Monster mob)
                || mob instanceof NeutralMob) {
            return null;
        }
        mob.snapTo(x, pos.getY(), z, random.nextFloat() * 360.0F, 0.0F);
        // The navigation calculates a path only for a mob on the ground.
        mob.setOnGround(true);
        return EventHooks.checkSpawnPosition(mob, level, EntitySpawnReason.NATURAL) ? mob : null;
    }

    private static boolean canReach(Mob mob, ServerPlayer player) {
        Path path = mob.getNavigation().createPath(player.blockPosition(), 1, PATH_LENGTH);
        return path != null && path.canReach();
    }

    private static void hunt(Mob mob, ServerPlayer player) {
        AttributeInstance range = mob.getAttribute(Attributes.FOLLOW_RANGE);
        if (range != null && range.getValue() < PATH_LENGTH) {
            range.addOrUpdateTransientModifier(new AttributeModifier(HUNT_RANGE, PATH_LENGTH - range.getValue(),
                    AttributeModifier.Operation.ADD_VALUE));
        }
        mob.setTarget(player);
    }
}
