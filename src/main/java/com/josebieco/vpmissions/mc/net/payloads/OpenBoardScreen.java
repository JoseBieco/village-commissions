package com.josebieco.vpmissions.mc.net.payloads;

import com.josebieco.vpmissions.core.model.Issuer;
import com.josebieco.vpmissions.core.model.MissionOffer;
import com.josebieco.vpmissions.mc.board.OfferStore;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * S→C: open (or refresh) the board/villager screen of an issuer.
 *
 * @param issuerJson  the issuer (CoreJson); the client echoes it back in {@link AcceptOffer} / {@link TurnIn}
 * @param offersJson  the issuer's current offers (CoreJson array)
 * @param turnInIds   ids of the player's active missions that may be turned in at this issuer
 *                    ({@code TurnInRules.canTurnInAt}), whatever their status: the client enables the READY ones
 *                    from its live mission cache
 * @param lootItems   per offer (same order as the offers), the item ids its loot table can give (R6, preview)
 * @param xpMultiplier the server's {@code xpMultiplier}, so the screen shows the XP the player will really get
 *                    ({@code RewardCalculator.finalXp}); sent here because a dedicated server's config is not on the client
 * @param refresh     true for the re-send after accept / turn-in / offer_taken (R17, R24): the client only updates a
 *                    screen already open for this issuer and never opens one; false when the player opens the screen
 */
public record OpenBoardScreen(String issuerJson, String offersJson, List<UUID> turnInIds, List<List<String>> lootItems,
                              double xpMultiplier, boolean refresh) {
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenBoardScreen> STREAM_CODEC = StreamCodec.composite(
            WireJson.LARGE, OpenBoardScreen::issuerJson,
            WireJson.LARGE, OpenBoardScreen::offersJson,
            UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list()), OpenBoardScreen::turnInIds,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).apply(ByteBufCodecs.list()), OpenBoardScreen::lootItems,
            ByteBufCodecs.DOUBLE, OpenBoardScreen::xpMultiplier,
            ByteBufCodecs.BOOL, OpenBoardScreen::refresh,
            OpenBoardScreen::new);

    public OpenBoardScreen {
        turnInIds = List.copyOf(turnInIds);
        lootItems = lootItems.stream().map(List::copyOf).toList();
    }

    public static OpenBoardScreen of(Issuer issuer, List<MissionOffer> offers, List<UUID> turnInIds,
                                     List<List<String>> lootItems, double xpMultiplier, boolean refresh) {
        return new OpenBoardScreen(WireJson.issuer(issuer), OfferStore.encode(offers), turnInIds, lootItems, xpMultiplier,
                refresh);
    }

    public Issuer issuer() {
        return WireJson.issuer(issuerJson);
    }

    public List<MissionOffer> offers() {
        return OfferStore.decode(offersJson);
    }
}
