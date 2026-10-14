package com.josebieco.vpmissions.mc.service;

import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.ObjectiveSpec;
import com.josebieco.vpmissions.core.model.TargetKeys;
import com.josebieco.vpmissions.mc.net.payloads.HistoryFilter;
import com.josebieco.vpmissions.mc.net.payloads.HistoryPage;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * The journal's history pages: status filter, then a text search on the objective target, then pages of
 * {@link HistoryPage#PAGE_SIZE}. Ruling R8': the search is case-insensitive and matches the target id or its name in
 * the server's current {@link Language}: en_us on a dedicated server, the host's selected client language on an
 * integrated server (LanguageManager injects it into the shared JVM). So "iron ore" finds {@code minecraft:iron_ore}
 * on an English server.
 */
public final class HistoryQuery {
    private HistoryQuery() {}

    /** {@code page} is the page served: the requested one clamped to [0, last]. */
    public record Page(List<MissionInstance> entries, int page, int totalCount) {}

    /** @param history most recent first; the order is kept */
    public static Page page(Collection<MissionInstance> history, HistoryFilter filter, String query, int page) {
        String needle = query.strip().toLowerCase(Locale.ROOT);
        List<MissionInstance> matching = new ArrayList<>();
        for (MissionInstance m : history) {
            if (filter.matches(m.getStatus()) && (needle.isEmpty() || matches(m.getObjective(), needle))) matching.add(m);
        }
        int pages = Math.max(1, (matching.size() + HistoryPage.PAGE_SIZE - 1) / HistoryPage.PAGE_SIZE);
        int served = Math.clamp(page, 0, pages - 1);
        int from = served * HistoryPage.PAGE_SIZE;
        int to = Math.min(matching.size(), from + HistoryPage.PAGE_SIZE);
        return new Page(List.copyOf(matching.subList(from, to)), served, matching.size());
    }

    private static boolean matches(ObjectiveSpec objective, String needle) {
        for (String name : searchableNames(objective.target())) {
            if (name.toLowerCase(Locale.ROOT).contains(needle)) return true;
        }
        return false;
    }

    /**
     * The target as written ("ns:path" or "#ns:tag") plus every name (current Language) it has as an item, block,
     * entity, biome or structure; tags and structures use the same {@link TargetKeys} translations as the client.
     */
    private static List<String> searchableNames(String target) {
        List<String> names = new ArrayList<>();
        names.add(target);
        boolean tag = target.startsWith("#");
        Identifier id = Identifier.tryParse(tag ? target.substring(1) : target);
        if (id == null) return names;
        Language lang = Language.getInstance();
        if (tag) {
            for (String registry : new String[] {TargetKeys.ITEM, TargetKeys.BLOCK, TargetKeys.ENTITY_TYPE, TargetKeys.BIOME,
                    TargetKeys.STRUCTURE}) {
                addTranslation(lang, TargetKeys.tag(registry, id.toString()), names);
            }
            return names;
        }
        if (BuiltInRegistries.ITEM.containsKey(id)) {
            names.add(new ItemStack(BuiltInRegistries.ITEM.getValue(id)).getHoverName().getString());
        }
        if (BuiltInRegistries.BLOCK.containsKey(id)) names.add(BuiltInRegistries.BLOCK.getValue(id).getName().getString());
        if (BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
            names.add(BuiltInRegistries.ENTITY_TYPE.getValue(id).getDescription().getString());
        }
        addTranslation(lang, id.toLanguageKey("biome"), names);
        addTranslation(lang, TargetKeys.structure(id.toString()), names);
        return names;
    }

    private static void addTranslation(Language lang, String key, List<String> names) {
        if (lang.has(key)) names.add(lang.getOrDefault(key));
    }
}
