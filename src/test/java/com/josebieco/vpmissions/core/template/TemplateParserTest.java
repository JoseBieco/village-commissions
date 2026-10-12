package com.josebieco.vpmissions.core.template;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.josebieco.vpmissions.core.model.*;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TemplateParserTest {
    private static JsonObject fixture(String name) throws IOException {
        try (InputStream in = TemplateParserTest.class.getResourceAsStream("/templates/" + name)) {
            return JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static JsonObject json(String s) { return JsonParser.parseString(s).getAsJsonObject(); }

    private static MissionTemplate ok(ParseResult r) {
        return assertInstanceOf(ParseResult.Ok.class, r, r.toString()).t();
    }

    private static String error(String id, String src) {
        ParseResult.Error e = assertInstanceOf(ParseResult.Error.class, TemplateParser.parse(id, json(src)));
        assertEquals(id, e.id());
        assertFalse(e.reason().isBlank());
        return e.reason();
    }

    private static final String OBJ = "\"objective\":{\"type\":\"mine_block\",\"target\":\"minecraft:stone\",\"count\":{\"min\":1,\"max\":2}}";

    @Test void parsesFullExample() throws IOException {
        MissionTemplate t = ok(TemplateParser.parse("vpmissions:iron", fixture("full.json")));
        assertEquals("vpmissions:iron", t.id());
        assertEquals(ObjectiveKind.MINE_BLOCK, t.kind());
        assertEquals("#minecraft:iron_ores", t.target());
        assertEquals(new IntRange(16, 32), t.count());
        assertEquals(Tier.COMMON, t.tier());
        assertEquals(Set.of(OfferSource.BOARD, OfferSource.VILLAGER), t.sources());
        assertEquals(Set.of("minecraft:armorer", "minecraft:toolsmith", "minecraft:weaponsmith"), t.professions());
        assertEquals(Rank.NOVICE, t.minRank());
        assertEquals(10, t.weight());
        assertEquals(new IntRange(3, 5), t.timeLimitDays());
        assertEquals(new IntRange(60, 100), t.xp());
        assertEquals("vpmissions:rewards/common", t.lootTable());
    }

    @Test void appliesDefaults() throws IOException {
        MissionTemplate t = ok(TemplateParser.parse("x", fixture("minimal.json")));
        assertEquals(Set.of(OfferSource.BOARD), t.sources());
        assertTrue(t.professions().isEmpty());
        assertEquals(10, t.weight());
        assertEquals(Rank.minimumFor(Tier.RARE), t.minRank());
        assertNull(t.timeLimitDays());
        assertNull(t.xp());
        assertEquals("vpmissions:rewards/rare", t.lootTable());
    }

    @Test void errorTierMissing() {
        assertTrue(error("a", "{" + OBJ + "}").contains("tier"));
    }

    @Test void errorUnknownTier() {
        assertTrue(error("a", "{" + OBJ + ",\"tier\":\"mythic\"}").contains("mythic"));
    }

    @Test void errorUnknownObjective() {
        String r = error("a", "{\"objective\":{\"type\":\"vpmissions:dance\",\"target\":\"x\",\"count\":{\"min\":1,\"max\":2}},\"tier\":\"common\"}");
        assertTrue(r.contains("dance"));
    }

    @Test void errorCountMinAboveMax() {
        String r = error("a", "{\"objective\":{\"type\":\"mine_block\",\"target\":\"x\",\"count\":{\"min\":9,\"max\":2}},\"tier\":\"common\"}");
        assertTrue(r.contains("min > max"));
    }

    @Test void errorVillagerWithoutProfessions() {
        assertTrue(error("a", "{" + OBJ + ",\"tier\":\"common\",\"sources\":[\"villager\"]}").contains("professions"));
    }

    @Test void errorWeightNotPositive() {
        assertTrue(error("a", "{" + OBJ + ",\"tier\":\"common\",\"weight\":0}").contains("weight"));
        assertTrue(error("a", "{" + OBJ + ",\"tier\":\"common\",\"weight\":-3}").contains("weight"));
    }

    @Test void errorMissingObjective() {
        assertTrue(error("a", "{\"tier\":\"common\"}").contains("objective"));
    }

    @Test void wrongTypesNeverThrow() {
        error("a", "{" + OBJ + ",\"tier\":5}");
        error("a", "{" + OBJ + ",\"tier\":\"common\",\"sources\":\"board\"}");
        error("a", "{" + OBJ + ",\"tier\":\"common\",\"weight\":\"heavy\"}");
        error("a", "{" + OBJ + ",\"tier\":\"common\",\"min_rank\":\"king\"}");
        error("a", "{" + OBJ + ",\"tier\":\"common\",\"sources\":[\"moon\"]}");
        error("a", "{" + OBJ + ",\"tier\":\"common\",\"rewards\":[]}");
    }
}
