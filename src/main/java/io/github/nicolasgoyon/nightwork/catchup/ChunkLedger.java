package io.github.nicolasgoyon.nightwork.catchup;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;

/**
 * The missing ticks that each chunk of a level still has to get. A chunk that the ledger does not know gets only the
 * ticks of the last addition: it did not tick before.
 */
final class ChunkLedger {
    private final Long2LongOpenHashMap served = new Long2LongOpenHashMap();
    private long total;
    private long last;

    /** Adds missing ticks for all the chunks. */
    void add(int ticks) {
        last = total;
        total += ticks;
    }

    /** Makes a chunk known. From here, it keeps its missing ticks until the next call of {@link #take}. */
    void register(long chunk) {
        served.putIfAbsent(chunk, last);
    }

    /** Gives the missing ticks of a chunk, and sets them to 0. */
    int take(long chunk) {
        long before = served.containsKey(chunk) ? served.get(chunk) : last;
        served.put(chunk, total);
        return (int) Math.min(Integer.MAX_VALUE, total - before);
    }
}
