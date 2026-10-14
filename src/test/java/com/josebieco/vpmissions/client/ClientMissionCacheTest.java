package com.josebieco.vpmissions.client;

import static org.junit.jupiter.api.Assertions.*;

import com.josebieco.vpmissions.mc.net.payloads.HistoryFilter;
import com.josebieco.vpmissions.mc.net.payloads.HistoryPage;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ClientMissionCacheTest {
    @Test void clearHistoryDropsAPageLeftFromEarlierRequests() {
        ClientMissionCache cache = new ClientMissionCache();
        cache.apply(HistoryPage.of(HistoryFilter.COMPLETED, "", 0, 0, List.of()));
        assertTrue(cache.history().isPresent());
        AtomicInteger changes = new AtomicInteger();
        cache.onChange(changes::incrementAndGet);

        cache.clearHistory();
        assertTrue(cache.history().isEmpty(), "an old page can't be adopted after a new request");
        assertEquals(0, changes.get(), "clearing is silent");

        HistoryPage answer = HistoryPage.of(HistoryFilter.COMPLETED, "", 0, 0, List.of());
        cache.apply(answer);
        assertSame(answer, cache.history().orElseThrow());
    }
}
