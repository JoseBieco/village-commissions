package com.josebieco.vpmissions.core.reward;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RewardCalculatorTest {
    @Test void finalXpAppliesMultiplier() {
        assertEquals(150, RewardCalculator.finalXp(100, 1.5));
        assertEquals(0, RewardCalculator.finalXp(100, -1));
        assertEquals(100, RewardCalculator.finalXp(100, 1.0));
    }
}
