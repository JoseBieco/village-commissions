package com.josebieco.vpmissions.mc.net.payloads;

import com.josebieco.vpmissions.core.state.MissionStats;
import com.josebieco.vpmissions.core.state.PlayerMissionState;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * S→C: the player's rank points (the rank is derived from them) and lifetime statistics for the journal (R18; the
 * stats change on the same events that change the points or cause a full sync). Stats travel as CoreJson.
 */
public record SyncRank(int rankPoints, String statsJson) {
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncRank> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SyncRank::rankPoints,
            WireJson.LARGE, SyncRank::statsJson,
            SyncRank::new);

    public static SyncRank of(PlayerMissionState state) {
        return new SyncRank(state.rankPoints(), WireJson.stats(state.stats()));
    }

    /** The statistics (zeros, with a warning, if unreadable). */
    public MissionStats stats() {
        return WireJson.stats(statsJson);
    }
}
