package com.josebieco.vpmissions.mc.net.payloads;

import com.josebieco.vpmissions.core.model.Issuer;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** C→S: Accept button. The issuer is the one received in {@link OpenBoardScreen}; the server re-resolves it. */
public record AcceptOffer(String issuerJson, UUID offerId) {
    public static final StreamCodec<RegistryFriendlyByteBuf, AcceptOffer> STREAM_CODEC = StreamCodec.composite(
            WireJson.SMALL, AcceptOffer::issuerJson, UUIDUtil.STREAM_CODEC, AcceptOffer::offerId, AcceptOffer::new);

    public static AcceptOffer of(Issuer issuer, UUID offerId) {
        return new AcceptOffer(WireJson.issuer(issuer), offerId);
    }

    /** Throws a RuntimeException if the client sent something that is not an issuer. */
    public Issuer issuer() {
        return WireJson.issuer(issuerJson);
    }
}
