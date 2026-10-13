package com.josebieco.vpmissions.mc.net.payloads;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** S→C: the player's rank points (the rank is derived from them). */
public record SyncRank(int rankPoints) {
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncRank> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, SyncRank::rankPoints, SyncRank::new);
}
