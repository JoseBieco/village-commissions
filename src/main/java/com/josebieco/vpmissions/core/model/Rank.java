package com.josebieco.vpmissions.core.model;

public enum Rank {
    NOVICE("novice", 0, 2, Tier.COMMON),
    APPRENTICE("apprentice", 10, 3, Tier.UNCOMMON),
    ADVENTURER("adventurer", 40, 4, Tier.RARE),
    VETERAN("veteran", 120, 5, Tier.EPIC),
    HERO("hero", 300, 6, Tier.LEGENDARY),
    LEGEND("legend", 600, 6, Tier.LEGENDARY);

    private final String id;
    private final int minPoints;
    private final int maxActive;
    private final Tier maxTier;

    Rank(String id, int minPoints, int maxActive, Tier maxTier) {
        this.id = id;
        this.minPoints = minPoints;
        this.maxActive = maxActive;
        this.maxTier = maxTier;
    }

    public String id() { return id; }
    public int minPoints() { return minPoints; }
    public int maxActive() { return maxActive; }
    public Tier maxTier() { return maxTier; }

    /** Highest rank whose minPoints <= points (negative points yield NOVICE). */
    public static Rank forPoints(int points) {
        Rank result = NOVICE;
        for (Rank r : values()) if (points >= r.minPoints) result = r;
        return result;
    }

    /** First rank whose maxTier is at least the given tier. */
    public static Rank minimumFor(Tier tier) {
        for (Rank r : values()) if (r.maxTier.compareTo(tier) >= 0) return r;
        return LEGEND;
    }

    /** The next rank, or null for LEGEND. */
    public Rank next() { return this == LEGEND ? null : values()[ordinal() + 1]; }

    /** Returns the rank with this id, or null if unknown. */
    public static Rank byId(String id) {
        for (Rank r : values()) if (r.id.equals(id)) return r;
        return null;
    }
}
