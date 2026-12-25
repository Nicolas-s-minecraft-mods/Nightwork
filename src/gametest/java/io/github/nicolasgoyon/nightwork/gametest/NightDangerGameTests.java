package io.github.nicolasgoyon.nightwork.gametest;

import io.github.nicolasgoyon.nightwork.danger.NightDanger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;

/** In-game tests of the danger of the sleep. The GameTest world is a flat grass plain. */
public final class NightDangerGameTests {
    private static final int TIMEOUT = 10_000;
    /** The distance of the monsters, in blocks. */
    private static final int DISTANCE = 40;

    /** The position of the bed in the plain, far from the blocks of the other tests. */
    private static final BlockPos PLAIN = new BlockPos(3, 0, -80);

    private NightDangerGameTests() {
    }

    /** A player who sleeps in a plain gets an attack: a monster comes and wakes the player before the morning. */
    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "danger_plain")
    public static void aSleeperInAPlainGetsAnAttack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos plain = helper.absolutePos(PLAIN);
        // The level gives no height for a chunk that is not loaded.
        level.getChunk(plain);
        BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, plain);
        Sleeper sleeper = Sleeper.create(helper, helper.relativePos(ground));
        sleeper.allowMonsters();
        float health = sleeper.player.getMaxHealth();
        sleeper.sleepWhenChunksTick(DISTANCE, () -> { });
        helper.onEachTick(() -> {
            sleeper.tick();
            if (!sleeper.isAwake()) {
                return;
            }
            helper.assertTrue(level.getOverworldClockTime() < 24000, "A monster must wake the player in the night");
            helper.assertTrue(sleeper.player.getHealth() < health, "The monster must hurt the player");
            helper.succeed();
        });
    }

    /** No monster comes to a player who sleeps in a closed house. */
    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "danger_house")
    public static void aSleeperInAHouseIsSafe(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, -3, 6, 4, 3)) {
            boolean wall = pos.getX() == 0 || pos.getX() == 6 || pos.getZ() == -3 || pos.getZ() == 3
                    || pos.getY() == 0 || pos.getY() == 4;
            helper.setBlock(pos, wall ? Blocks.STONE_BRICKS : Blocks.AIR);
        }
        // The two halves with no update between them: a half with no other half disappears.
        BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
        BlockPos doorPos = helper.absolutePos(new BlockPos(0, 1, 1));
        level.setBlock(doorPos, door, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        level.setBlock(doorPos.above(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        Sleeper sleeper = Sleeper.create(helper, new BlockPos(3, 1, 0));
        sleeper.allowMonsters();
        sleeper.sleepWhenChunksTick(DISTANCE, () -> {
            for (int i = 0; i < 10; i++) {
                Mob mob = NightDanger.sendMonster(level, sleeper.player);
                helper.assertTrue(mob == null, "No monster must have a path to the bed: " + mob);
            }
        });
        helper.onEachTick(() -> {
            sleeper.tick();
            if (!sleeper.isAwake()) {
                return;
            }
            helper.assertTrue(level.getBlockState(doorPos).is(Blocks.OAK_DOOR), "The door must stay");
            helper.assertTrue(level.getOverworldClockTime() >= 24000, "The player must sleep until the morning: "
                    + level.getOverworldClockTime());
            helper.succeed();
        });
    }
}
