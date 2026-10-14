package com.josebieco.vpmissions.content;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.josebieco.vpmissions.core.model.ObjectiveKind;
import com.josebieco.vpmissions.core.model.OfferSource;
import com.josebieco.vpmissions.core.model.TargetKeys;
import com.josebieco.vpmissions.core.model.Tier;
import com.josebieco.vpmissions.core.template.MissionTemplate;
import com.josebieco.vpmissions.core.template.ParseResult;
import com.josebieco.vpmissions.core.template.TemplateParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Validates the bundled datapack content (templates and language files) against the real parsers. */
class BundledTemplatesTest {
    private static final Path RES = Path.of("src/main/resources");
    private static final Path MISSIONS = RES.resolve("data/vpmissions/vpmissions/missions");
    private static final Path LANG = RES.resolve("assets/vpmissions/lang");

    private static final List<String> PROFESSIONS = List.of("armorer", "butcher", "cartographer", "cleric", "farmer",
            "fisherman", "fletcher", "leatherworker", "librarian", "mason", "shepherd", "toolsmith", "weaponsmith");

    private static final List<String> ERRORS = new ArrayList<>();
    private static final List<MissionTemplate> TEMPLATES = load();

    private static List<MissionTemplate> load() {
        List<MissionTemplate> out = new ArrayList<>();
        try (Stream<Path> files = Files.list(MISSIONS)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).sorted().toList()) {
                String name = p.getFileName().toString();
                String id = "vpmissions:" + name.substring(0, name.length() - ".json".length());
                JsonObject json = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
                switch (TemplateParser.parse(id, json)) {
                    case ParseResult.Ok ok -> out.add(ok.t());
                    case ParseResult.Error e -> ERRORS.add(e.id() + ": " + e.reason());
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return out;
    }

    @Test
    void everyBundledTemplateParses() {
        assertEquals(List.of(), ERRORS);
    }

    @Test
    void hasAtLeastFortyTemplates() {
        assertTrue(TEMPLATES.size() >= 40, "only " + TEMPLATES.size() + " templates");
    }

    @Test
    void everyProfessionHasAtLeastTwoTemplates() {
        for (String profession : PROFESSIONS) {
            long n = TEMPLATES.stream()
                    .filter(t -> t.sources().contains(OfferSource.VILLAGER) && t.professions().contains("minecraft:" + profession))
                    .count();
            assertTrue(n >= 2, profession + " has only " + n + " templates");
        }
    }

    @Test
    void everyTierHasAtLeastThreeTemplates() {
        for (Tier tier : Tier.values()) {
            long n = TEMPLATES.stream().filter(t -> t.tier() == tier).count();
            assertTrue(n >= 3, tier + " has only " + n + " templates");
        }
    }

    @Test
    void everyObjectiveKindIsPresent() {
        List<MissionTemplate> board = TEMPLATES.stream().filter(t -> t.sources().contains(OfferSource.BOARD)).toList();
        assertTrue(board.size() >= 10, "only " + board.size() + " board templates");
        Set<ObjectiveKind> kinds = Set.copyOf(board.stream().map(MissionTemplate::kind).toList());
        for (ObjectiveKind k : ObjectiveKind.values()) assertTrue(kinds.contains(k), "no board template of kind " + k);
    }

    @Test
    void villagerTemplatesListProfessions() {
        for (MissionTemplate t : TEMPLATES) {
            if (t.sources().contains(OfferSource.VILLAGER)) assertFalse(t.professions().isEmpty(), t.id());
        }
    }

    @Test
    void visitAndBossTemplatesHaveCountOne() {
        for (MissionTemplate t : TEMPLATES) {
            if (t.kind() == ObjectiveKind.VISIT || t.kind() == ObjectiveKind.KILL_BOSS) {
                assertEquals(1, t.count().min(), t.id());
                assertEquals(1, t.count().max(), t.id());
            }
        }
    }

    @Test
    void bossTemplatesAreLegendaryBoardOnlyAndCoverTheFourBosses() {
        List<MissionTemplate> bosses = TEMPLATES.stream().filter(t -> t.kind() == ObjectiveKind.KILL_BOSS).toList();
        assertEquals(Set.of("minecraft:ender_dragon", "minecraft:wither", "minecraft:warden", "minecraft:elder_guardian"),
                Set.copyOf(bosses.stream().map(MissionTemplate::target).toList()));
        for (MissionTemplate t : bosses) {
            assertEquals(Tier.LEGENDARY, t.tier(), t.id());
            assertEquals(Set.of(OfferSource.BOARD), t.sources(), t.id());
            assertEquals(1, t.count().min(), t.id());
            assertEquals(1, t.count().max(), t.id());
        }
    }

    @Test
    void legendaryTemplatesAreBoardOnly() {
        for (MissionTemplate t : TEMPLATES) {
            if (t.tier() == Tier.LEGENDARY) assertEquals(Set.of(OfferSource.BOARD), t.sources(), t.id());
        }
    }

    @Test
    void languageFilesHaveIdenticalKeys() throws IOException {
        Set<String> en = keys("en_us.json");
        Set<String> pt = keys("pt_br.json");
        Set<String> onlyEn = new java.util.TreeSet<>(en);
        onlyEn.removeAll(pt);
        Set<String> onlyPt = new java.util.TreeSet<>(pt);
        onlyPt.removeAll(en);
        assertEquals(Set.of(), onlyEn, "keys missing from pt_br");
        assertEquals(Set.of(), onlyPt, "keys missing from en_us");
    }

    /**
     * Minecraft has no names for tags or structures, so every tag or structure target of a bundled template needs
     * its {@link TargetKeys} key in both language files. A VISIT target is a biome when vanilla has that biome
     * (biomes already have vanilla names); otherwise it must be a vanilla structure (or structure tag).
     */
    @Test
    void tagAndStructureTargetsAreTranslated() throws IOException {
        Set<String> en = keys("en_us.json");
        Set<String> pt = keys("pt_br.json");
        List<String> missing = new ArrayList<>();
        int checked = 0;
        for (MissionTemplate t : TEMPLATES) {
            boolean tag = t.target().startsWith("#");
            String id = tag ? t.target().substring(1) : t.target();
            String key;
            if (t.kind() == ObjectiveKind.VISIT) {
                boolean biome = vanillaData((tag ? "tags/worldgen/biome/" : "worldgen/biome/") + path(id));
                if (biome && !tag) continue; // vanilla biome.<ns>.<path>
                assertTrue(biome || vanillaData((tag ? "tags/worldgen/structure/" : "worldgen/structure/") + path(id)),
                        t.id() + ": VISIT target " + t.target() + " is neither a vanilla biome nor a vanilla structure");
                key = tag ? TargetKeys.tag(TargetKeys.tagRegistry(t.kind(), biome), id) : TargetKeys.structure(id);
            } else if (tag) {
                key = TargetKeys.tag(TargetKeys.tagRegistry(t.kind(), false), id);
            } else {
                continue; // items, blocks and entities have vanilla names
            }
            checked++;
            if (!en.contains(key)) missing.add("en_us " + key + " (" + t.id() + ")");
            if (!pt.contains(key)) missing.add("pt_br " + key + " (" + t.id() + ")");
        }
        assertEquals(List.of(), missing);
        assertTrue(checked >= 20, "only " + checked + " tag/structure targets checked");
    }

    @Test
    void targetKeysFormat() {
        assertEquals("vpmissions.tag.block.minecraft.iron_ores", TargetKeys.tag(TargetKeys.BLOCK, "minecraft:iron_ores"));
        assertEquals("vpmissions.tag.structure.minecraft.village", TargetKeys.tag(TargetKeys.STRUCTURE, "minecraft:village"));
        assertEquals("vpmissions.structure.minecraft.ancient_city", TargetKeys.structure("minecraft:ancient_city"));
        assertEquals("vpmissions.structure.mymod.ruins.big", TargetKeys.structure("mymod:ruins/big"));
    }

    private static String path(String id) {
        return id.substring(id.indexOf(':') + 1);
    }

    /** True when the Minecraft jar on the test classpath has {@code data/minecraft/<rel>.json}. */
    private static boolean vanillaData(String rel) {
        return BundledTemplatesTest.class.getClassLoader().getResource("data/minecraft/" + rel + ".json") != null;
    }

    @Test
    void configKeysAreTranslated() throws IOException {
        Set<String> en = keys("en_us.json");
        for (String key : List.of("boardOfferCount", "offerRefreshDays", "xpMultiplier", "maxHistory", "ignorePlayerPlaced",
                "enableBossMissions", "bossParticipationRadius", "hudEnabled", "hudAnchor", "hudOffsetX", "hudOffsetY",
                "hudCompact", "hudMaxLines", "hudShowTitle")) {
            assertTrue(en.contains("vpmissions.config." + key), key);
        }
    }

    private static Set<String> keys(String file) throws IOException {
        JsonObject o = JsonParser.parseString(Files.readString(LANG.resolve(file), StandardCharsets.UTF_8)).getAsJsonObject();
        return o.keySet();
    }
}
