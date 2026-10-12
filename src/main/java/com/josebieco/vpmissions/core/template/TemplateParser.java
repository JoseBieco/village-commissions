package com.josebieco.vpmissions.core.template;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.josebieco.vpmissions.core.model.*;
import java.util.LinkedHashSet;
import java.util.Set;

/** Parses spec section 5 mission templates. Never throws: problems become {@link ParseResult.Error}. */
public final class TemplateParser {
    private TemplateParser() {}

    private static final class Invalid extends RuntimeException {
        Invalid(String m) { super(m, null, false, false); }
    }

    public static ParseResult parse(String id, JsonObject json) {
        try {
            return new ParseResult.Ok(doParse(id, json));
        } catch (Invalid e) {
            return new ParseResult.Error(id, e.getMessage());
        } catch (RuntimeException e) {
            return new ParseResult.Error(id, "malformed template: " + e.getMessage());
        }
    }

    private static MissionTemplate doParse(String id, JsonObject json) {
        if (json == null) throw new Invalid("template is empty");
        JsonObject obj = object(json, "objective");
        String type = string(obj, "type", "objective.type");
        ObjectiveKind kind = ObjectiveKind.byId(type);
        if (kind == null) throw new Invalid("unknown objective type '" + type + "'");
        String target = string(obj, "target", "objective.target");
        IntRange count = range(obj, "count", "objective.count");

        String tierId = string(json, "tier", "tier");
        Tier tier = Tier.byId(tierId);
        if (tier == null) throw new Invalid("unknown tier '" + tierId + "'");

        Set<OfferSource> sources = new LinkedHashSet<>();
        if (json.has("sources")) {
            for (JsonElement e : array(json, "sources")) {
                String s = str(e, "sources");
                switch (s) {
                    case "board" -> sources.add(OfferSource.BOARD);
                    case "villager" -> sources.add(OfferSource.VILLAGER);
                    default -> throw new Invalid("unknown source '" + s + "'");
                }
            }
            if (sources.isEmpty()) throw new Invalid("'sources' must not be empty");
        } else {
            sources.add(OfferSource.BOARD);
        }

        Set<String> professions = new LinkedHashSet<>();
        if (json.has("professions")) {
            for (JsonElement e : array(json, "professions")) professions.add(str(e, "professions"));
        }
        if (sources.contains(OfferSource.VILLAGER) && professions.isEmpty()) {
            throw new Invalid("sources contains 'villager' but 'professions' is missing or empty");
        }

        Rank minRank = Rank.minimumFor(tier);
        if (json.has("min_rank")) {
            String r = string(json, "min_rank", "min_rank");
            minRank = Rank.byId(r);
            if (minRank == null) throw new Invalid("unknown min_rank '" + r + "'");
        }

        int weight = 10;
        if (json.has("weight")) {
            weight = integer(json.get("weight"), "weight");
            if (weight <= 0) throw new Invalid("weight must be > 0, was " + weight);
        }

        IntRange timeLimit = json.has("time_limit_days") ? range(json, "time_limit_days", "time_limit_days") : null;

        IntRange xp = null;
        String loot = "vpmissions:rewards/" + tier.id();
        if (json.has("rewards")) {
            JsonObject rewards = object(json, "rewards");
            if (rewards.has("xp")) xp = range(rewards, "xp", "rewards.xp");
            if (rewards.has("loot_table")) loot = string(rewards, "loot_table", "rewards.loot_table");
        }

        return new MissionTemplate(id, kind, target, count, tier, Set.copyOf(sources), Set.copyOf(professions),
                minRank, weight, timeLimit, xp, loot);
    }

    private static JsonObject object(JsonObject parent, String key) {
        JsonElement e = parent.get(key);
        if (e == null || e.isJsonNull()) throw new Invalid("missing required field '" + key + "'");
        if (!e.isJsonObject()) throw new Invalid("'" + key + "' must be an object");
        return e.getAsJsonObject();
    }

    private static JsonArray array(JsonObject parent, String key) {
        JsonElement e = parent.get(key);
        if (e == null || !e.isJsonArray()) throw new Invalid("'" + key + "' must be an array");
        return e.getAsJsonArray();
    }

    private static String string(JsonObject parent, String key, String path) {
        JsonElement e = parent.get(key);
        if (e == null || e.isJsonNull()) throw new Invalid("missing required field '" + path + "'");
        return str(e, path);
    }

    private static String str(JsonElement e, String path) {
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) throw new Invalid("'" + path + "' must be a string");
        return e.getAsString();
    }

    private static int integer(JsonElement e, String path) {
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) {
            throw new Invalid("'" + path + "' must be an integer");
        }
        double d = e.getAsDouble();
        if (d != Math.rint(d) || Math.abs(d) > Integer.MAX_VALUE) throw new Invalid("'" + path + "' must be an integer");
        return (int) d;
    }

    private static IntRange range(JsonObject parent, String key, String path) {
        JsonElement e = parent.get(key);
        if (e == null || e.isJsonNull()) throw new Invalid("missing required field '" + path + "'");
        if (!e.isJsonObject()) throw new Invalid("'" + path + "' must be an object with min and max");
        JsonObject o = e.getAsJsonObject();
        if (!o.has("min") || !o.has("max")) throw new Invalid("'" + path + "' needs both min and max");
        int min = integer(o.get("min"), path + ".min");
        int max = integer(o.get("max"), path + ".max");
        if (min > max) throw new Invalid("'" + path + "' has min > max (" + min + " > " + max + ")");
        if (min < 0) throw new Invalid("'" + path + "' must not be negative");
        return new IntRange(min, max);
    }
}
