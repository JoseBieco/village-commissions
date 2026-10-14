package com.josebieco.vpmissions.mc.net;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PayloadThrottleTest {
    private final UUID alice = UUID.randomUUID();
    private final UUID bob = UUID.randomUUID();

    @Test void secondPacketOfATypeWithinTheCooldownIsRefused() {
        PayloadThrottle t = new PayloadThrottle(4);
        assertTrue(t.allow(alice, String.class, 100));
        assertFalse(t.allow(alice, String.class, 100), "same tick");
        assertFalse(t.allow(alice, String.class, 103), "still cooling down");
        assertTrue(t.allow(alice, String.class, 104), "cooldown over");
    }

    @Test void typesAndPlayersAreIndependent() {
        PayloadThrottle t = new PayloadThrottle(4);
        assertTrue(t.allow(alice, String.class, 100));
        assertTrue(t.allow(alice, Integer.class, 100), "another payload type");
        assertTrue(t.allow(bob, String.class, 100), "another player");
    }

    @Test void refusedPacketsDoNotExtendTheCooldown() {
        PayloadThrottle t = new PayloadThrottle(4);
        assertTrue(t.allow(alice, String.class, 100));
        assertFalse(t.allow(alice, String.class, 102));
        assertTrue(t.allow(alice, String.class, 104));
    }

    @Test void keepLatestDefersTheLastThrottledRequestUntilTheCooldownEnds() {
        PayloadThrottle t = new PayloadThrottle(4);
        assertTrue(t.allowOrKeepLatest(alice, "page 0", 100));
        assertFalse(t.allowOrKeepLatest(alice, "page 1", 100), "same tick: kept for later");
        assertFalse(t.allowOrKeepLatest(alice, "page 2", 101), "replaces the older kept one");
        assertEquals(List.of(), t.takeDue(103), "not due during the cooldown");
        assertEquals(List.of(new PayloadThrottle.Due(alice, "page 2")), t.takeDue(104), "only the latest is handled");
        assertEquals(List.of(), t.takeDue(200), "handled once");
        assertFalse(t.allow(alice, String.class, 105), "the deferred one started a new cooldown");
    }

    @Test void keptRequestStaysBehindTheOneWaiting() {
        PayloadThrottle t = new PayloadThrottle(4);
        assertTrue(t.allowOrKeepLatest(alice, "a", 100));
        assertFalse(t.allowOrKeepLatest(alice, "b", 101));
        // the cooldown is over but "b" has not been handled yet: a newer one replaces it instead of jumping ahead
        assertFalse(t.allowOrKeepLatest(alice, "c", 104));
        assertEquals(List.of(new PayloadThrottle.Due(alice, "c")), t.takeDue(104));
    }

    @Test void forgetDropsKeptRequests() {
        PayloadThrottle t = new PayloadThrottle(4);
        assertTrue(t.allowOrKeepLatest(alice, "a", 100));
        assertFalse(t.allowOrKeepLatest(alice, "b", 100));
        t.forget(alice);
        assertEquals(List.of(), t.takeDue(200));
    }

    @Test void forgetAndATickCounterThatWentBackwards() {
        PayloadThrottle t = new PayloadThrottle(4);
        assertTrue(t.allow(alice, String.class, 100));
        t.forget(alice);
        assertTrue(t.allow(alice, String.class, 100), "forgotten on logout");
        assertTrue(t.allow(alice, String.class, 5), "a new server (tick count restarted) is not throttled");
    }
}
