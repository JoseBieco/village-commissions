package com.josebieco.vpmissions.mc.net.payloads;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** C→S: the journal asks for a history page (0-based); the server answers with {@link HistoryPage}. */
public record RequestHistory(HistoryFilter filter, String query, int page) {
    public static final StreamCodec<RegistryFriendlyByteBuf, RequestHistory> STREAM_CODEC = StreamCodec.composite(
            HistoryFilter.STREAM_CODEC, RequestHistory::filter,
            WireJson.QUERY, RequestHistory::query,
            ByteBufCodecs.VAR_INT, RequestHistory::page,
            RequestHistory::new);
}
