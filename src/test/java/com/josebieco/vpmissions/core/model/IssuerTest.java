package com.josebieco.vpmissions.core.model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class IssuerTest {
    private static Issuer villager(String name) {
        return new Issuer(IssuerType.VILLAGER, "minecraft:overworld", 0L, UUID.randomUUID(), name, "minecraft:farmer");
    }

    @Test void longVillagerNamesAreClipped() {
        Issuer i = villager("x".repeat(5000));
        assertEquals(Issuer.MAX_VILLAGER_NAME, i.villagerName().length());
    }

    @Test void clippingKeepsWholeCodePoints() {
        String emoji = "😀"; // one code point, two chars
        Issuer i = villager(emoji.repeat(100));
        assertEquals(Issuer.MAX_VILLAGER_NAME, i.villagerName().codePointCount(0, i.villagerName().length()));
        assertFalse(Character.isHighSurrogate(i.villagerName().charAt(i.villagerName().length() - 1)));
    }

    @Test void shortAndMissingNamesAreKept() {
        assertEquals("Bob", villager("Bob").villagerName());
        assertNull(villager(null).villagerName());
    }
}
