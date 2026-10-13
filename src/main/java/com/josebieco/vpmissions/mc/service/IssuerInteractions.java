package com.josebieco.vpmissions.mc.service;

import com.josebieco.vpmissions.core.model.Issuer;
import com.josebieco.vpmissions.core.model.MissionOffer;
import com.josebieco.vpmissions.mc.board.OfferStore;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

/**
 * Opening the missions screen of an issuer: right-click on a mission board, Shift + right-click on a working villager
 * (a normal click still opens the trades).
 */
public final class IssuerInteractions {
    private IssuerInteractions() {}

    public static void register() {
        PlayerInteractEvent.EntityInteractSpecific.BUS.addListener(IssuerInteractions::onEntityInteract);
    }

    /** Called by the board block on the server. */
    public static void openBoard(ServerPlayer player, ServerLevel level, BlockPos pos) {
        open(player, level, IssuerResolver.board(level, pos));
    }

    /**
     * Returns true (cancel the vanilla trade) for Shift + right-click on a villager that offers missions. The event
     * fires on the server once and on the client twice (api-notes §10): both sides cancel so the trade UI never
     * opens, and only the server's main-hand event opens the missions screen.
     */
    public static boolean onEntityInteract(PlayerInteractEvent.EntityInteractSpecific e) {
        if (!(e.getTarget() instanceof Villager v) || !e.getEntity().isSecondaryUseActive()) return false;
        Optional<Issuer> issuer = IssuerResolver.villager(v);
        if (issuer.isEmpty()) return false;
        if (e.getHand() == InteractionHand.MAIN_HAND && !e.getLevel().isClientSide()
                && e.getEntity() instanceof ServerPlayer player) {
            open(player, player.level(), issuer.get());
        }
        e.setCancellationResult(InteractionResult.SUCCESS);
        return true;
    }

    private static void open(ServerPlayer player, ServerLevel level, Issuer issuer) {
        List<MissionOffer> offers = OfferStore.offersFor(level, issuer);
        sendOpenScreen(player, issuer, offers);
    }

    // TODO(Task 9): send OpenBoardScreen(issuer, offers + turn-in candidates + loot preview, R6) to the player.
    // No networking yet: intentionally a no-op.
    private static void sendOpenScreen(ServerPlayer player, Issuer issuer, List<MissionOffer> offers) {}
}
