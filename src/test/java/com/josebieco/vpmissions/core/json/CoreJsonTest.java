package com.josebieco.vpmissions.core.json;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.josebieco.vpmissions.core.model.*;
import com.josebieco.vpmissions.core.state.PlayerMissionState;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CoreJsonTest {
    private static final Issuer BOARD = new Issuer(IssuerType.BOARD, "minecraft:overworld", 12345L, null, null, null);
    private static final Issuer VILLAGER = new Issuer(IssuerType.VILLAGER, "minecraft:the_nether", -99L,
            UUID.randomUUID(), "Bob", "minecraft:farmer");

    private static MissionInstance inst(ObjectiveKind k, Issuer issuer, Long deadline) {
        return new MissionInstance(UUID.randomUUID(), "tpl_" + k.id(), new ObjectiveSpec(k, "minecraft:stone", 16),
                Tier.RARE, new RewardSpec(120, "vpmissions:rewards/rare"), issuer, 1000L, deadline);
    }

    private static MissionInstance closed(MissionStatus st, boolean withGranted) {
        MissionInstance m = inst(ObjectiveKind.MINE_BLOCK, VILLAGER, 5000L);
        m.setProgress(16);
        m.setStatus(st);
        m.setClosedAtGameTime(4000L);
        m.setClosedAtEpochMillis(1_700_000_000_000L);
        m.setClosedLocation(new Location("minecraft:overworld", 777L, "minecraft:plains"));
        if (withGranted) m.setRewardsGranted(new GrantedRewards(120,
                List.of(new ItemReward("minecraft:diamond", 3), new ItemReward("minecraft:emerald", 1))));
        return m;
    }

    private static void assertSame(MissionInstance a, MissionInstance b) {
        assertEquals(a.getId(), b.getId());
        assertEquals(a.getTemplateId(), b.getTemplateId());
        assertEquals(a.getObjective(), b.getObjective());
        assertEquals(a.getProgress(), b.getProgress());
        assertEquals(a.getStatus(), b.getStatus());
        assertEquals(a.getTier(), b.getTier());
        assertEquals(a.getRewardSpec(), b.getRewardSpec());
        assertEquals(a.getIssuer(), b.getIssuer());
        assertEquals(a.getAcceptedAtGameTime(), b.getAcceptedAtGameTime());
        assertEquals(a.getDeadlineGameTime(), b.getDeadlineGameTime());
        assertEquals(a.getClosedAtGameTime(), b.getClosedAtGameTime());
        assertEquals(a.getClosedAtEpochMillis(), b.getClosedAtEpochMillis());
        assertEquals(a.getClosedLocation(), b.getClosedLocation());
        assertEquals(a.getRewardsGranted(), b.getRewardsGranted());
    }

    @Test void stateRoundTrip() {
        List<MissionInstance> active = List.of(inst(ObjectiveKind.KILL_ENTITY, BOARD, 9000L),
                inst(ObjectiveKind.COLLECT_ITEM, VILLAGER, null));
        active.get(0).setProgress(4);
        active.get(1).setStatus(MissionStatus.READY_TO_TURN_IN);
        List<MissionInstance> hist = List.of(closed(MissionStatus.COMPLETED, true),
                closed(MissionStatus.CANCELLED, false), closed(MissionStatus.EXPIRED, true));
        PlayerMissionState s = new PlayerMissionState(active, hist, 57);
        s.stats().setByStatus(MissionStatus.COMPLETED, 9);
        s.stats().setByStatus(MissionStatus.EXPIRED, 2);
        s.stats().setCompletedByKind(ObjectiveKind.KILL_ENTITY, 5);
        s.stats().setCompletedByKind(ObjectiveKind.MINE_BLOCK, 4);
        s.stats().bossesKilled().put("minecraft:ender_dragon", 2);
        s.stats().bossesKilled().put("minecraft:wither", 1);

        PlayerMissionState r = CoreJson.readState(CoreJson.write(s));

        assertEquals(57, r.rankPoints());
        assertEquals(2, r.active().size());
        for (int i = 0; i < 2; i++) assertSame(active.get(i), r.active().get(i));
        List<MissionInstance> rh = new ArrayList<>(r.history());
        assertEquals(3, rh.size());
        for (int i = 0; i < 3; i++) assertSame(hist.get(i), rh.get(i));
        for (MissionStatus st : MissionStatus.values()) assertEquals(s.stats().byStatus(st), r.stats().byStatus(st));
        for (ObjectiveKind k : ObjectiveKind.values())
            assertEquals(s.stats().completedByKind(k), r.stats().completedByKind(k));
        assertEquals(s.stats().bossesKilled(), r.stats().bossesKilled());
        assertEquals(List.copyOf(s.stats().bossesKilled().keySet()), List.copyOf(r.stats().bossesKilled().keySet()));
    }

    @Test void offerRoundTrip() {
        MissionOffer o = new MissionOffer(UUID.randomUUID(), "tpl_a", new ObjectiveSpec(ObjectiveKind.KILL_ENTITY,
                "minecraft:zombie", 10), Tier.EPIC, new RewardSpec(300, "vpmissions:rewards/epic"), 12000L, Rank.VETERAN);
        assertEquals(o, CoreJson.readOffer(CoreJson.write(o)));
    }

    @Test void issuerRoundTrip() {
        Issuer villager = new Issuer(IssuerType.VILLAGER, "minecraft:overworld", 42L, UUID.randomUUID(), "Bob",
                "minecraft:armorer");
        Issuer board = new Issuer(IssuerType.BOARD, "minecraft:the_nether", -7L, null, null, null);
        assertEquals(villager, CoreJson.readIssuer(CoreJson.writeIssuer(villager)));
        assertEquals(board, CoreJson.readIssuer(CoreJson.writeIssuer(board)));
        assertThrows(CoreJson.CoreJsonException.class, () -> CoreJson.readIssuer(new JsonObject()));
    }

    @Test void nullableFieldsRoundTrip() {
        MissionInstance m = inst(ObjectiveKind.COLLECT_ITEM, BOARD, null);
        JsonObject j = CoreJson.write(m);
        assertFalse(j.has("deadlineGameTime"));
        assertFalse(j.has("closedLocation"));
        assertFalse(j.has("rewardsGranted"));
        MissionInstance r = CoreJson.readInstance(j);
        assertNull(r.getDeadlineGameTime());
        assertNull(r.getClosedAtGameTime());
        assertNull(r.getClosedAtEpochMillis());
        assertNull(r.getClosedLocation());
        assertNull(r.getRewardsGranted());
        assertNull(r.getIssuer().villagerUuid());
        assertSame(m, r);
    }

    @Test void unknownVersionYieldsEmptyState() {
        PlayerMissionState s = new PlayerMissionState(List.of(inst(ObjectiveKind.MINE_BLOCK, BOARD, null)), List.of(), 50);
        JsonObject j = CoreJson.write(s);
        assertEquals(CoreJson.SCHEMA_VERSION, j.get("v").getAsInt());
        j.addProperty("v", 999);
        PlayerMissionState r = CoreJson.readState(j);
        assertTrue(r.active().isEmpty());
        assertTrue(r.history().isEmpty());
        assertEquals(0, r.rankPoints());
        j.remove("v");
        assertTrue(CoreJson.readState(j).active().isEmpty());
    }

    @Test void corruptHistoryEntryIsSkipped() {
        PlayerMissionState s = new PlayerMissionState(List.of(inst(ObjectiveKind.MINE_BLOCK, BOARD, null)),
                List.of(closed(MissionStatus.COMPLETED, true), closed(MissionStatus.CANCELLED, false)), 12);
        JsonObject j = CoreJson.write(s);
        j.getAsJsonArray("history").get(0).getAsJsonObject().addProperty("id", "not-a-uuid");
        PlayerMissionState r = CoreJson.readState(j);
        assertEquals(1, r.active().size());
        assertEquals(1, r.history().size());
        assertEquals(MissionStatus.CANCELLED, r.history().peekFirst().getStatus());
        assertEquals(12, r.rankPoints());
    }

    @Test void unknownTierInReadInstanceThrows() {
        JsonObject j = CoreJson.write(inst(ObjectiveKind.MINE_BLOCK, BOARD, null));
        j.addProperty("tier", "mythic");
        var ex = assertThrows(CoreJson.CoreJsonException.class, () -> CoreJson.readInstance(j));
        assertTrue(ex.getMessage().contains("tier"));
    }

    @Test void unknownIssuerTypeSkippedInReadState() {
        PlayerMissionState s = new PlayerMissionState(List.of(inst(ObjectiveKind.MINE_BLOCK, BOARD, null),
                inst(ObjectiveKind.VISIT, BOARD, null)), List.of(), 0);
        JsonObject j = CoreJson.write(s);
        j.getAsJsonArray("active").get(0).getAsJsonObject().getAsJsonObject("issuer").addProperty("type", "alien");
        assertEquals(1, CoreJson.readState(j).active().size());
    }

    @Test void missingStatsGivesZeros() {
        JsonObject j = CoreJson.write(new PlayerMissionState());
        j.remove("stats");
        j.remove("rankPoints");
        PlayerMissionState r = CoreJson.readState(j);
        assertEquals(0, r.rankPoints());
        for (MissionStatus st : MissionStatus.values()) assertEquals(0, r.stats().byStatus(st));
        assertTrue(r.stats().bossesKilled().isEmpty());
    }

    @Test void nonObjectRootThrows() {
        assertThrows(CoreJson.CoreJsonException.class, () -> CoreJson.readState(new com.google.gson.JsonArray()));
        assertThrows(CoreJson.CoreJsonException.class, () -> CoreJson.readState((com.google.gson.JsonElement) null));
    }

    @Test void statsRoundTrip() {
        com.josebieco.vpmissions.core.state.MissionStats st = new com.josebieco.vpmissions.core.state.MissionStats();
        st.setByStatus(MissionStatus.COMPLETED, 7);
        st.setByStatus(MissionStatus.EXPIRED, 2);
        st.setCompletedByKind(ObjectiveKind.KILL_BOSS, 3);
        st.bossesKilled().put("minecraft:wither", 2);
        st.bossesKilled().put("minecraft:ender_dragon", 1);
        com.josebieco.vpmissions.core.state.MissionStats r = CoreJson.readStats(CoreJson.writeStats(st));
        assertEquals(7, r.byStatus(MissionStatus.COMPLETED));
        assertEquals(2, r.byStatus(MissionStatus.EXPIRED));
        assertEquals(0, r.byStatus(MissionStatus.CANCELLED));
        assertEquals(3, r.completedByKind(ObjectiveKind.KILL_BOSS));
        assertEquals(java.util.Map.of("minecraft:wither", 2, "minecraft:ender_dragon", 1), r.bossesKilled());
    }

    @Test void statsReadIsTolerant() {
        JsonObject j = new JsonObject();
        JsonObject byStatus = new JsonObject();
        byStatus.addProperty("completed", "x");
        byStatus.addProperty("bogus", 4);
        byStatus.addProperty("cancelled", 5);
        j.add("byStatus", byStatus);
        j.addProperty("completedByKind", 3);
        com.josebieco.vpmissions.core.state.MissionStats r = CoreJson.readStats(j);
        assertEquals(0, r.byStatus(MissionStatus.COMPLETED));
        assertEquals(5, r.byStatus(MissionStatus.CANCELLED));
        assertEquals(0, r.completedByKind(ObjectiveKind.VISIT));
        assertTrue(CoreJson.readStats(new com.google.gson.JsonArray()).bossesKilled().isEmpty());
        assertTrue(CoreJson.readStats((com.google.gson.JsonElement) null).bossesKilled().isEmpty());
    }
}
