package com.josebieco.vpmissions.mc.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.josebieco.vpmissions.VpMissions;
import com.josebieco.vpmissions.core.json.CoreJson;
import com.josebieco.vpmissions.core.model.MissionOffer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.StrictJsonParser;
import net.minecraftforge.common.capabilities.AutoRegisterCapability;

/**
 * Villager capability: the villager's current offers and the refresh cycle they were generated for.
 * Offers are persisted as a CoreJson array string. If the stored offers cannot be read they are dropped and the
 * cycle reset to {@link #NO_CYCLE}, so they are regenerated (offers are derived data, unlike player state).
 */
@AutoRegisterCapability
public final class VillagerOffersAttachment {
    public static final long NO_CYCLE = -1L;
    private static final String KEY_OFFERS = "offers";
    private static final String KEY_CYCLE = "cycle";

    private List<MissionOffer> offers = List.of();
    private long cycle = NO_CYCLE;

    public List<MissionOffer> offers() { return offers; }

    public long cycle() { return cycle; }

    public void set(List<MissionOffer> offers, long cycle) {
        this.offers = List.copyOf(offers);
        this.cycle = cycle;
    }

    public CompoundTag serialize() {
        CompoundTag tag = new CompoundTag();
        JsonArray array = new JsonArray();
        for (MissionOffer o : offers) array.add(CoreJson.write(o));
        tag.putString(KEY_OFFERS, array.toString());
        tag.putLong(KEY_CYCLE, cycle);
        return tag;
    }

    public void deserialize(CompoundTag tag) {
        offers = List.of();
        cycle = NO_CYCLE;
        String raw = tag.getString(KEY_OFFERS).orElse(null);
        if (raw == null) return;
        try {
            List<MissionOffer> read = new ArrayList<>();
            for (JsonElement e : StrictJsonParser.parse(raw).getAsJsonArray()) read.add(CoreJson.readOffer(e.getAsJsonObject()));
            offers = List.copyOf(read);
            cycle = tag.getLongOr(KEY_CYCLE, NO_CYCLE);
        } catch (RuntimeException e) {
            VpMissions.LOGGER.warn("Unreadable villager mission offers ({}); they will be regenerated", e.getMessage());
        }
    }
}
