package com.josebieco.vpmissions.mc.net.payloads;

import com.josebieco.vpmissions.core.model.Issuer;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** C→S: Turn-in button for an active mission at the issuer whose screen is open (re-resolved by the server). */
public record TurnIn(UUID missionId, String issuerJson) {
    public static final StreamCodec<RegistryFriendlyByteBuf, TurnIn> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, TurnIn::missionId, WireJson.SMALL, TurnIn::issuerJson, TurnIn::new);

    public static TurnIn of(UUID missionId, Issuer issuer) {
        return new TurnIn(missionId, WireJson.issuer(issuer));
    }

    /** Throws a RuntimeException if the client sent something that is not an issuer. */
    public Issuer issuer() {
        return WireJson.issuer(issuerJson);
    }
}
