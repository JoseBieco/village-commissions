package com.josebieco.vpmissions.core.json;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.josebieco.vpmissions.core.model.*;
import com.josebieco.vpmissions.core.state.MissionStats;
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

    /** Thrown by the readers when the JSON is unusable; the message names the offending field. */
    public static final class CoreJsonException extends RuntimeException {
        public CoreJsonException(String message) { super(message); }
        public CoreJsonException(String message, Throwable cause) { super(message, cause); }
    }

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
        o.add("stats", writeStats(s.stats()));
        return o;
    }

    /** The lifetime counters alone (the {@code stats} object of the state; also sent to the client in SyncRank). */
    public static JsonObject writeStats(MissionStats st) {
        JsonObject byStatus = new JsonObject();
        for (MissionStatus s : MissionStatus.values()) byStatus.addProperty(statusId(s), st.byStatus(s));
        JsonObject byKind = new JsonObject();
        for (ObjectiveKind k : ObjectiveKind.values()) byKind.addProperty(k.id(), st.completedByKind(k));
        JsonObject bosses = new JsonObject();
        for (Map.Entry<String, Integer> e : st.bossesKilled().entrySet()) bosses.addProperty(e.getKey(), e.getValue());
        JsonObject stats = new JsonObject();
        stats.add("byStatus", byStatus);
        stats.add("completedByKind", byKind);
        stats.add("bossesKilled", bosses);
        return stats;
    }

    /**
     * Tolerant read of {@link #writeStats}: a missing / non-object root or sub-object gives zeros, invalid numbers
     * become 0 and unknown keys are skipped, each with a WARNING. Never throws.
     */
    public static MissionStats readStats(JsonElement root) {
        MissionStats st = new MissionStats();
        if (root == null || !root.isJsonObject()) {
            LOG.warning("Mission stats are not a JSON object; using zeros");
            return st;
        }
        readStatsInto(root.getAsJsonObject(), st);
        return st;
    }

    private static void readStatsInto(JsonObject stats, MissionStats st) {
        for (Map.Entry<String, JsonElement> e : subObject(stats, "byStatus").entrySet()) {
            MissionStatus s = statusById(e.getKey());
            if (s == null) { LOG.warning("Skipping unknown stats.byStatus key: " + e.getKey()); continue; }
            st.setByStatus(s, lenientInt(e.getValue(), "stats.byStatus." + e.getKey()));
        }
        for (Map.Entry<String, JsonElement> e : subObject(stats, "completedByKind").entrySet()) {
            ObjectiveKind k = ObjectiveKind.byId(e.getKey());
            if (k == null) { LOG.warning("Skipping unknown stats.completedByKind key: " + e.getKey()); continue; }
            st.setCompletedByKind(k, lenientInt(e.getValue(), "stats.completedByKind." + e.getKey()));
        }
        for (Map.Entry<String, JsonElement> e : subObject(stats, "bossesKilled").entrySet())
            st.bossesKilled().put(e.getKey(), lenientInt(e.getValue(), "stats.bossesKilled." + e.getKey()));
    }

    /** Same as {@link #readState(JsonObject)} but throws {@link CoreJsonException} if the root is not a JSON object. */
    public static PlayerMissionState readState(JsonElement root) {
        if (root == null || !root.isJsonObject()) throw new CoreJsonException("state root is not a JSON object");
        return readState(root.getAsJsonObject());
    }

    /**
     * Tolerant read of a persisted player state. Contract:
     * <ul>
     * <li>Unknown or missing schema version: WARNING logged and an EMPTY state is returned. Callers must not
     * persist that empty state over the stored data (keep the raw string).</li>
     * <li>Each active/history instance that fails to read is skipped with a WARNING naming index and reason.</li>
     * <li>Missing or invalid stats counters and rankPoints default to 0 (unknown keys skipped with a warning).</li>
     * <li>{@link CoreJsonException} only when the root itself is unusable (null / not an object).</li>
     * </ul>
     */
    public static PlayerMissionState readState(JsonObject o) {
        if (o == null) throw new CoreJsonException("state root is null");
        int v = -1;
        try {
            if (o.has("v")) v = o.get("v").getAsInt();
        } catch (RuntimeException e) {
            v = -1;
        }
        if (v != SCHEMA_VERSION) {
            LOG.warning("Unknown mission state schema version " + (v < 0 ? "(missing)" : v) + "; using empty state");
            return new PlayerMissionState();
        }
        List<MissionInstance> active = readInstances(o, "active");
        List<MissionInstance> history = readInstances(o, "history");
        int rankPoints = o.has("rankPoints") ? lenientInt(o.get("rankPoints"), "rankPoints") : 0;
        PlayerMissionState s = new PlayerMissionState(active, history, rankPoints);

        readStatsInto(subObject(o, "stats"), s.stats());
        return s;
    }

    private static List<MissionInstance> readInstances(JsonObject o, String key) {
        List<MissionInstance> out = new ArrayList<>();
        if (!o.has(key)) return out;
        if (!o.get(key).isJsonArray()) {
            LOG.warning("Ignoring non-array '" + key + "' in mission state");
            return out;
        }
        int i = 0;
        for (JsonElement e : o.getAsJsonArray(key)) {
            try {
                if (!e.isJsonObject()) throw new CoreJsonException("entry is not a JSON object");
                out.add(readInstance(e.getAsJsonObject()));
            } catch (CoreJsonException ex) {
                LOG.warning("Skipping " + key + "[" + i + "]: " + ex.getMessage());
            }
            i++;
        }
        return out;
    }

    private static JsonObject subObject(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonObject() ? o.getAsJsonObject(key) : new JsonObject();
    }

    private static int lenientInt(JsonElement e, String name) {
        try {
            return e.getAsInt();
        } catch (RuntimeException ex) {
            LOG.warning("Invalid number for " + name + "; using 0");
            return 0;
        }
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

    /** Fail-fast read: throws {@link CoreJsonException} on any invalid input. */
    public static MissionOffer readOffer(JsonObject o) {
        return new MissionOffer(uuid(o, "offerId"), str(o, "templateId"), readObjective(obj(o, "objective")),
                tier(o, "tier"), readReward(obj(o, "reward")), lng(o, "timeLimitTicks"), rank(o, "requiredRank"));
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

    /** Fail-fast read: throws {@link CoreJsonException} on any invalid input. */
    public static MissionInstance readInstance(JsonObject o) {
        MissionInstance m = new MissionInstance(uuid(o, "id"), str(o, "templateId"),
                readObjective(obj(o, "objective")), tier(o, "tier"), readReward(obj(o, "reward")),
                readIssuer(obj(o, "issuer")), lng(o, "acceptedAtGameTime"), optLong(o, "deadlineGameTime"));
        m.setProgress(integer(o, "progress"));
        String st = str(o, "status");
        MissionStatus status = statusById(st);
        if (status == null) throw new CoreJsonException("unknown status: " + st);
        m.setStatus(status);
        m.setClosedAtGameTime(optLong(o, "closedAtGameTime"));
        m.setClosedAtEpochMillis(optLong(o, "closedAtEpochMillis"));
        if (o.has("closedLocation")) {
            JsonObject l = obj(o, "closedLocation");
            m.setClosedLocation(new Location(str(l, "dimension"), lng(l, "packedPos"), str(l, "biome")));
        }
        if (o.has("rewardsGranted")) {
            JsonObject r = obj(o, "rewardsGranted");
            List<ItemReward> items = new ArrayList<>();
            for (JsonElement e : arr(r, "items")) {
                if (!e.isJsonObject()) throw new CoreJsonException("rewardsGranted.items entry is not an object");
                JsonObject io = e.getAsJsonObject();
                items.add(new ItemReward(str(io, "itemId"), integer(io, "count")));
            }
            m.setRewardsGranted(new GrantedRewards(integer(r, "xp"), items));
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
        String k = str(o, "kind");
        ObjectiveKind kind = ObjectiveKind.byId(k);
        if (kind == null) throw new CoreJsonException("unknown objective kind: " + k);
        return new ObjectiveSpec(kind, str(o, "target"), integer(o, "count"));
    }

    private static JsonObject writeReward(RewardSpec r) {
        JsonObject o = new JsonObject();
        o.addProperty("xp", r.xp());
        o.addProperty("lootTable", r.lootTable());
        return o;
    }

    private static RewardSpec readReward(JsonObject o) {
        return new RewardSpec(integer(o, "xp"), str(o, "lootTable"));
    }

    /** Issuer as JSON (also the wire form of an issuer in network payloads). */
    public static JsonObject writeIssuer(Issuer i) {
        JsonObject o = new JsonObject();
        o.addProperty("type", i.type().name().toLowerCase(Locale.ROOT));
        o.addProperty("dimension", i.dimension());
        o.addProperty("packedPos", i.packedPos());
        if (i.villagerUuid() != null) o.addProperty("villagerUuid", i.villagerUuid().toString());
        if (i.villagerName() != null) o.addProperty("villagerName", i.villagerName());
        if (i.profession() != null) o.addProperty("profession", i.profession());
        return o;
    }

    /** Fail-fast read: throws {@link CoreJsonException} on any invalid input. */
    public static Issuer readIssuer(JsonObject o) {
        String t = str(o, "type");
        IssuerType type = null;
        for (IssuerType it : IssuerType.values()) if (it.name().toLowerCase(Locale.ROOT).equals(t)) type = it;
        if (type == null) throw new CoreJsonException("unknown issuer type: " + t);
        return new Issuer(type, str(o, "dimension"), lng(o, "packedPos"),
                o.has("villagerUuid") ? uuid(o, "villagerUuid") : null,
                o.has("villagerName") ? str(o, "villagerName") : null,
                o.has("profession") ? str(o, "profession") : null);
    }

    // ---- strict field accessors (every failure becomes a CoreJsonException naming the field) ----

    private static JsonElement req(JsonObject o, String key) {
        JsonElement e = o.get(key);
        if (e == null || e.isJsonNull()) throw new CoreJsonException("missing field: " + key);
        return e;
    }

    private static String str(JsonObject o, String key) {
        JsonElement e = req(o, key);
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) throw new CoreJsonException("field not a string: " + key);
        return e.getAsString();
    }

    private static int integer(JsonObject o, String key) {
        JsonElement e = req(o, key);
        try {
            return e.getAsInt();
        } catch (RuntimeException ex) {
            throw new CoreJsonException("field not an int: " + key, ex);
        }
    }

    private static long lng(JsonObject o, String key) {
        JsonElement e = req(o, key);
        try {
            return e.getAsLong();
        } catch (RuntimeException ex) {
            throw new CoreJsonException("field not a long: " + key, ex);
        }
    }

    private static UUID uuid(JsonObject o, String key) {
        String s = str(o, key);
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            throw new CoreJsonException("field not a UUID: " + key, e);
        }
    }

    private static JsonObject obj(JsonObject o, String key) {
        JsonElement e = req(o, key);
        if (!e.isJsonObject()) throw new CoreJsonException("field not an object: " + key);
        return e.getAsJsonObject();
    }

    private static JsonArray arr(JsonObject o, String key) {
        JsonElement e = req(o, key);
        if (!e.isJsonArray()) throw new CoreJsonException("field not an array: " + key);
        return e.getAsJsonArray();
    }

    private static Tier tier(JsonObject o, String key) {
        String id = str(o, key);
        Tier t = Tier.byId(id);
        if (t == null) throw new CoreJsonException("unknown tier: " + id);
        return t;
    }

    private static Rank rank(JsonObject o, String key) {
        String id = str(o, key);
        Rank r = Rank.byId(id);
        if (r == null) throw new CoreJsonException("unknown rank: " + id);
        return r;
    }

    private static Long optLong(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? Long.valueOf(lng(o, key)) : null;
    }

    private static String statusId(MissionStatus s) { return s.name().toLowerCase(Locale.ROOT); }

    private static MissionStatus statusById(String id) {
        for (MissionStatus s : MissionStatus.values()) if (statusId(s).equals(id)) return s;
        return null;
    }
}
