package io.github.nicolasgoyon.nightwork.catchup;

import io.github.nicolasgoyon.nightwork.NightworkTags;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Gives the missing random ticks to the crops of a chunk. The selection of the positions is the same as in Minecraft:
 * {@code random_tick_speed} random positions in each section for each tick. Only the blocks of the tag
 * {@code nightwork:grows} get the random tick.
 *
 * <p>After a growth that adds or changes a block, the plant gets no missing ticks for {@value #PAUSE_TICKS} game ticks.
 * Thus an observer and its piston have the time to work before the next growth.
 */
final class CropCatchUp {
    /** The pause after a growth, in game ticks. */
    static final int PAUSE_TICKS = 20;
    private static final int SECTION_MASK = 15;

    private final ServerLevel level;
    /** The end of the pause of each column of blocks, in game time. */
    private final Long2LongOpenHashMap pauses = new Long2LongOpenHashMap();

    CropCatchUp(ServerLevel level) {
        this.level = level;
    }

    /** Gives the missing ticks to the plants of a chunk. */
    void run(LevelChunk chunk, int ticks) {
        long positions = (long) ticks * level.getGameRules().get(GameRules.RANDOM_TICK_SPEED);
        if (positions <= 0) {
            return;
        }
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        LevelChunkSection[] sections = chunk.getSections();
        for (int index = 0; index < sections.length; index++) {
            LevelChunkSection section = sections[index];
            if (!section.isRandomlyTickingBlocks()) {
                continue;
            }
            int minY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(index));
            for (long i = 0; i < positions; i++) {
                BlockPos pos = level.getBlockRandomPos(minX, minY, minZ, SECTION_MASK);
                BlockState state = section.getBlockState(pos.getX() & SECTION_MASK, pos.getY() & SECTION_MASK,
                        pos.getZ() & SECTION_MASK);
                if (state.isRandomlyTicking() && state.is(NightworkTags.GROWS)) {
                    grow(state, pos);
                }
            }
        }
    }

    private void grow(BlockState state, BlockPos pos) {
        long column = ChunkPos.pack(pos.getX(), pos.getZ());
        long now = level.getGameTime();
        if (pauses.get(column) > now) {
            return;
        }
        Block[] before = around(pos);
        state.randomTick(level, pos, level.getRandom());
        Block[] after = around(pos);
        for (int i = 0; i < before.length; i++) {
            if (before[i] != after[i]) {
                pauses.put(column, now + PAUSE_TICKS);
                return;
            }
        }
    }

    /** The block at a position and the 6 blocks around it. */
    private Block[] around(BlockPos pos) {
        Direction[] directions = Direction.values();
        Block[] blocks = new Block[directions.length + 1];
        blocks[directions.length] = level.getBlockState(pos).getBlock();
        for (int i = 0; i < directions.length; i++) {
            BlockPos next = pos.relative(directions[i]);
            // A position in a chunk that is not loaded does not change.
            blocks[i] = level.isLoaded(next) ? level.getBlockState(next).getBlock() : null;
        }
        return blocks;
    }
}
