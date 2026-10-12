package com.josebieco.vpmissions.core.state;

import com.josebieco.vpmissions.core.model.Issuer;
import com.josebieco.vpmissions.core.model.IssuerType;
import com.josebieco.vpmissions.core.model.MissionInstance;

public final class TurnInRules {
    private TurnInRules() {}

    /** Board missions turn in at any board; villager missions at the same villager, or at a board only if that villager is unreachable. */
    public static boolean canTurnInAt(MissionInstance m, Issuer at, boolean originalVillagerReachable) {
        if (m.getIssuer().type() == IssuerType.BOARD) return at.type() == IssuerType.BOARD;
        if (at.type() == IssuerType.BOARD) return !originalVillagerReachable;
        return m.getIssuer().villagerUuid() != null && m.getIssuer().villagerUuid().equals(at.villagerUuid());
    }
}
