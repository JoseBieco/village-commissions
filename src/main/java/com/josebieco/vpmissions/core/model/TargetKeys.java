package com.josebieco.vpmissions.core.model;

/**
 * Translation keys for objective targets that Minecraft has no name for: tags and structures. Vanilla 26.3 ships no
 * {@code tag.*} keys and no structure names, so the mod provides {@code vpmissions.tag.<registry>.<ns>.<path>} and
 * {@code vpmissions.structure.<ns>.<path>} (path {@code '/'} → {@code '.'}). Used by the client display and by the
 * server's history search, and checked against the bundled templates in tests.
 */
public final class TargetKeys {
    public static final String ITEM = "item";
    public static final String BLOCK = "block";
    public static final String ENTITY_TYPE = "entity_type";
    public static final String BIOME = "biome";
    public static final String STRUCTURE = "structure";

    private TargetKeys() {}

    /** @param tagId the tag id without {@code '#'}, {@code "ns:path"} */
    public static String tag(String registry, String tagId) {
        return "vpmissions.tag." + registry + "." + dotted(tagId);
    }

    /** @param structureId {@code "ns:path"} */
    public static String structure(String structureId) {
        return "vpmissions.structure." + dotted(structureId);
    }

    /** The tag registry token for a kind's target; VISIT targets are biomes or structures. */
    public static String tagRegistry(ObjectiveKind kind, boolean biome) {
        return switch (kind) {
            case COLLECT_ITEM, CRAFT_ITEM, FISH_ITEM -> ITEM;
            case MINE_BLOCK -> BLOCK;
            case KILL_ENTITY, KILL_BOSS, BREED_ANIMAL -> ENTITY_TYPE;
            case VISIT -> biome ? BIOME : STRUCTURE;
        };
    }

    private static String dotted(String id) {
        int colon = id.indexOf(':');
        String ns = colon < 0 ? "minecraft" : id.substring(0, colon);
        String path = colon < 0 ? id : id.substring(colon + 1);
        return ns + "." + path.replace('/', '.');
    }
}
