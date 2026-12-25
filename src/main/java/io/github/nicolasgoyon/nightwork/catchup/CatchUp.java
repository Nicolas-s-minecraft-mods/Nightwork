package io.github.nicolasgoyon.nightwork.catchup;

import io.github.nicolasgoyon.nightwork.mixin.ChunkMapAccessor;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Gives the missing ticks of a fast night to the block entities, the crops and the animals of the chunks that tick. A
 * time budget limits the work of one server tick. The chunks that stay keep their missing ticks for the next server
 * ticks.
 */
public final class CatchUp {
    private record Work(LevelData data, LevelChunk chunk) {
    }

    /** The state of one level. */
    private record LevelData(ServerLevel level, ChunkLedger ledger, CropCatchUp crops, AnimalCatchUp animals) {
        private LevelData(ServerLevel level) {
            this(level, new ChunkLedger(), new CropCatchUp(level), new AnimalCatchUp(level));
        }
    }

    private final Map<ServerLevel, LevelData> levels = new HashMap<>();
    private final Deque<Work> queue = new ArrayDeque<>();
    /** True when the ledgers have missing ticks that came after the last fill of the queue. */
    private boolean added;

    public CatchUp(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            levels.put(level, new LevelData(level));
        }
    }

    /** Adds missing ticks for all the chunks that tick. */
    public void add(int ticks) {
        added = true;
        for (LevelData data : levels.values()) {
            data.ledger().add(ticks);
            data.animals().add(ticks);
        }
    }

    /** Puts all the chunks that tick in the queue. */
    private void fillQueue() {
        for (LevelData data : levels.values()) {
            ChunkMapAccessor chunks = (ChunkMapAccessor) data.level().getChunkSource().chunkMap;
            for (ChunkHolder holder : chunks.nightwork$getVisibleChunkMap().values()) {
                LevelChunk chunk = holder.getTickingChunk();
                if (chunk != null) {
                    data.ledger().register(chunk.getPos().pack());
                    queue.add(new Work(data, chunk));
                }
            }
        }
    }

    /**
     * Does the work, until the end of the budget.
     *
     * @param budgetNanos the time budget, in nanoseconds
     * @return true when no work stays
     */
    public boolean run(long budgetNanos) {
        long start = System.nanoTime();
        while (true) {
            if (queue.isEmpty() && added) {
                added = false;
                fillQueue();
            }
            if (queue.isEmpty()) {
                break;
            }
            Work work = queue.poll();
            LevelChunk chunk = work.chunk();
            if (chunk.getFullStatus().isOrAfter(FullChunkStatus.BLOCK_TICKING)) {
                int ticks = work.data().ledger().take(chunk.getPos().pack());
                if (ticks > 0) {
                    BlockEntityCatchUp.run(work.data().level(), chunk, ticks);
                    // Minecraft gives the random ticks only to the chunks that tick their entities.
                    if (chunk.getFullStatus().isOrAfter(FullChunkStatus.ENTITY_TICKING)) {
                        work.data().crops().run(chunk, ticks);
                    }
                }
            }
            if (System.nanoTime() - start >= budgetNanos) {
                break;
            }
        }
        for (LevelData data : levels.values()) {
            data.animals().run();
        }
        return queue.isEmpty() && !added;
    }
}
