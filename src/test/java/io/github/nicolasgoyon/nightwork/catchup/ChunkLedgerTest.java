package io.github.nicolasgoyon.nightwork.catchup;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ChunkLedgerTest {
    @Test
    void aChunkGetsEachTickOneTime() {
        ChunkLedger ledger = new ChunkLedger();
        ledger.add(8);
        assertEquals(8, ledger.take(1L));
        assertEquals(0, ledger.take(1L));
        ledger.add(9);
        ledger.add(8);
        assertEquals(17, ledger.take(1L));
    }

    @Test
    void aNewChunkGetsOnlyTheLastTicks() {
        ChunkLedger ledger = new ChunkLedger();
        ledger.add(100);
        ledger.add(8);
        assertEquals(8, ledger.take(2L));
    }

    @Test
    void aRegisteredChunkKeepsItsTicksUntilItsTurn() {
        ChunkLedger ledger = new ChunkLedger();
        ledger.add(100);
        ledger.add(8);
        ledger.register(3L);
        ledger.add(9);
        assertEquals(17, ledger.take(3L));
    }
}
