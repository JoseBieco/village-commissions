package com.josebieco.vpmissions.client.screen.journal;

import static org.junit.jupiter.api.Assertions.*;

import com.josebieco.vpmissions.core.model.Rank;
import java.time.ZoneOffset;
import java.util.Locale;
import org.junit.jupiter.api.Test;

class JournalLogicTest {
    @Test void remainingSplitsTicksIntoGameDaysAndHours() {
        assertEquals(new JournalLogic.Remaining(2, 5), JournalLogic.remaining(1000L + 2 * 24000 + 5 * 1000 + 999, 1000L));
        assertEquals(new JournalLogic.Remaining(0, 0), JournalLogic.remaining(1500L, 1000L));
        assertEquals(new JournalLogic.Remaining(1, 0), JournalLogic.remaining(24000L, 0L));
    }

    @Test void remainingNeverNegative() {
        assertEquals(new JournalLogic.Remaining(0, 0), JournalLogic.remaining(100L, 5000L));
        assertTrue(JournalLogic.remaining(100L, 5000L).lessThanADay());
        assertFalse(JournalLogic.remaining(24000L, 0L).lessThanADay());
    }

    @Test void gameDayIsOneBased() {
        assertEquals(1, JournalLogic.gameDay(0L));
        assertEquals(1, JournalLogic.gameDay(23999L));
        assertEquals(2, JournalLogic.gameDay(24000L));
        assertEquals(11, JournalLogic.gameDay(10 * 24000L + 5));
    }

    @Test void rankProgressIsFractionTowardsNextRank() {
        assertEquals(0.0F, JournalLogic.rankProgress(0), 1e-6);
        assertEquals(0.5F, JournalLogic.rankProgress(5), 1e-6);   // novice 0 → apprentice 10
        assertEquals(0.0F, JournalLogic.rankProgress(10), 1e-6);  // apprentice starts
        assertEquals(0.25F, JournalLogic.rankProgress(60), 1e-6); // adventurer 40 → veteran 120
        assertEquals(1.0F, JournalLogic.rankProgress(Rank.LEGEND.minPoints()), 1e-6);
        assertEquals(1.0F, JournalLogic.rankProgress(10_000), 1e-6);
        assertEquals(0.0F, JournalLogic.rankProgress(-3), 1e-6);
    }

    @Test void barPixelsFollowsTheXpBar() {
        assertEquals(0, JournalLogic.barPixels(0.0F, 182));
        assertEquals(91, JournalLogic.barPixels(0.5F, 182));
        assertEquals(182, JournalLogic.barPixels(1.0F, 182));
    }

    @Test void dateUsesTheClientLocale() {
        long millis = 1_791_965_400_000L; // 2026-10-14T08:10:00Z
        String en = JournalLogic.formatDate(millis, Locale.of("en", "US"), ZoneOffset.UTC);
        String pt = JournalLogic.formatDate(millis, Locale.of("pt", "BR"), ZoneOffset.UTC);
        assertTrue(en.contains("Oct") && en.contains("2026") && en.contains("8:10"), en);
        assertTrue(pt.contains("out") && pt.contains("2026") && pt.contains("08:10"), pt);
        assertFalse(en.contains("\u202f"), "narrow no-break spaces are replaced");
    }
}
