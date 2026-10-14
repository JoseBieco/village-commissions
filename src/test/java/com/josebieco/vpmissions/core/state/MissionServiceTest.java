package com.josebieco.vpmissions.core.state;

import static org.junit.jupiter.api.Assertions.*;

import com.josebieco.vpmissions.core.model.*;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MissionServiceTest {
    private static final Issuer BOARD = new Issuer(IssuerType.BOARD, "minecraft:overworld", 1L, null, null, null);
    private static final Location LOC = new Location("minecraft:overworld", 2L, "minecraft:plains");
    private static final GrantedRewards GRANTED = new GrantedRewards(10, List.of());

    private final MissionService svc = new MissionService(50);

    /** Each offer gets its own template id (a template can be active only once per player). */
    private static MissionOffer offer(ObjectiveKind kind, String target, int count, Tier tier, long limit, Rank required) {
        return offer("vpmissions:t_" + UUID.randomUUID(), kind, target, count, tier, limit, required);
    }

    private static MissionOffer offer(String templateId, ObjectiveKind kind, String target, int count, Tier tier, long limit,
            Rank required) {
        return new MissionOffer(UUID.randomUUID(), templateId, new ObjectiveSpec(kind, target, count), tier,
                new RewardSpec(60, "vpmissions:rewards/x"), limit, required);
    }

    private static MissionOffer simple() {
        return offer(ObjectiveKind.KILL_ENTITY, "minecraft:zombie", 10, Tier.COMMON, 0, Rank.NOVICE);
    }

    private MissionInstance ready(PlayerMissionState s, MissionOffer o) {
        MissionInstance m = svc.accept(s, o, BOARD, 0L);
        svc.addProgress(s, m.getId(), o.objective().count());
        return m;
    }

    @Test void acceptRespectsSlotsByRank() {
        PlayerMissionState s = new PlayerMissionState();
        assertEquals(AcceptResult.OK, svc.canAccept(s, simple()));
        svc.accept(s, simple(), BOARD, 0L);
        svc.accept(s, simple(), BOARD, 0L);
        assertEquals(AcceptResult.NO_SLOT, svc.canAccept(s, simple()));
        assertThrows(IllegalStateException.class, () -> svc.accept(s, simple(), BOARD, 0L));
    }

    @Test void acceptRejectsATemplateAlreadyActive() {
        PlayerMissionState s = new PlayerMissionState();
        MissionOffer first = offer("vpmissions:hunt", ObjectiveKind.KILL_ENTITY, "minecraft:zombie", 10, Tier.COMMON, 0, Rank.NOVICE);
        MissionOffer sameTemplateOtherBoard = offer("vpmissions:hunt", ObjectiveKind.KILL_ENTITY, "minecraft:zombie", 12,
                Tier.COMMON, 0, Rank.NOVICE);
        svc.accept(s, first, BOARD, 0L);
        assertEquals(AcceptResult.ALREADY_ACTIVE, svc.canAccept(s, sameTemplateOtherBoard));
        assertThrows(IllegalStateException.class, () -> svc.accept(s, sameTemplateOtherBoard, BOARD, 0L));
        assertEquals(AcceptResult.OK, svc.canAccept(s, simple()), "another template is fine");

        svc.acceptUnchecked(s, sameTemplateOtherBoard, BOARD, 0L); // admin give bypasses the rule
        assertEquals(2, s.active().stream().filter(m -> m.getTemplateId().equals("vpmissions:hunt")).count());
    }

    @Test void templateCanBeAcceptedAgainOnceClosed() {
        PlayerMissionState s = new PlayerMissionState();
        MissionOffer o = offer("vpmissions:hunt", ObjectiveKind.KILL_ENTITY, "minecraft:zombie", 10, Tier.COMMON, 0, Rank.NOVICE);
        MissionInstance m = svc.accept(s, o, BOARD, 0L);
        assertTrue(svc.cancel(s, m.getId(), 5L, 0L));
        assertEquals(AcceptResult.OK, svc.canAccept(s, o));
    }

    @Test void acceptRejectsLowRank() {
        PlayerMissionState s = new PlayerMissionState();
        MissionOffer o = offer(ObjectiveKind.KILL_ENTITY, "minecraft:zombie", 10, Tier.RARE, 0, Rank.ADVENTURER);
        assertEquals(AcceptResult.RANK_TOO_LOW, svc.canAccept(s, o));
    }

    @Test void cumulativeBecomesReadyAndStays() {
        PlayerMissionState s = new PlayerMissionState();
        MissionInstance m = svc.accept(s, offer(ObjectiveKind.MINE_BLOCK, "minecraft:stone", 32, Tier.COMMON, 0, Rank.NOVICE), BOARD, 0L);
        ProgressChange c = svc.addProgress(s, m.getId(), 40).orElseThrow();
        assertEquals(32, c.progress());
        assertEquals(MissionStatus.READY_TO_TURN_IN, c.status());
        assertTrue(c.statusChanged());
        assertTrue(svc.addProgress(s, m.getId(), 5).isEmpty());
        assertTrue(svc.setProgress(s, m.getId(), 3).isEmpty());
        assertEquals(MissionStatus.READY_TO_TURN_IN, m.getStatus());
        assertEquals(32, m.getProgress());
    }

    @Test void collectRevertsWhenItemsDropped() {
        PlayerMissionState s = new PlayerMissionState();
        MissionInstance m = svc.accept(s, offer(ObjectiveKind.COLLECT_ITEM, "minecraft:wheat", 32, Tier.COMMON, 0, Rank.NOVICE), BOARD, 0L);
        assertEquals(MissionStatus.READY_TO_TURN_IN, svc.setProgress(s, m.getId(), 32).orElseThrow().status());
        ProgressChange c = svc.setProgress(s, m.getId(), 10).orElseThrow();
        assertEquals(MissionStatus.ACTIVE, c.status());
        assertTrue(c.statusChanged());
        assertEquals(10, m.getProgress());
    }

    @Test void progressOnUnknownMissionIsEmpty() {
        PlayerMissionState s = new PlayerMissionState();
        assertEquals(Optional.empty(), svc.addProgress(s, UUID.randomUUID(), 1));
    }

    @Test void turnInOnlyWhenReady() {
        PlayerMissionState s = new PlayerMissionState();
        MissionInstance m = svc.accept(s, simple(), BOARD, 0L);
        assertThrows(IllegalStateException.class, () -> svc.turnIn(s, m.getId(), GRANTED, LOC, 5L, 5L));
    }

    @Test void turnInMovesToHistoryAndAddsPoints() {
        PlayerMissionState s = new PlayerMissionState();
        MissionOffer o = offer(ObjectiveKind.KILL_ENTITY, "minecraft:zombie", 10, Tier.RARE, 0, Rank.NOVICE);
        MissionInstance m = ready(s, o);
        svc.turnIn(s, m.getId(), GRANTED, LOC, 100L, 999L);
        assertEquals(8, s.rankPoints());
        assertTrue(s.active().isEmpty());
        assertSame(m, s.history().peekFirst());
        assertEquals(MissionStatus.COMPLETED, m.getStatus());
        assertEquals(100L, m.getClosedAtGameTime());
        assertEquals(999L, m.getClosedAtEpochMillis());
        assertEquals(LOC, m.getClosedLocation());
        assertEquals(GRANTED, m.getRewardsGranted());
        assertEquals(1, s.stats().byStatus(MissionStatus.COMPLETED));
        assertEquals(1, s.stats().completedByKind(ObjectiveKind.KILL_ENTITY));
        assertEquals(0, s.stats().completedByKind(ObjectiveKind.MINE_BLOCK));
    }

    @Test void turnInReportsRankUp() {
        PlayerMissionState s = new PlayerMissionState(List.of(), List.of(), 9);
        MissionInstance m = ready(s, simple());
        TurnInResult r = svc.turnIn(s, m.getId(), GRANTED, LOC, 1L, 1L);
        assertEquals(Rank.NOVICE, r.before());
        assertEquals(Rank.APPRENTICE, r.after());
        assertTrue(r.rankedUp());
    }

    @Test void turnInWithoutRankUp() {
        PlayerMissionState s = new PlayerMissionState();
        MissionInstance m = ready(s, simple());
        assertFalse(svc.turnIn(s, m.getId(), GRANTED, LOC, 1L, 1L).rankedUp());
    }

    @Test void killBossIncrementsBossStats() {
        PlayerMissionState s = new PlayerMissionState();
        MissionInstance m = ready(s, offer(ObjectiveKind.KILL_BOSS, "minecraft:wither", 1, Tier.EPIC, 0, Rank.NOVICE));
        svc.turnIn(s, m.getId(), GRANTED, LOC, 1L, 1L);
        assertEquals(1, s.stats().bossesKilled().get("minecraft:wither"));
    }

    @Test void historyTruncatedToMax() {
        MissionService small = new MissionService(3);
        PlayerMissionState s = new PlayerMissionState();
        MissionInstance last = null;
        for (int i = 0; i < 5; i++) {
            MissionInstance m = small.accept(s, simple(), BOARD, i);
            small.addProgress(s, m.getId(), 10);
            small.turnIn(s, m.getId(), GRANTED, LOC, i, i);
            last = m;
        }
        assertEquals(3, s.history().size());
        assertSame(last, s.history().peekFirst());
        assertEquals(2L, s.history().peekLast().getClosedAtGameTime());
    }

    @Test void statsNotTruncated() {
        MissionService small = new MissionService(3);
        PlayerMissionState s = new PlayerMissionState();
        for (int i = 0; i < 5; i++) {
            MissionInstance m = small.accept(s, simple(), BOARD, i);
            small.addProgress(s, m.getId(), 10);
            small.turnIn(s, m.getId(), GRANTED, LOC, i, i);
        }
        assertEquals(3, s.history().size());
        assertEquals(5, s.stats().byStatus(MissionStatus.COMPLETED));
        assertEquals(5, s.stats().completedByKind(ObjectiveKind.KILL_ENTITY));
    }

    @Test void expireUsesGameTimeDeadline() {
        PlayerMissionState s = new PlayerMissionState();
        MissionInstance m = svc.accept(s, offer(ObjectiveKind.KILL_ENTITY, "minecraft:zombie", 10, Tier.COMMON, 48000, Rank.NOVICE), BOARD, 1000L);
        assertEquals(49000L, m.getDeadlineGameTime());
        List<MissionInstance> expired = svc.expireDue(s, 49000L, 7L);
        assertEquals(List.of(m), expired);
        assertEquals(MissionStatus.EXPIRED, m.getStatus());
        assertEquals(49000L, m.getClosedAtGameTime());
        assertEquals(7L, m.getClosedAtEpochMillis());
        assertTrue(s.active().isEmpty());
        assertSame(m, s.history().peekFirst());
        assertEquals(1, s.stats().byStatus(MissionStatus.EXPIRED));
    }

    @Test void expiryRecordsDeadlineNotCurrentTime() {
        PlayerMissionState s = new PlayerMissionState();
        MissionInstance m = svc.accept(s, offer(ObjectiveKind.KILL_ENTITY, "minecraft:zombie", 10, Tier.COMMON, 100, Rank.NOVICE), BOARD, 0L);
        svc.expireDue(s, 5000L, 1L);
        assertEquals(100L, m.getClosedAtGameTime());
    }

    @Test void noDeadlineNeverExpires() {
        PlayerMissionState s = new PlayerMissionState();
        MissionInstance m = svc.accept(s, simple(), BOARD, 0L);
        assertNull(m.getDeadlineGameTime());
        assertTrue(svc.expireDue(s, Long.MAX_VALUE, 1L).isEmpty());
        assertEquals(1, s.active().size());
    }

    @Test void sleepingOrTimeSetDoesNotExpire() {
        PlayerMissionState s = new PlayerMissionState();
        long acceptedAt = 5000L;
        svc.accept(s, offer(ObjectiveKind.KILL_ENTITY, "minecraft:zombie", 10, Tier.COMMON, 24000, Rank.NOVICE), BOARD, acceptedAt);
        assertTrue(svc.expireDue(s, acceptedAt + 23999, 1L).isEmpty());
        assertEquals(1, s.active().size());
    }

    @Test void readyMissionPastDeadlineExpires() {
        PlayerMissionState s = new PlayerMissionState();
        MissionInstance m = svc.accept(s, offer(ObjectiveKind.KILL_ENTITY, "minecraft:zombie", 10, Tier.COMMON, 100, Rank.NOVICE), BOARD, 0L);
        svc.addProgress(s, m.getId(), 10);
        assertEquals(MissionStatus.READY_TO_TURN_IN, m.getStatus());
        assertEquals(List.of(m), svc.expireDue(s, 10_000L, 1L));
        assertEquals(MissionStatus.EXPIRED, m.getStatus());
        assertEquals(100L, m.getClosedAtGameTime());
        assertTrue(s.active().isEmpty());
        assertSame(m, s.history().peekFirst());
    }

    @Test void cancelFromActiveOrReady() {
        PlayerMissionState s = new PlayerMissionState();
        MissionInstance a = svc.accept(s, simple(), BOARD, 0L);
        MissionInstance b = ready(s, simple());
        assertTrue(svc.cancel(s, a.getId(), 10L, 20L));
        assertTrue(svc.cancel(s, b.getId(), 11L, 21L));
        assertFalse(svc.cancel(s, a.getId(), 12L, 22L));
        assertEquals(MissionStatus.CANCELLED, a.getStatus());
        assertEquals(10L, a.getClosedAtGameTime());
        assertTrue(s.active().isEmpty());
        assertEquals(2, s.history().size());
        assertSame(b, s.history().peekFirst());
        assertEquals(2, s.stats().byStatus(MissionStatus.CANCELLED));
        assertEquals(0, s.stats().completedByKind(ObjectiveKind.KILL_ENTITY));
        assertEquals(0, s.rankPoints());
    }

    /** Tracking and delivery use only the resolved ObjectiveSpec and templateId: no TemplateIndex exists here. */
    @Test void missionWorksWithoutTemplate() {
        PlayerMissionState s = new PlayerMissionState();
        MissionOffer o = new MissionOffer(UUID.randomUUID(), "vpmissions:removed_by_reload",
                new ObjectiveSpec(ObjectiveKind.KILL_ENTITY, "minecraft:zombie", 3), Tier.COMMON,
                new RewardSpec(60, "vpmissions:rewards/common"), 0, Rank.NOVICE);
        MissionInstance m = svc.accept(s, o, BOARD, 0L);
        assertEquals("vpmissions:removed_by_reload", m.getTemplateId());
        assertEquals(new ObjectiveSpec(ObjectiveKind.KILL_ENTITY, "minecraft:zombie", 3), m.getObjective());
        svc.addProgress(s, m.getId(), 3);
        assertEquals(MissionStatus.READY_TO_TURN_IN, m.getStatus());
        svc.turnIn(s, m.getId(), GRANTED, LOC, 5L, 5L);
        assertEquals(MissionStatus.COMPLETED, s.history().getFirst().getStatus());
    }
}
