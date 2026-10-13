package com.josebieco.vpmissions.mc.service;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.josebieco.vpmissions.VpMissions;
import com.mojang.serialization.JsonOps;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jspecify.annotations.Nullable;

/**
 * The items a loot table can give, for the board screen preview (R6; the client has no loot tables, api-notes §11).
 * The loaded table is encoded back to JSON with its codec and walked: {@code item} entries, {@code tag} entries
 * (expanded) and nested {@code loot_table} references (followed a few levels deep). Conditions and weights are
 * ignored: it lists what is possible, not what is likely.
 */
public final class LootPreview {
    private static final int MAX_DEPTH = 4;

    private LootPreview() {}

    /** Distinct item ids in first-seen order; empty for an unknown or invalid table id. */
    public static List<String> possibleItems(MinecraftServer server, String lootTableId) {
        Identifier id = Identifier.tryParse(lootTableId);
        if (id == null) return List.of();
        Set<String> items = new LinkedHashSet<>();
        collect(server, id, items, new HashSet<>(), 0);
        return List.copyOf(items);
    }

    private static void collect(MinecraftServer server, Identifier id, Set<String> items, Set<Identifier> visited, int depth) {
        if (depth > MAX_DEPTH || !visited.add(id)) return;
        LootTable table = server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
        if (table == LootTable.EMPTY) return;
        LootTable.DIRECT_CODEC.encodeStart(server.registryAccess().createSerializationContext(JsonOps.INSTANCE), table)
                .resultOrPartial(err -> VpMissions.LOGGER.debug("Loot preview of {}: {}", id, err))
                .ifPresent(json -> walk(server, json, items, visited, depth));
    }

    private static void walk(MinecraftServer server, JsonElement e, Set<String> items, Set<Identifier> visited, int depth) {
        if (e.isJsonArray()) {
            for (JsonElement child : e.getAsJsonArray()) walk(server, child, items, visited, depth);
            return;
        }
        if (!e.isJsonObject()) return;
        JsonObject o = e.getAsJsonObject();
        String type = string(o, "type");
        if (type != null) {
            switch (type.startsWith("minecraft:") ? type.substring("minecraft:".length()) : type) {
                case "item" -> addItem(string(o, "name"), items);
                case "tag" -> addItems(o.get("items"), items);
                case "loot_table" -> {
                    String ref = string(o, "value");
                    Identifier nested = ref == null || ref.startsWith("#") ? null : Identifier.tryParse(ref);
                    if (nested != null) collect(server, nested, items, visited, depth + 1);
                }
                default -> {}
            }
        }
        for (Map.Entry<String, JsonElement> child : o.entrySet()) walk(server, child.getValue(), items, visited, depth);
    }

    /** A holder set of items: "#tag", "ns:item" or a list of item ids. */
    private static void addItems(@Nullable JsonElement set, Set<String> items) {
        if (set == null) return;
        if (set.isJsonArray()) {
            for (JsonElement e : set.getAsJsonArray()) if (e.isJsonPrimitive()) addItem(e.getAsString(), items);
            return;
        }
        if (!set.isJsonPrimitive()) return;
        String s = set.getAsString();
        if (!s.startsWith("#")) {
            addItem(s, items);
            return;
        }
        Identifier tag = Identifier.tryParse(s.substring(1));
        if (tag == null) return;
        for (Holder<Item> item : BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, tag))) {
            item.unwrapKey().ifPresent(k -> items.add(k.identifier().toString()));
        }
    }

    private static void addItem(@Nullable String id, Set<String> items) {
        Identifier parsed = id == null ? null : Identifier.tryParse(id);
        if (parsed != null && BuiltInRegistries.ITEM.containsKey(parsed)) items.add(parsed.toString());
    }

    private static @Nullable String string(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() ? e.getAsString() : null;
    }
}
