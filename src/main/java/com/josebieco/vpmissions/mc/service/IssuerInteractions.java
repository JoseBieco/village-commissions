package com.josebieco.vpmissions.mc.service;

import com.josebieco.vpmissions.core.model.Issuer;
import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.MissionOffer;
import com.josebieco.vpmissions.core.state.TurnInRules;
import com.josebieco.vpmissions.mc.board.OfferStore;
import com.josebieco.vpmissions.mc.config.VpmServerConfig;
import com.josebieco.vpmissions.mc.net.VpmNetwork;
import com.josebieco.vpmissions.mc.net.payloads.OpenBoardScreen;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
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
        sendScreen(player, level, IssuerResolver.board(level, pos), false);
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
            sendScreen(player, player.level(), issuer.get(), false);
        }
        e.setCancellationResult(InteractionResult.SUCCESS);
        return true;
    }

    /**
     * Sends {@link OpenBoardScreen} for this issuer to the player: {@code refresh = false} opens the screen,
     * {@code true} only updates it if it is still open for this issuer (R17, R24).
     */
    public static void sendScreen(ServerPlayer player, ServerLevel level, Issuer issuer, boolean refresh) {
        VpmNetwork.sendToPlayer(player, screenFor(player, level, issuer, refresh));
    }

    /**
     * The issuer's current offers, the player's active missions that may be turned in here ({@link TurnInRules},
     * whatever their status) and, per offer, the items its loot table can give (R6).
     */
    public static OpenBoardScreen screenFor(ServerPlayer player, ServerLevel level, Issuer issuer, boolean refresh) {
        List<MissionOffer> offers = OfferStore.offersFor(level, issuer);
        List<UUID> turnIns = new ArrayList<>();
        for (MissionInstance m : ServerMissions.state(player).active()) {
            if (TurnInRules.canTurnInAt(m, issuer, IssuerResolver.originalVillagerReachable(level, m))) {
                turnIns.add(m.getId());
            }
        }
        Map<String, List<String>> loot = new HashMap<>();
        List<List<String>> lootItems = offers.stream()
                .map(o -> loot.computeIfAbsent(o.reward().lootTable(), t -> LootPreview.possibleItems(level.getServer(), t)))
                .toList();
        return OpenBoardScreen.of(issuer, offers, turnIns, lootItems, VpmServerConfig.XP_MULTIPLIER.get(), refresh);
    }
}
