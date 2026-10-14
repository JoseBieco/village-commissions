package com.josebieco.vpmissions.client.screen.journal;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class SearchDebounceTest {
    @Test void firesSixTicksAfterTheLastChange() {
        SearchDebounce d = new SearchDebounce();
        d.changed("ir");
        for (int i = 0; i < 3; i++) assertEquals(Optional.empty(), d.tick());
        d.changed("iron");
        for (int i = 0; i < SearchDebounce.DELAY_TICKS - 1; i++) assertEquals(Optional.empty(), d.tick());
        assertEquals(Optional.of("iron"), d.tick());
        assertEquals(Optional.empty(), d.tick(), "fires once");
    }

    @Test void delayIs300Milliseconds() {
        assertEquals(300, SearchDebounce.DELAY_TICKS * 50);
    }

    @Test void idleNeverFires() {
        SearchDebounce d = new SearchDebounce();
        for (int i = 0; i < 20; i++) assertEquals(Optional.empty(), d.tick());
    }

    @Test void cancelDropsThePendingSearch() {
        SearchDebounce d = new SearchDebounce();
        d.changed("x");
        d.cancel();
        for (int i = 0; i < 20; i++) assertEquals(Optional.empty(), d.tick());
    }
}
