package com.josebieco.vpmissions.core.reward;

public final class RewardCalculator {
    private RewardCalculator() {}

    /** Base XP scaled by the multiplier, rounded, never below 0. */
    public static int finalXp(int baseXp, double multiplier) {
        return (int) Math.max(0L, Math.round(baseXp * multiplier));
    }
}
