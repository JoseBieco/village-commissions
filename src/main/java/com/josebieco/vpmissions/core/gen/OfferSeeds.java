package com.josebieco.vpmissions.core.gen;

public final class OfferSeeds {
    private OfferSeeds() {}

    public static long cycle(long gameTime, int refreshDays) {
        return gameTime / (refreshDays * 24000L);
    }

    /** issuerKey: pos.asLong() or uuid msb ^ lsb. */
    public static long seed(long worldSeed, long issuerKey, long cycle) {
        long h = mix(worldSeed);
        h = mix(h ^ issuerKey);
        return mix(h ^ cycle);
    }

    private static long mix(long z) {
        z += 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
