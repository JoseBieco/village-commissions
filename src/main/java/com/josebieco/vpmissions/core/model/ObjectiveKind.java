package com.josebieco.vpmissions.core.model;

import java.util.Locale;

public enum ObjectiveKind {
    COLLECT_ITEM, MINE_BLOCK, KILL_ENTITY, KILL_BOSS, VISIT, CRAFT_ITEM, FISH_ITEM, BREED_ANIMAL;

    private static final String PREFIX = "vpmissions:";

    public String id() { return name().toLowerCase(Locale.ROOT); }

    /** Progress accumulates by events; false only for COLLECT_ITEM (inventory count). */
    public boolean cumulative() { return this != COLLECT_ITEM; }

    /** Accepts "mine_block" or "vpmissions:mine_block"; returns null if unknown. */
    public static ObjectiveKind byId(String fullOrShortId) {
        if (fullOrShortId == null) return null;
        String s = fullOrShortId.startsWith(PREFIX) ? fullOrShortId.substring(PREFIX.length()) : fullOrShortId;
        for (ObjectiveKind k : values()) if (k.id().equals(s)) return k;
        return null;
    }
}
