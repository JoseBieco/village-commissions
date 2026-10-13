package com.josebieco.vpmissions.mc.net.payloads;

import com.josebieco.vpmissions.core.model.MissionInstance;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * S→C: one page of the player's history, answering {@link RequestHistory}. Echoes the filter and query so the
 * client can drop stale answers. {@code page} is the page actually served (clamped), {@code totalCount} the number
 * of matching missions.
 */
public record HistoryPage(HistoryFilter filter, String query, int page, int totalCount, String entriesJson) {
    public static final int PAGE_SIZE = 20;

    public static final StreamCodec<RegistryFriendlyByteBuf, HistoryPage> STREAM_CODEC = StreamCodec.composite(
            HistoryFilter.STREAM_CODEC, HistoryPage::filter,
            WireJson.QUERY, HistoryPage::query,
            ByteBufCodecs.VAR_INT, HistoryPage::page,
            ByteBufCodecs.VAR_INT, HistoryPage::totalCount,
            WireJson.LARGE, HistoryPage::entriesJson,
            HistoryPage::new);

    public static HistoryPage of(HistoryFilter filter, String query, int page, int totalCount, List<MissionInstance> entries) {
        return new HistoryPage(filter, query, page, totalCount, WireJson.instances(entries));
    }

    /** The missions of this page, most recent first. */
    public List<MissionInstance> entries() {
        return WireJson.instances(entriesJson);
    }

    public int totalPages() {
        return Math.max(1, (totalCount + PAGE_SIZE - 1) / PAGE_SIZE);
    }
}
