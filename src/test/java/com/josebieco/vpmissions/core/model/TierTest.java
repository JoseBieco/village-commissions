package com.josebieco.vpmissions.core.model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Test;

class TierTest {
    @Test void tierValues() {
        assertEquals(20, Tier.EPIC.rankPoints());
        assertEquals(new IntRange(400, 700), Tier.RARE.defaultXp());
        assertEquals(100, Arrays.stream(Tier.values()).mapToInt(Tier::offerWeight).sum());
    }

    @Test void lowerAndIds() {
        assertNull(Tier.COMMON.lower());
        assertEquals(Tier.RARE, Tier.EPIC.lower());
        assertEquals("legendary", Tier.LEGENDARY.id());
        assertEquals(Tier.UNCOMMON, Tier.byId("uncommon"));
    }

    @Test void collectIsOnlyNonCumulative() {
        assertFalse(ObjectiveKind.COLLECT_ITEM.cumulative());
        assertTrue(ObjectiveKind.MINE_BLOCK.cumulative());
        assertEquals(ObjectiveKind.MINE_BLOCK, ObjectiveKind.byId("vpmissions:mine_block"));
        assertEquals(ObjectiveKind.MINE_BLOCK, ObjectiveKind.byId("mine_block"));
        assertEquals("collect_item", ObjectiveKind.COLLECT_ITEM.id());
    }

    @Test void intRange() {
        assertThrows(IllegalArgumentException.class, () -> new IntRange(5, 4));
        IntRange r = new IntRange(3, 5);
        RandomGenerator rng = RandomGenerator.getDefault();
        for (int i = 0; i < 100; i++) {
            int v = r.roll(rng);
            assertTrue(v >= 3 && v <= 5);
        }
        assertEquals(7, new IntRange(7, 7).roll(rng));
    }

    @Test void statusClosed() {
        assertFalse(MissionStatus.ACTIVE.isClosed());
        assertFalse(MissionStatus.READY_TO_TURN_IN.isClosed());
        assertTrue(MissionStatus.COMPLETED.isClosed());
        assertTrue(MissionStatus.CANCELLED.isClosed());
        assertTrue(MissionStatus.EXPIRED.isClosed());
    }
}
