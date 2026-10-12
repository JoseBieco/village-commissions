package com.josebieco.vpmissions.core.model;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RankTest {
    @Test void rankForPoints() {
        assertEquals(Rank.NOVICE, Rank.forPoints(0));
        assertEquals(Rank.NOVICE, Rank.forPoints(9));
        assertEquals(Rank.APPRENTICE, Rank.forPoints(10));
        assertEquals(Rank.HERO, Rank.forPoints(599));
        assertEquals(Rank.LEGEND, Rank.forPoints(10_000));
    }

    @Test void minimumRankForTier() {
        assertEquals(Rank.NOVICE, Rank.minimumFor(Tier.COMMON));
        assertEquals(Rank.ADVENTURER, Rank.minimumFor(Tier.RARE));
        assertEquals(Rank.HERO, Rank.minimumFor(Tier.LEGENDARY));
    }

    @Test void nextAndIds() {
        assertEquals(Rank.APPRENTICE, Rank.NOVICE.next());
        assertNull(Rank.LEGEND.next());
        assertEquals(Rank.VETERAN, Rank.byId("veteran"));
        assertEquals(5, Rank.VETERAN.maxActive());
        assertEquals(Tier.EPIC, Rank.VETERAN.maxTier());
    }
}
