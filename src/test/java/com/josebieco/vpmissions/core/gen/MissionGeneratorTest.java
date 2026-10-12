package com.josebieco.vpmissions.core.gen;

import static org.junit.jupiter.api.Assertions.*;

import com.josebieco.vpmissions.core.model.*;
import com.josebieco.vpmissions.core.template.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class MissionGeneratorTest {
    private static MissionTemplate t(String id, Tier tier, Set<OfferSource> src, IntRange xp, IntRange days) {
        return new MissionTemplate(id, ObjectiveKind.MINE_BLOCK, "minecraft:stone", new IntRange(3, 9), tier, src,
                Set.of("minecraft:farmer"), Rank.minimumFor(tier), 10, days, xp, "vpmissions:rewards/" + tier.id());
    }

    private static TemplateIndex fullIndex() {
        Set<OfferSource> both = Set.of(OfferSource.BOARD, OfferSource.VILLAGER);
        List<MissionTemplate> l = new ArrayList<>();
        for (Tier tier : Tier.values())
            for (int i = 0; i < 4; i++) l.add(t(tier.id() + i, tier, both, null, null));
        return TemplateIndex.of(l);
    }

    private static OfferContext board(long seed, int slots) {
        return new OfferContext(OfferSource.BOARD, null, 0, seed, slots);
    }

    private static OfferContext villager(long seed, int level) {
        return new OfferContext(OfferSource.VILLAGER, "minecraft:farmer", level, seed, 4);
    }

    @Test void sameSeedSameOffers() {
        assertEquals(MissionGenerator.generate(board(42, 6), fullIndex()), MissionGenerator.generate(board(42, 6), fullIndex()));
    }

    @Test void differentCycleDifferentOffers() {
        long a = OfferSeeds.seed(1L, 99L, OfferSeeds.cycle(0, 7));
        long b = OfferSeeds.seed(1L, 99L, OfferSeeds.cycle(7 * 24000L, 7));
        assertEquals(0, OfferSeeds.cycle(7 * 24000L - 1, 7));
        assertEquals(1, OfferSeeds.cycle(7 * 24000L, 7));
        assertNotEquals(a, b);
        assertNotEquals(MissionGenerator.generate(board(a, 6), fullIndex()), MissionGenerator.generate(board(b, 6), fullIndex()));
    }

    @Test void villagerLevel1OnlyCommon() {
        for (long s = 0; s < 1000; s++)
            for (MissionOffer o : MissionGenerator.generate(villager(s, 1), fullIndex()))
                assertEquals(Tier.COMMON, o.tier());
    }

    @Test void villagerCapsByLevel() {
        Tier[] caps = {Tier.COMMON, Tier.UNCOMMON, Tier.RARE, Tier.EPIC, Tier.EPIC};
        for (int level = 1; level <= 5; level++)
            for (long s = 0; s < 500; s++)
                for (MissionOffer o : MissionGenerator.generate(villager(s, level), fullIndex()))
                    assertTrue(o.tier().compareTo(caps[level - 1]) <= 0);
    }

    @Test void legendaryNeverFromVillager() {
        for (long s = 0; s < 1000; s++)
            for (MissionOffer o : MissionGenerator.generate(villager(s, 5), fullIndex()))
                assertNotEquals(Tier.LEGENDARY, o.tier());
        boolean seen = false;
        for (long s = 0; s < 200 && !seen; s++)
            for (MissionOffer o : MissionGenerator.generate(board(s, 6), fullIndex())) seen |= o.tier() == Tier.LEGENDARY;
        assertTrue(seen);
    }

    @Test void fallsBackToLowerTier() {
        TemplateIndex idx = TemplateIndex.of(List.of(t("only", Tier.COMMON, Set.of(OfferSource.BOARD), null, null)));
        List<MissionOffer> offers = new ArrayList<>();
        for (long s = 0; s < 50; s++) offers.addAll(MissionGenerator.generate(board(s, 4), idx));
        assertEquals(200, offers.size());
        offers.forEach(o -> assertEquals(Tier.COMMON, o.tier()));
    }

    @Test void emptyIndexReturnsEmpty() {
        assertTrue(MissionGenerator.generate(board(1, 6), TemplateIndex.of(List.of())).isEmpty());
    }

    @Test void rollsWithinRanges() {
        TemplateIndex idx = TemplateIndex.of(List.of(
                t("x", Tier.COMMON, Set.of(OfferSource.BOARD), new IntRange(10, 20), new IntRange(1, 3)),
                t("y", Tier.COMMON, Set.of(OfferSource.BOARD), null, null)));
        for (long s = 0; s < 300; s++)
            for (MissionOffer o : MissionGenerator.generate(board(s, 2), idx)) {
                assertTrue(o.objective().count() >= 3 && o.objective().count() <= 9);
                assertEquals(Rank.NOVICE, o.requiredRank());
                assertEquals("vpmissions:rewards/common", o.reward().lootTable());
                if (o.templateId().equals("x")) {
                    assertTrue(o.reward().xp() >= 10 && o.reward().xp() <= 20);
                    assertTrue(o.timeLimitTicks() >= 24000L && o.timeLimitTicks() <= 72000L && o.timeLimitTicks() % 24000 == 0);
                } else {
                    assertTrue(o.reward().xp() >= 50 && o.reward().xp() <= 100);
                    assertEquals(0, o.timeLimitTicks());
                }
            }
    }

    @Test void offerIdsAreSeedAndSlotDerivedAndDistinct() {
        List<MissionOffer> offers = MissionGenerator.generate(board(7, 6), fullIndex());
        assertEquals(new UUID(7, 0), offers.get(0).offerId());
        assertEquals(6, offers.stream().map(MissionOffer::offerId).distinct().count());
    }

    @Test void noRepeatedTemplateWhileAlternativesExist() {
        for (long s = 0; s < 300; s++) {
            List<MissionOffer> offers = MissionGenerator.generate(board(s, 4), fullIndex());
            assertEquals(offers.size(), offers.stream().map(MissionOffer::templateId).distinct().count());
        }
    }

    @Test void repeatsAllowedWhenNoAlternatives() {
        TemplateIndex idx = TemplateIndex.of(List.of(t("only", Tier.COMMON, Set.of(OfferSource.BOARD), null, null)));
        assertEquals(3, MissionGenerator.generate(board(1, 3), idx).size());
    }

    @Test void tierDistributionApproximatesWeights() {
        Map<Tier, Integer> counts = new EnumMap<>(Tier.class);
        int total = 0;
        TemplateIndex idx = fullIndex();
        for (long s = 0; s < 1667; s++)
            for (MissionOffer o : MissionGenerator.generate(board(s * 31 + 5, 6), idx)) {
                counts.merge(o.tier(), 1, Integer::sum);
                total++;
            }
        assertTrue(total >= 10000);
        for (Tier tier : Tier.values())
            assertEquals(tier.offerWeight(), 100.0 * counts.getOrDefault(tier, 0) / total, 3.0, tier.name());
    }
}
