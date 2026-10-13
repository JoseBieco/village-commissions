package com.josebieco.vpmissions.mc.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.josebieco.vpmissions.VpMissions;
import com.josebieco.vpmissions.core.json.CoreJson;
import com.josebieco.vpmissions.core.state.PlayerMissionState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.StrictJsonParser;
import net.minecraftforge.common.capabilities.AutoRegisterCapability;
import org.jetbrains.annotations.Nullable;

/**
 * Player capability holding the {@link PlayerMissionState}, persisted as a CoreJson string. Copied to the new
 * player object on death and End return (see {@link Attachments}).
 *
 * <p>Ruling R12: if the stored string cannot be read (bad JSON, unknown schema version, unusable root), it is kept
 * verbatim and written back unchanged; the in-memory state is an empty placeholder. Once the player's state is
 * changed ({@link #markDirty()}), the new state is saved under {@link #KEY_STATE} and the unreadable string is
 * kept under {@link #KEY_UNREADABLE}.
 */
@AutoRegisterCapability
public final class PlayerMissionAttachment {
    public static final String KEY_STATE = "state";
    public static final String KEY_UNREADABLE = "unreadable_state";

    private PlayerMissionState state = new PlayerMissionState();
    /** Stored string that could not be read; never discarded. */
    @Nullable private String unreadableRaw;
    /** False while {@link #state} is only a placeholder for an unreadable save. */
    private boolean authoritative = true;

    public PlayerMissionState state() { return state; }

    /** The state was changed by game code: from now on it is what gets saved. */
    public void markDirty() { authoritative = true; }

    /** Admin reset: swaps in a new state (an unreadable stored string, if any, is still kept aside). */
    public void replaceState(PlayerMissionState fresh) {
        state = fresh;
        authoritative = true;
    }

    public void copyFrom(PlayerMissionAttachment other) {
        state = other.state;
        unreadableRaw = other.unreadableRaw;
        authoritative = other.authoritative;
    }

    public CompoundTag serialize() {
        CompoundTag tag = new CompoundTag();
        if (!authoritative) {
            tag.putString(KEY_STATE, unreadableRaw);
            return tag;
        }
        tag.putString(KEY_STATE, CoreJson.write(state).toString());
        if (unreadableRaw != null) tag.putString(KEY_UNREADABLE, unreadableRaw);
        return tag;
    }

    public void deserialize(CompoundTag tag) {
        state = new PlayerMissionState();
        unreadableRaw = tag.getString(KEY_UNREADABLE).orElse(null);
        authoritative = true;
        String raw = tag.getString(KEY_STATE).orElse(null);
        if (raw == null) return;
        try {
            JsonElement root = StrictJsonParser.parse(raw);
            if (root == null || !root.isJsonObject()) throw new CoreJson.CoreJsonException("state root is not a JSON object");
            int version = schemaVersion(root.getAsJsonObject());
            if (version != CoreJson.SCHEMA_VERSION) throw new CoreJson.CoreJsonException("unknown schema version " + version);
            state = CoreJson.readState(root.getAsJsonObject());
        } catch (RuntimeException e) { // CoreJsonException, JsonParseException, anything else: never lose the save
            VpMissions.LOGGER.warn("Unreadable mission data ({}); keeping the stored data untouched", e.getMessage());
            state = new PlayerMissionState();
            unreadableRaw = raw;
            authoritative = false;
        }
    }

    private static int schemaVersion(JsonObject o) {
        try {
            return o.has("v") ? o.get("v").getAsInt() : -1;
        } catch (RuntimeException e) {
            return -1;
        }
    }
}
