package com.josebieco.vpmissions.core.json;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.josebieco.vpmissions.core.model.*;
import com.josebieco.vpmissions.core.state.PlayerMissionState;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * JSON (de)serialization of the core model. Persistence and networking store/send this JSON as a string.
 * Enums are written by id (lowercase), UUIDs as strings, nullable fields are omitted when null.
 */
public final class CoreJson {
    public static final int SCHEMA_VERSION = 1;
    private static final Logger LOG = Logger.getLogger("vpmissions");

    private CoreJson() {}

    // ---- state ----

    public static JsonObject write(PlayerMissionState s) {
        JsonObject o = new JsonObject();
        o.addProperty("v", SCHEMA_VERSION);
        o.addProperty("rankPoints", s.rankPoints());
        JsonArray active = new JsonArray();
        for (MissionInstance m : s.active()) active.add(write(m));
        o.add("active", active);
        JsonArray history = new JsonArray(); // most recent first
        for (MissionInstance m : s.history()) history.add(write(m));
        o.add("history", history);

        JsonObject byStatus = new JsonObject();
        for (MissionStatus st : MissionStatus.values()) byStatus.addProperty(statusId(st), s.stats().byStatus(st));
        JsonObject byKind = new JsonObject();
        for (ObjectiveKind k : ObjectiveKind.values()) byKind.addProperty(k.id(), s.stats().completedByKind(k));
        JsonObject bosses = new JsonObject();
        for (Map.Entry<String, Integer> e : s.stats().bossesKilled().entrySet()) bosses.addProperty(e.getKey(), e.getValue());
        JsonObject stats = new JsonObject();
        stats.add("byStatus", byStatus);
        stats.add("completedByKind", byKind);
        stats.add("bossesKilled", bosses);
        o.add("stats", stats);
        return o;
    }

    /** Unknown or missing schema version yields an empty state (logged); never throws for that reason. */
    public static PlayerMissionState readState(JsonObject o) {
        int v = o.has("v") ? o.get("v").getAsInt() : -1;
        if (v != SCHEMA_VERSION) {
            LOG.warning("Unknown mission state schema version " + (v < 0 ? "(missing)" : v) + "; using empty state");
            return new PlayerMissionState();
        }
        List<MissionInstance> active = new ArrayList<>();
        for (JsonElement e : o.getAsJsonArray("active")) active.add(readInstance(e.getAsJsonObject()));
        List<MissionInstance> history = new ArrayList<>();
        for (JsonElement e : o.getAsJsonArray("history")) history.add(readInstance(e.getAsJsonObject()));
        PlayerMissionState s = new PlayerMissionState(active, history, o.get("rankPoints").getAsInt());

        JsonObject stats = o.getAsJsonObject("stats");
        for (Map.Entry<String, JsonElement> e : stats.getAsJsonObject("byStatus").entrySet()) {
            MissionStatus st = statusById(e.getKey());
            if (st != null) s.stats().setByStatus(st, e.getValue().getAsInt());
        }
        for (Map.Entry<String, JsonElement> e : stats.getAsJsonObject("completedByKind").entrySet()) {
            ObjectiveKind k = ObjectiveKind.byId(e.getKey());
            if (k != null) s.stats().setCompletedByKind(k, e.getValue().getAsInt());
        }
        for (Map.Entry<String, JsonElement> e : stats.getAsJsonObject("bossesKilled").entrySet())
            s.stats().bossesKilled().put(e.getKey(), e.getValue().getAsInt());
        return s;
    }

    // ---- offer ----

    public static JsonObject write(MissionOffer m) {
        JsonObject o = new JsonObject();
        o.addProperty("offerId", m.offerId().toString());
        o.addProperty("templateId", m.templateId());
        o.add("objective", writeObjective(m.objective()));
        o.addProperty("tier", m.tier().id());
        o.add("reward", writeReward(m.reward()));
        o.addProperty("timeLimitTicks", m.timeLimitTicks());
        o.addProperty("requiredRank", m.requiredRank().id());
        return o;
    }

    public static MissionOffer readOffer(JsonObject o) {
        return new MissionOffer(UUID.fromString(o.get("offerId").getAsString()), o.get("templateId").getAsString(),
                readObjective(o.getAsJsonObject("objective")), Tier.byId(o.get("tier").getAsString()),
                readReward(o.getAsJsonObject("reward")), o.get("timeLimitTicks").getAsLong(),
                Rank.byId(o.get("requiredRank").getAsString()));
    }

    // ---- instance ----

    public static JsonObject write(MissionInstance m) {
        JsonObject o = new JsonObject();
        o.addProperty("id", m.getId().toString());
        o.addProperty("templateId", m.getTemplateId());
        o.add("objective", writeObjective(m.getObjective()));
        o.addProperty("progress", m.getProgress());
        o.addProperty("status", statusId(m.getStatus()));
        o.addProperty("tier", m.getTier().id());
        o.add("reward", writeReward(m.getRewardSpec()));
        o.add("issuer", writeIssuer(m.getIssuer()));
        o.addProperty("acceptedAtGameTime", m.getAcceptedAtGameTime());
        if (m.getDeadlineGameTime() != null) o.addProperty("deadlineGameTime", m.getDeadlineGameTime());
        if (m.getClosedAtGameTime() != null) o.addProperty("closedAtGameTime", m.getClosedAtGameTime());
        if (m.getClosedAtEpochMillis() != null) o.addProperty("closedAtEpochMillis", m.getClosedAtEpochMillis());
        Location loc = m.getClosedLocation();
        if (loc != null) {
            JsonObject l = new JsonObject();
            l.addProperty("dimension", loc.dimension());
            l.addProperty("packedPos", loc.packedPos());
            l.addProperty("biome", loc.biome());
            o.add("closedLocation", l);
        }
        GrantedRewards g = m.getRewardsGranted();
        if (g != null) {
            JsonObject r = new JsonObject();
            r.addProperty("xp", g.xp());
            JsonArray items = new JsonArray();
            for (ItemReward i : g.items()) {
                JsonObject io = new JsonObject();
                io.addProperty("itemId", i.itemId());
                io.addProperty("count", i.count());
                items.add(io);
            }
            r.add("items", items);
            o.add("rewardsGranted", r);
        }
        return o;
    }

    public static MissionInstance readInstance(JsonObject o) {
        MissionInstance m = new MissionInstance(UUID.fromString(o.get("id").getAsString()),
                o.get("templateId").getAsString(), readObjective(o.getAsJsonObject("objective")),
                Tier.byId(o.get("tier").getAsString()), readReward(o.getAsJsonObject("reward")),
                readIssuer(o.getAsJsonObject("issuer")), o.get("acceptedAtGameTime").getAsLong(),
                optLong(o, "deadlineGameTime"));
        m.setProgress(o.get("progress").getAsInt());
        m.setStatus(statusById(o.get("status").getAsString()));
        m.setClosedAtGameTime(optLong(o, "closedAtGameTime"));
        m.setClosedAtEpochMillis(optLong(o, "closedAtEpochMillis"));
        if (o.has("closedLocation")) {
            JsonObject l = o.getAsJsonObject("closedLocation");
            m.setClosedLocation(new Location(l.get("dimension").getAsString(), l.get("packedPos").getAsLong(),
                    l.get("biome").getAsString()));
        }
        if (o.has("rewardsGranted")) {
            JsonObject r = o.getAsJsonObject("rewardsGranted");
            List<ItemReward> items = new ArrayList<>();
            for (JsonElement e : r.getAsJsonArray("items")) {
                JsonObject io = e.getAsJsonObject();
                items.add(new ItemReward(io.get("itemId").getAsString(), io.get("count").getAsInt()));
            }
            m.setRewardsGranted(new GrantedRewards(r.get("xp").getAsInt(), items));
        }
        return m;
    }

    // ---- parts ----

    private static JsonObject writeObjective(ObjectiveSpec s) {
        JsonObject o = new JsonObject();
        o.addProperty("kind", s.kind().id());
        o.addProperty("target", s.target());
        o.addProperty("count", s.count());
        return o;
    }

    private static ObjectiveSpec readObjective(JsonObject o) {
        return new ObjectiveSpec(ObjectiveKind.byId(o.get("kind").getAsString()), o.get("target").getAsString(),
                o.get("count").getAsInt());
    }

    private static JsonObject writeReward(RewardSpec r) {
        JsonObject o = new JsonObject();
        o.addProperty("xp", r.xp());
        o.addProperty("lootTable", r.lootTable());
        return o;
    }

    private static RewardSpec readReward(JsonObject o) {
        return new RewardSpec(o.get("xp").getAsInt(), o.get("lootTable").getAsString());
    }

    private static JsonObject writeIssuer(Issuer i) {
        JsonObject o = new JsonObject();
        o.addProperty("type", i.type().name().toLowerCase(Locale.ROOT));
        o.addProperty("dimension", i.dimension());
        o.addProperty("packedPos", i.packedPos());
        if (i.villagerUuid() != null) o.addProperty("villagerUuid", i.villagerUuid().toString());
        if (i.villagerName() != null) o.addProperty("villagerName", i.villagerName());
        if (i.profession() != null) o.addProperty("profession", i.profession());
        return o;
    }

    private static Issuer readIssuer(JsonObject o) {
        return new Issuer(IssuerType.valueOf(o.get("type").getAsString().toUpperCase(Locale.ROOT)),
                o.get("dimension").getAsString(), o.get("packedPos").getAsLong(),
                o.has("villagerUuid") ? UUID.fromString(o.get("villagerUuid").getAsString()) : null,
                o.has("villagerName") ? o.get("villagerName").getAsString() : null,
                o.has("profession") ? o.get("profession").getAsString() : null);
    }

    private static Long optLong(JsonObject o, String key) {
        return o.has(key) ? o.get(key).getAsLong() : null;
    }

    private static String statusId(MissionStatus s) { return s.name().toLowerCase(Locale.ROOT); }

    private static MissionStatus statusById(String id) {
        for (MissionStatus s : MissionStatus.values()) if (statusId(s).equals(id)) return s;
        return null;
    }
}
