package io.github.nicolasgoyon.nightwork.gametest;

import io.github.nicolasgoyon.nightwork.mixin.FurnaceAccessor;
import io.github.nicolasgoyon.nightwork.night.FastNights;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.properties.RedstoneSide;
import net.minecraft.world.level.gamerules.GameRules;

/** In-game tests of the fast night. Each test changes the clock of the level, so each test has its own batch. */
public final class FastNightGameTests {
    private static final int TIMEOUT = 10_000;
    /** The items that a furnace cooks from 13,100 to 24,000: 10,900 ticks, 200 ticks for each item. */
    private static final int COOKED = 54;
    private static final int RESULT_SLOT = 2;

    private FastNightGameTests() {
    }

    /** A night passes in few game ticks. The furnaces cook as in a full night, and all the speeds go back to normal. */
    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "night_furnaces")
    public static void furnacesCookAFullNight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Sleeper sleeper = Sleeper.create(helper, new BlockPos(3, 1, 0));
        // A furnace with its items, and a furnace that gets its items and its fuel from hoppers.
        BaseContainerBlockEntity full = place(helper, new BlockPos(0, 1, 4), Items.RAW_IRON, 64);
        full.setItem(1, new ItemStack(Items.COAL, 8));
        BlockPos fedPos = new BlockPos(4, 2, 4);
        helper.setBlock(fedPos, Blocks.FURNACE);
        helper.setBlock(fedPos.above(), Blocks.HOPPER);
        BaseContainerBlockEntity input = container(helper, fedPos.above());
        input.setItem(0, new ItemStack(Items.RAW_IRON, 64));
        input.setItem(1, new ItemStack(Items.RAW_IRON, 64));
        helper.setBlock(fedPos.below(), Blocks.HOPPER);
        BaseContainerBlockEntity output = container(helper, fedPos.below());
        container(helper, fedPos).setItem(1, new ItemStack(Items.COAL, 8));

        sleeper.sleep();
        long start = level.getGameTime();
        boolean[] seen = new boolean[1];
        helper.onEachTick(() -> {
            sleeper.tick();
            seen[0] |= FastNights.in(level) != null;
            if (!sleeper.isAwake()) {
                return;
            }
            if (FastNights.in(level) != null) {
                return;
            }
            long gameTicks = level.getGameTime() - start;
            helper.assertTrue(seen[0], "The fast night must run");
            helper.assertTrue(level.getOverworldClockTime() >= 24000, "The clock must be in the morning: "
                    + level.getOverworldClockTime());
            helper.assertTrue(gameTicks > 400 && gameTicks < 1600, "The night must take few game ticks: " + gameTicks);
            helper.assertTrue(level.tickRateManager().tickrate() == 20.0F, "The tick rate must be normal");
            level.dimensionType().defaultClock().ifPresent(clock -> helper.assertTrue(
                    level.getServer().clockManager().getRate(clock) == 1.0F, "The rate of the clock must be normal"));
            int cooked = full.getItem(RESULT_SLOT).getCount();
            helper.assertTrue(Math.abs(cooked - COOKED) <= 1, "The furnace must cook a full night: " + cooked);
            int fed = container(helper, fedPos).getItem(RESULT_SLOT).getCount();
            for (int i = 0; i < output.getContainerSize(); i++) {
                fed += output.getItem(i).getCount();
            }
            helper.assertTrue(Math.abs(fed - COOKED) <= 2, "The furnace with hoppers must cook a full night: " + fed);
            helper.succeed();
        });
    }

    /** A lit furnace with nothing to cook does not get the missing ticks: its fuel stays for the next item. */
    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "night_waiting_furnace")
    public static void aFurnaceThatWaitsKeepsItsFuel(GameTestHelper helper) {
        Sleeper sleeper = Sleeper.create(helper, new BlockPos(3, 1, 0));
        BlockPos pos = new BlockPos(0, 1, 4);
        BaseContainerBlockEntity furnace = place(helper, pos, Items.RAW_IRON, 1);
        furnace.setItem(1, new ItemStack(Items.COAL_BLOCK, 1));
        sleeper.sleep();
        helper.onEachTick(() -> {
            sleeper.tick();
            if (!sleeper.isAwake()) {
                return;
            }
            helper.assertTrue(furnace.getItem(RESULT_SLOT).getCount() == 1, "The furnace must cook its item");
            // A block of coal burns 16,000 ticks. The furnace must still burn after the ticks that the game ran.
            furnace.setItem(0, new ItemStack(Items.RAW_IRON, 64));
            int burn = ((FurnaceAccessor) furnace)
                    .nightwork$getLitTimeRemaining();
            helper.assertTrue(burn > 14000, "The fuel must not burn for nothing: " + burn);
            helper.succeed();
        });
    }

    /** The wheat grows during a night. The mean growth is near the growth of a full night. */
    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "night_crops")
    public static void cropsGrowDuringTheNight(GameTestHelper helper) {
        Sleeper sleeper = Sleeper.create(helper, new BlockPos(3, 1, 0));
        int size = 15;
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                helper.setBlock(new BlockPos(x, 1, 5 + z),
                        Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));
                helper.setBlock(new BlockPos(x, 2, 5 + z), Blocks.WHEAT);
            }
        }
        sleeper.sleepWhenChunksTick(2 * size, () -> { });
        helper.onEachTick(() -> {
            sleeper.tick();
            if (!sleeper.isAwake()) {
                return;
            }
            double sum = 0.0;
            for (int x = 0; x < size; x++) {
                for (int z = 0; z < size; z++) {
                    var state = helper.getBlockState(new BlockPos(x, 2, 5 + z));
                    sum += state.getBlock() instanceof CropBlock crop ? crop.getAge(state) : 0;
                }
            }
            double mean = sum / (size * size);
            helper.assertTrue(mean > 0.7 && mean < 1.9, "The mean age must be near 1.2: " + mean);
            helper.succeed();
        });
    }

    /** A sugar cane farm with an observer and a piston harvests each growth, also with a very fast growth. */
    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "night_cane_farm")
    public static void theObserverSeesEachGrowth(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GameRules rules = level.getGameRules();
        int speed = rules.get(GameRules.RANDOM_TICK_SPEED);
        Sleeper sleeper = Sleeper.create(helper, new BlockPos(3, 1, 0));
        BlockPos cane = new BlockPos(2, 2, 5);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            helper.setBlock(cane.below().relative(side), Blocks.STONE);
        }
        helper.setBlock(cane.below(2), Blocks.STONE);
        helper.setBlock(cane.below(), Blocks.SAND);
        helper.setBlock(cane.below().west(), Blocks.WATER);
        helper.setBlock(cane.below().west(2), Blocks.STONE);
        helper.setBlock(cane.below().west().north(), Blocks.STONE);
        helper.setBlock(cane.below().west().south(), Blocks.STONE);
        helper.setBlock(cane, Blocks.SUGAR_CANE.defaultBlockState().setValue(SugarCaneBlock.AGE, 15));
        // The observer looks at the third block, and gives its signal to the piston at the second block.
        helper.setBlock(cane.above(2).east(), Blocks.OBSERVER.defaultBlockState()
                .setValue(ObserverBlock.FACING, Direction.WEST));
        helper.setBlock(cane.above(2).east(2), Blocks.STONE);
        helper.setBlock(cane.east(2), Blocks.STONE);
        helper.setBlock(cane.above().east(2), Blocks.REDSTONE_WIRE.defaultBlockState()
                .setValue(RedStoneWireBlock.NORTH, RedstoneSide.SIDE)
                .setValue(RedStoneWireBlock.SOUTH, RedstoneSide.SIDE)
                .setValue(RedStoneWireBlock.EAST, RedstoneSide.SIDE)
                .setValue(RedStoneWireBlock.WEST, RedstoneSide.SIDE));
        helper.setBlock(cane.above().east(), Blocks.PISTON.defaultBlockState()
                .setValue(PistonBaseBlock.FACING, Direction.WEST));
        rules.set(GameRules.RANDOM_TICK_SPEED, 60, level.getServer());
        sleeper.sleep();
        int[] state = new int[3];
        helper.onEachTick(() -> {
            sleeper.tick();
            boolean tall = helper.getBlockState(cane.above(2)).is(Blocks.SUGAR_CANE);
            state[0] = tall ? state[0] + 1 : 0;
            state[1] = Math.max(state[1], state[0]);
            state[2] += state[0] == 1 ? 1 : 0;
            if (!sleeper.isAwake()) {
                return;
            }
            rules.set(GameRules.RANDOM_TICK_SPEED, speed, level.getServer());
            helper.assertTrue(state[2] >= 3, "The cane must grow to its full height some times: " + state[2]);
            helper.assertTrue(state[1] <= 10, "The piston must cut each full cane. Longest wait: " + state[1]);
            helper.succeed();
        });
    }

    /** Damage wakes the player: the fast night stops, and the clock keeps its position and its normal rate. */
    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "night_damage")
    public static void damageStopsTheFastNight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Sleeper sleeper = Sleeper.create(helper, new BlockPos(3, 1, 0));
        sleeper.sleep();
        boolean[] hurt = new boolean[1];
        helper.onEachTick(() -> {
            sleeper.tick();
            if (!hurt[0]) {
                if (level.getOverworldClockTime() > 16000) {
                    sleeper.player.hurtServer(level, level.damageSources().generic(), 1.0F);
                    hurt[0] = !sleeper.player.isSleeping();
                }
                return;
            }
            if (FastNights.in(level) != null) {
                return;
            }
            helper.assertTrue(level.getOverworldClockTime() < 17000, "The clock must stay in the night: "
                    + level.getOverworldClockTime());
            helper.assertTrue(level.tickRateManager().tickrate() == 20.0F, "The tick rate must be normal");
            level.dimensionType().defaultClock().ifPresent(clock -> helper.assertTrue(
                    level.getServer().clockManager().getRate(clock) == 1.0F, "The rate of the clock must be normal"));
            helper.succeed();
        });
    }

    private static BaseContainerBlockEntity place(GameTestHelper helper, BlockPos pos,
            Item item, int count) {
        helper.setBlock(pos, Blocks.FURNACE);
        BaseContainerBlockEntity furnace = container(helper, pos);
        furnace.setItem(0, new ItemStack(item, count));
        return furnace;
    }

    private static BaseContainerBlockEntity container(GameTestHelper helper, BlockPos pos) {
        return (BaseContainerBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }
}
