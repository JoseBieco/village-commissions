package com.josebieco.vpmissions.mc.net;

import com.josebieco.vpmissions.VpMissions;
import com.josebieco.vpmissions.core.model.GrantedRewards;
import com.josebieco.vpmissions.core.model.Issuer;
import com.josebieco.vpmissions.core.model.Location;
import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.MissionOffer;
import com.josebieco.vpmissions.core.model.MissionStatus;
import com.josebieco.vpmissions.core.model.ObjectiveKind;
import com.josebieco.vpmissions.core.state.AcceptResult;
import com.josebieco.vpmissions.core.state.PlayerMissionState;
import com.josebieco.vpmissions.core.state.TurnInResult;
import com.josebieco.vpmissions.core.state.TurnInRules;
import com.josebieco.vpmissions.mc.board.MissionBoardBlockEntity;
import com.josebieco.vpmissions.mc.board.OfferStore;
import com.josebieco.vpmissions.mc.net.payloads.AcceptOffer;
import com.josebieco.vpmissions.mc.net.payloads.CancelMission;
import com.josebieco.vpmissions.mc.net.payloads.HistoryPage;
import com.josebieco.vpmissions.mc.net.payloads.RequestHistory;
import com.josebieco.vpmissions.mc.net.payloads.TurnIn;
import com.josebieco.vpmissions.mc.service.ExpiryTicker;
import com.josebieco.vpmissions.mc.service.HistoryQuery;
import com.josebieco.vpmissions.mc.service.IssuerInteractions;
import com.josebieco.vpmissions.mc.service.IssuerResolver;
import com.josebieco.vpmissions.mc.service.MissionFeedback;
import com.josebieco.vpmissions.mc.service.RewardGranter;
import com.josebieco.vpmissions.mc.service.ServerMissions;
import com.josebieco.vpmissions.mc.track.CollectSlots;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Server side of the client → server payloads (main thread). Nothing from the client is trusted: the issuer is
 * re-resolved from the world, the distance (≤ {@value #MAX_DISTANCE} blocks), the offer, the slot/rank and the
 * mission state are checked before {@code MissionService} is called (global constraints, spec §9.3). Understandable
 * failures send a translated system message; malformed or stale packets are dropped with a DEBUG log (spec §11).
 */
public final class ServerPayloadHandlers {
    public static final double MAX_DISTANCE = 8.0;

    private ServerPayloadHandlers() {}

    /** Accept button. On success the player's missions are synced and the issuer screen refreshed. */
    public static ActionResult accept(ServerPlayer p, AcceptOffer msg) {
        Located at = locate(p, msg::issuer);
        ActionResult r = at == null ? ignored(p, "AcceptOffer: issuer unknown or gone") : acceptAt(p, at, msg.offerId());
        return finish(p, r, at);
    }

    /**
     * Turn-in button: issuer near, mission active, {@link TurnInRules}, mission READY (COLLECT_ITEM: the items are in
     * the inventory and are removed). Then {@link RewardGranter} (XP + loot), {@code MissionService.turnIn}, a full
     * sync and {@link MissionFeedback} (toast events, sounds).
     */
    public static ActionResult turnIn(ServerPlayer p, TurnIn msg) {
        ExpiryTicker.expire(p); // a mission past its deadline expires now instead of being turned in (no 100-tick window)
        Located at = locate(p, msg::issuer);
        ActionResult r = at == null ? ignored(p, "TurnIn: issuer unknown or gone") : turnInAt(p, at, msg.missionId());
        return finish(p, r, at);
    }

    /** Cancel button of the journal: any active mission, anywhere. */
    public static ActionResult cancel(ServerPlayer p, CancelMission msg) {
        boolean cancelled = ServerMissions.service().cancel(ServerMissions.state(p), msg.missionId(),
                p.level().getGameTime(), System.currentTimeMillis());
        if (!cancelled) return ignored(p, "CancelMission: no active mission " + msg.missionId());
        ServerMissions.markDirtyAndSync(p);
        return ActionResult.OK;
    }

    /** Journal history request: answers with (and returns) the requested page. */
    public static HistoryPage history(ServerPlayer p, RequestHistory msg) {
        HistoryQuery.Page page = HistoryQuery.page(ServerMissions.state(p).history(), msg.filter(), msg.query(), msg.page());
        HistoryPage answer = HistoryPage.of(msg.filter(), msg.query(), page.page(), page.totalCount(), page.entries());
        VpmNetwork.sendToPlayer(p, answer);
        return answer;
    }

    private static ActionResult acceptAt(ServerPlayer p, Located at, UUID offerId) {
        if (!near(p, at)) return ActionResult.TOO_FAR;
        ServerLevel level = p.level();
        Optional<MissionOffer> offer = OfferStore.offersFor(level, at.issuer()).stream()
                .filter(o -> o.offerId().equals(offerId)).findFirst();
        if (offer.isEmpty()) return ActionResult.OFFER_TAKEN;
        PlayerMissionState state = ServerMissions.state(p);
        AcceptResult can = ServerMissions.service().canAccept(state, offer.get());
        if (can == AcceptResult.NO_SLOT) return ActionResult.NO_SLOT;
        if (can == AcceptResult.RANK_TOO_LOW) return ActionResult.RANK_TOO_LOW;
        if (can == AcceptResult.ALREADY_ACTIVE) return ActionResult.ALREADY_ACTIVE;
        // Single synchronous check-and-remove on the server thread: of two accepts only the first gets it (focus 1).
        if (!OfferStore.take(level, at.issuer(), offerId)) return ActionResult.OFFER_TAKEN;
        ServerMissions.service().accept(state, offer.get(), at.issuer(), level.getGameTime());
        ServerMissions.markDirtyAndSync(p);
        return ActionResult.OK;
    }

    private static ActionResult turnInAt(ServerPlayer p, Located at, UUID missionId) {
        if (!near(p, at)) return ActionResult.TOO_FAR;
        PlayerMissionState state = ServerMissions.state(p);
        MissionInstance m = state.active().stream().filter(x -> x.getId().equals(missionId)).findFirst().orElse(null);
        if (m == null) return ignored(p, "TurnIn: no active mission " + missionId);
        if (!TurnInRules.canTurnInAt(m, at.issuer(), IssuerResolver.originalVillagerReachable(p.level(), m))) {
            return ActionResult.WRONG_ISSUER;
        }
        if (m.getObjective().kind() == ObjectiveKind.COLLECT_ITEM) {
            if (!takeCollectItems(p, state, m)) return ActionResult.MISSING_ITEMS;
        } else if (m.getStatus() != MissionStatus.READY_TO_TURN_IN) {
            return ignored(p, "TurnIn: mission " + missionId + " is not ready");
        }
        GrantedRewards granted = RewardGranter.grant(p, m);
        TurnInResult result = ServerMissions.service().turnIn(state, missionId, granted, location(p),
                p.level().getGameTime(), System.currentTimeMillis());
        ServerMissions.markDirtyAndSync(p);
        MissionFeedback.turnedIn(p, m, result);
        return ActionResult.OK;
    }

    /**
     * COLLECT_ITEM: the live inventory decides, not the (up to a second old) tracked progress. Short → nothing is
     * removed and the progress is corrected; enough → exactly {@code count} items are removed and the mission is READY.
     */
    private static boolean takeCollectItems(ServerPlayer p, PlayerMissionState state, MissionInstance m) {
        String target = m.getObjective().target();
        int count = m.getObjective().count();
        if (!CollectSlots.remove(p, target, count)) {
            ServerMissions.service().setProgress(state, m.getId(), CollectSlots.count(p, target))
                    .ifPresent(c -> ServerMissions.sendDelta(p, c));
            return false;
        }
        ServerMissions.service().setProgress(state, m.getId(), count);
        return true;
    }

    private static Location location(ServerPlayer p) {
        BlockPos pos = p.blockPosition();
        String biome = p.level().getBiome(pos).unwrapKey().map(k -> k.identifier().toString()).orElse("minecraft:plains");
        return new Location(p.level().dimension().identifier().toString(), pos.asLong(), biome);
    }

    /** The issuer as it exists now in the player's level, and where it stands. */
    private record Located(Issuer issuer, Vec3 position) {}

    /** Re-resolves the claimed issuer in the player's level; null if it is malformed, elsewhere or gone. */
    private static @Nullable Located locate(ServerPlayer p, Supplier<Issuer> claimed) {
        Issuer issuer;
        try {
            issuer = claimed.get();
        } catch (RuntimeException e) {
            VpMissions.LOGGER.debug("Malformed issuer from {}: {}", p.getScoreboardName(), e.getMessage());
            return null;
        }
        ServerLevel level = p.level();
        return switch (issuer.type()) {
            case BOARD -> {
                BlockPos pos = BlockPos.of(issuer.packedPos());
                boolean here = issuer.dimension().equals(level.dimension().identifier().toString())
                        && level.isLoaded(pos) && level.getBlockEntity(pos) instanceof MissionBoardBlockEntity;
                yield here ? new Located(IssuerResolver.board(level, pos), Vec3.atCenterOf(pos)) : null;
            }
            case VILLAGER -> {
                UUID uuid = issuer.villagerUuid();
                if (uuid == null || !(level.getEntity(uuid) instanceof Villager v) || !v.isAlive()) yield null;
                yield IssuerResolver.villager(v).map(live -> new Located(live, v.position())).orElse(null);
            }
        };
    }

    private static boolean near(ServerPlayer p, Located at) {
        return p.position().distanceToSqr(at.position()) <= MAX_DISTANCE * MAX_DISTANCE;
    }

    private static ActionResult ignored(ServerPlayer p, String why) {
        VpMissions.LOGGER.debug("Ignoring packet from {}: {}", p.getScoreboardName(), why);
        return ActionResult.IGNORED;
    }

    /** Sends the failure message; refreshes the open issuer screen after a success or a lost offer. */
    private static ActionResult finish(ServerPlayer p, ActionResult r, @Nullable Located at) {
        String key = r.messageKey();
        if (key != null) p.sendSystemMessage(Component.translatable(key));
        // OFFER_TAKEN too: the losing player's screen must stop showing the taken offer.
        if ((r == ActionResult.OK || r == ActionResult.OFFER_TAKEN) && at != null) {
            IssuerInteractions.sendScreen(p, p.level(), at.issuer(), true);
        }
        return r;
    }
}
