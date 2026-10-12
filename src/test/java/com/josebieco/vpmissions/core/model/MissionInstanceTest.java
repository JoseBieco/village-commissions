package com.josebieco.vpmissions.core.model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MissionInstanceTest {
    @Test void fieldsRoundTrip() {
        UUID id = UUID.randomUUID();
        ObjectiveSpec obj = new ObjectiveSpec(ObjectiveKind.KILL_ENTITY, "minecraft:zombie", 10);
        Issuer issuer = new Issuer(IssuerType.BOARD, "minecraft:overworld", 123L, null, null, null);
        MissionInstance m = new MissionInstance(id, "vpmissions:zombies", obj, Tier.COMMON,
                new RewardSpec(60, "vpmissions:rewards/common"), issuer, 1000L, 25000L);
        assertEquals(id, m.getId());
        assertEquals(0, m.getProgress());
        assertEquals(MissionStatus.ACTIVE, m.getStatus());
        assertEquals(25000L, m.getDeadlineGameTime());
        assertNull(m.getClosedAtGameTime());
        assertNull(m.getRewardsGranted());
        m.setProgress(4);
        m.setStatus(MissionStatus.COMPLETED);
        m.setClosedAtGameTime(2000L);
        m.setClosedAtEpochMillis(99L);
        m.setClosedLocation(new Location("minecraft:overworld", 5L, "minecraft:plains"));
        m.setRewardsGranted(new GrantedRewards(60, List.of(new ItemReward("minecraft:bread", 3))));
        assertEquals(4, m.getProgress());
        assertTrue(m.getStatus().isClosed());
        assertEquals("minecraft:plains", m.getClosedLocation().biome());
        assertEquals(60, m.getRewardsGranted().xp());
    }
}
