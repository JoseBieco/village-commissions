package com.josebieco.vpmissions.core.template;

import static org.junit.jupiter.api.Assertions.*;

import com.josebieco.vpmissions.core.model.*;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TemplateIndexTest {
    private static MissionTemplate t(String id, Tier tier, Set<OfferSource> src, Set<String> prof) {
        return new MissionTemplate(id, ObjectiveKind.MINE_BLOCK, "minecraft:stone", new IntRange(1, 2), tier, src, prof,
                Rank.NOVICE, 10, null, null, "vpmissions:rewards/" + tier.id());
    }

    private final MissionTemplate boardCommon = t("b", Tier.COMMON, Set.of(OfferSource.BOARD), Set.of());
    private final MissionTemplate smithCommon = t("s", Tier.COMMON, Set.of(OfferSource.VILLAGER), Set.of("minecraft:armorer"));
    private final MissionTemplate bothCommon = t("a", Tier.COMMON, Set.of(OfferSource.BOARD, OfferSource.VILLAGER), Set.of("minecraft:farmer"));
    private final MissionTemplate boardRare = t("r", Tier.RARE, Set.of(OfferSource.BOARD), Set.of());
    private final TemplateIndex idx = TemplateIndex.of(List.of(boardCommon, smithCommon, bothCommon, boardRare));

    @Test void eligibleFiltersBySourceAndProfession() {
        assertEquals(List.of(bothCommon, boardCommon), idx.eligible(Tier.COMMON, OfferSource.BOARD, null));
        assertEquals(List.of(smithCommon), idx.eligible(Tier.COMMON, OfferSource.VILLAGER, "minecraft:armorer"));
        assertEquals(List.of(bothCommon), idx.eligible(Tier.COMMON, OfferSource.VILLAGER, "minecraft:farmer"));
        assertTrue(idx.eligible(Tier.COMMON, OfferSource.VILLAGER, "minecraft:cleric").isEmpty());
        assertTrue(idx.eligible(Tier.COMMON, OfferSource.VILLAGER, null).isEmpty());
        assertEquals(List.of(boardRare), idx.eligible(Tier.RARE, OfferSource.BOARD, "minecraft:armorer"));
        assertTrue(idx.eligible(Tier.EPIC, OfferSource.BOARD, null).isEmpty());
    }

    @Test void getAndSize() {
        assertEquals(4, idx.size());
        assertSame(boardRare, idx.get("r").orElseThrow());
        assertTrue(idx.get("nope").isEmpty());
    }

    @Test void allIsSortedById() {
        assertEquals(List.of(bothCommon, boardCommon, boardRare, smithCommon), idx.all());
    }

    @Test void withoutDropsMatchingTemplatesOnly() {
        TemplateIndex rest = idx.without(x -> x.tier() == Tier.RARE);
        assertEquals(List.of(bothCommon, boardCommon, smithCommon), rest.all());
        assertTrue(rest.get("r").isEmpty());
        assertEquals(4, idx.size());
    }
}
