package com.josebieco.vpmissions.core.model;

import java.util.random.RandomGenerator;

public record IntRange(int min, int max) {
    public IntRange {
        if (min > max) throw new IllegalArgumentException("min > max: " + min + " > " + max);
    }

    /** Uniform random int in [min, max] inclusive. */
    public int roll(RandomGenerator r) {
        return min == max ? min : min + r.nextInt(max - min + 1);
    }
}
