package com.josebieco.vpmissions.mc.net.payloads;

import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** C→S: Cancel button of the journal (allowed anywhere, no issuer involved). */
public record CancelMission(UUID missionId) {
    public static final StreamCodec<RegistryFriendlyByteBuf, CancelMission> STREAM_CODEC =
            StreamCodec.composite(UUIDUtil.STREAM_CODEC, CancelMission::missionId, CancelMission::new);
}
