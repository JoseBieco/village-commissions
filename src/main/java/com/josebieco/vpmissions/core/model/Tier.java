package com.josebieco.vpmissions.core.model;

public enum Tier {
    COMMON("common", 1, new IntRange(50, 100), 50),
    UNCOMMON("uncommon", 3, new IntRange(150, 300), 25),
    RARE("rare", 8, new IntRange(400, 700), 15),
    EPIC("epic", 20, new IntRange(1000, 1500), 7),
    LEGENDARY("legendary", 50, new IntRange(3000, 5000), 3);

    private final String id;
    private final int rankPoints;
    private final IntRange defaultXp;
    private final int offerWeight;

    Tier(String id, int rankPoints, IntRange defaultXp, int offerWeight) {
        this.id = id;
        this.rankPoints = rankPoints;
        this.defaultXp = defaultXp;
        this.offerWeight = offerWeight;
    }

    public String id() { return id; }
    public int rankPoints() { return rankPoints; }
    public IntRange defaultXp() { return defaultXp; }
    public int offerWeight() { return offerWeight; }

    /** The next lower tier, or null for COMMON. */
    public Tier lower() { return ordinal() == 0 ? null : values()[ordinal() - 1]; }

    /** Returns the tier with this id, or null if unknown. */
    public static Tier byId(String id) {
        for (Tier t : values()) if (t.id.equals(id)) return t;
        return null;
    }
}
