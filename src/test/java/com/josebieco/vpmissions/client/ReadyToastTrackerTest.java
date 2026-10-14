package com.josebieco.vpmissions.client;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReadyToastTrackerTest {
    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();

    @Test void firstReadyToastsThenFlipsBackAndForthStaySilent() {
        ReadyToastTracker t = new ReadyToastTracker();
        assertTrue(t.firstReady(a), "first READY toasts");
        // collect mission: READY -> ACTIVE (items dropped) -> READY (picked up again), still active
        t.retainActive(List.of(a));
        assertFalse(t.firstReady(a), "READY again for the same active mission is silent");
        assertTrue(t.firstReady(b), "another mission toasts");
    }

    @Test void forgetsMissionsThatLeftTheCache() {
        ReadyToastTracker t = new ReadyToastTracker();
        assertTrue(t.firstReady(a));
        t.retainActive(List.of(b)); // a turned in / cancelled / expired
        assertTrue(t.firstReady(a), "an id seen again after leaving the cache toasts again");
    }

    @Test void clearResetsEverything() {
        ReadyToastTracker t = new ReadyToastTracker();
        assertTrue(t.firstReady(a));
        t.clear();
        assertTrue(t.firstReady(a));
    }
}
