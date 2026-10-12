package com.josebieco.vpmissions.core.state;

import static org.junit.jupiter.api.Assertions.*;

import com.josebieco.vpmissions.core.model.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TurnInRulesTest {
    private static final UUID VILLAGER_A = UUID.randomUUID();
    private static final UUID VILLAGER_B = UUID.randomUUID();
    private static final Issuer BOARD = new Issuer(IssuerType.BOARD, "minecraft:overworld", 1L, null, null, null);
    private static final Issuer BOARD_2 = new Issuer(IssuerType.BOARD, "minecraft:overworld", 99L, null, null, null);
    private static final Issuer A = new Issuer(IssuerType.VILLAGER, "minecraft:overworld", 5L, VILLAGER_A, "A", "farmer");
    private static final Issuer B = new Issuer(IssuerType.VILLAGER, "minecraft:overworld", 6L, VILLAGER_B, "B", "farmer");

    private static MissionInstance missionFrom(Issuer issuer) {
        return new MissionInstance(UUID.randomUUID(), "vpmissions:t", new ObjectiveSpec(ObjectiveKind.VISIT, "x", 1),
                Tier.COMMON, new RewardSpec(1, "l"), issuer, 0L, null);
    }

    @Test void boardMissionAcceptedAtAnyBoardRefusedAtVillager() {
        MissionInstance m = missionFrom(BOARD);
        assertTrue(TurnInRules.canTurnInAt(m, BOARD, true));
        assertTrue(TurnInRules.canTurnInAt(m, BOARD_2, true));
        assertFalse(TurnInRules.canTurnInAt(m, A, true));
        assertFalse(TurnInRules.canTurnInAt(m, A, false));
    }

    @Test void villagerMissionAcceptedAtSameVillager() {
        MissionInstance m = missionFrom(A);
        assertTrue(TurnInRules.canTurnInAt(m, A, true));
        assertTrue(TurnInRules.canTurnInAt(m, A, false));
    }

    @Test void villagerMissionRefusedAtOtherVillager() {
        MissionInstance m = missionFrom(A);
        assertFalse(TurnInRules.canTurnInAt(m, B, true));
        assertFalse(TurnInRules.canTurnInAt(m, B, false));
    }

    @Test void villagerMissionAtBoardOnlyWhenOriginalUnreachable() {
        MissionInstance m = missionFrom(A);
        assertFalse(TurnInRules.canTurnInAt(m, BOARD, true));
        assertTrue(TurnInRules.canTurnInAt(m, BOARD, false));
    }
}
