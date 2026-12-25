package io.github.nicolasgoyon.nightwork.gametest;

import com.mojang.authlib.GameProfile;
import io.github.nicolasgoyon.nightwork.config.NightworkConfig;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;

/** A player of a test, with a bed at night. The end of the test removes the player and restores the clock. */
final class Sleeper {
    static final long NIGHT = 13000L;

    final ServerPlayer player;
    private static final int DARK_TICKS = 100;
    private static final long LOAD_WAIT_NANOS = 5_000_000L;
    private static final int VIEW_CHUNKS = 5;
    private static final double CLEAN_RANGE = 200.0;

    private final GameTestHelper helper;
    private final BlockPos bed;
    private boolean started;

    private Sleeper(GameTestHelper helper, ServerPlayer player, BlockPos bed) {
        this.helper = helper;
        this.player = player;
        this.bed = bed;
    }

    /** Places a bed with its head at a position, and a survival player near it. The clock goes to the night. */
    static Sleeper create(GameTestHelper helper, BlockPos head) {
        ServerLevel level = helper.getLevel();
        Difficulty difficulty = level.getDifficulty();
        long clock = level.getOverworldClockTime();
        GameRules rules = level.getGameRules();
        boolean advance = rules.get(GameRules.ADVANCE_TIME);
        rules.set(GameRules.ADVANCE_TIME, true, level.getServer());
        NightworkConfig.ATTACKERS_PER_PLAYER.set(0);
        BlockPos bed = helper.absolutePos(head);
        var state = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.EAST);
        level.setBlockAndUpdate(bed.west(), state.setValue(BedBlock.PART, BedPart.FOOT));
        level.setBlockAndUpdate(bed, state.setValue(BedBlock.PART, BedPart.HEAD));
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(
                new GameProfile(UUID.randomUUID(), "sleeper"), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(),
                cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(bed.getX() + 0.5, bed.getY() + 0.6, bed.getZ() + 0.5);
        // With no client, nothing tells the level that the player moved: the chunks near the bed must tick.
        level.getChunkSource().move(player);
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        setClock(level, NIGHT);
        Sleeper sleeper = new Sleeper(helper, player, bed);
        helper.testInfo.addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo info) {
            }

            @Override
            public void testPassed(GameTestInfo info, GameTestRunner runner) {
                end();
            }

            @Override
            public void testFailed(GameTestInfo info, GameTestRunner runner) {
                end();
            }

            @Override
            public void testAddedForRerun(GameTestInfo info, GameTestInfo rerun, GameTestRunner runner) {
            }

            private void end() {
                level.getServer().getPlayerList().remove(player);
                level.getServer().setDifficulty(difficulty, true);
                level.getEntitiesOfClass(Monster.class, new AABB(bed).inflate(CLEAN_RANGE)).forEach(Monster::discard);
                setClock(level, clock);
                rules.set(GameRules.ADVANCE_TIME, advance, level.getServer());
                rules.set(GameRules.SPAWN_MOBS, false, level.getServer());
            }
        });
        return sleeper;
    }

    /** Allows the spawn of the monsters. The GameTest server does not allow it. */
    void allowMonsters() {
        ServerLevel level = helper.getLevel();
        level.getGameRules().set(GameRules.SPAWN_MOBS, true, level.getServer());
        NightworkConfig.ATTACKERS_PER_PLAYER.set(NightworkConfig.ATTACKERS_PER_PLAYER.getDefault());
    }

    /** Puts the player in the bed after some ticks: the level needs a tick to get dark. */
    void sleep() {
        helper.runAfterDelay(DARK_TICKS, this::startSleep);
    }

    /**
     * Puts the player in the bed when the chunks around the bed tick their entities. The chunks load on other threads, and
     * the GameTest server does not wait between two ticks. Thus this method waits a short real time in each tick.
     */
    void sleepWhenChunksTick(int distance, Runnable before) {
        PlayerList players = helper.getLevel().getServer().getPlayerList();
        players.setViewDistance(VIEW_CHUNKS);
        players.setSimulationDistance(VIEW_CHUNKS);
        helper.startSequence().thenIdle(DARK_TICKS).thenWaitUntil(() -> {
            ServerLevel level = helper.getLevel();
            boolean ready = true;
            for (int x = -distance; x <= distance; x += distance) {
                for (int z = -distance; z <= distance; z += distance) {
                    ready &= level.isPositionEntityTicking(bed.offset(x, 0, z));
                }
            }
            if (!ready) {
                LockSupport.parkNanos(LOAD_WAIT_NANOS);
            }
            helper.assertTrue(ready, "The chunks around the bed must tick");
        }).thenExecute(() -> {
            before.run();
            startSleep();
        });
    }

    /** True from the time when the player leaves the bed. */
    boolean isAwake() {
        return started && !player.isSleeping();
    }

    private void startSleep() {
        started = true;
        player.startSleepInBed(bed).ifLeft(problem -> helper.fail("The player cannot sleep: " + problem));
    }

    /** One tick of the player. A player with no client gets no tick from its connection. */
    void tick() {
        player.doTick();
    }

    static void setClock(ServerLevel level, long time) {
        level.dimensionType().defaultClock().ifPresent(clock -> level.clockManager().setTotalTicks(clock, time));
    }
}
