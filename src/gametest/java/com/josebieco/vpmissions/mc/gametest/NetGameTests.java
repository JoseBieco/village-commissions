package com.josebieco.vpmissions.mc.gametest;

import com.josebieco.vpmissions.VpMissions;
import com.josebieco.vpmissions.client.ClientMissionCache;
import com.josebieco.vpmissions.core.model.Issuer;
import com.josebieco.vpmissions.core.model.IssuerType;
import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.MissionOffer;
import com.josebieco.vpmissions.core.model.MissionStatus;
import com.josebieco.vpmissions.core.model.ObjectiveKind;
import com.josebieco.vpmissions.core.model.ObjectiveSpec;
import com.josebieco.vpmissions.core.model.Rank;
import com.josebieco.vpmissions.core.model.RewardSpec;
import com.josebieco.vpmissions.core.model.Tier;
import com.josebieco.vpmissions.core.state.PlayerMissionState;
import com.josebieco.vpmissions.core.state.ProgressChange;
import com.josebieco.vpmissions.mc.board.MissionBoardBlockEntity;
import com.josebieco.vpmissions.mc.board.OfferStore;
import com.josebieco.vpmissions.mc.config.VpmServerConfig;
import com.josebieco.vpmissions.mc.net.ActionResult;
import com.josebieco.vpmissions.mc.net.MissionSync;
import com.josebieco.vpmissions.mc.net.PayloadThrottle;
import com.josebieco.vpmissions.mc.net.ServerPayloadHandlers;
import com.josebieco.vpmissions.mc.net.payloads.AcceptOffer;
import com.josebieco.vpmissions.mc.net.payloads.CancelMission;
import com.josebieco.vpmissions.mc.net.payloads.HistoryFilter;
import com.josebieco.vpmissions.mc.net.payloads.HistoryPage;
import com.josebieco.vpmissions.mc.net.payloads.MissionDelta;
import com.josebieco.vpmissions.mc.net.payloads.OpenBoardScreen;
import com.josebieco.vpmissions.mc.net.payloads.RequestHistory;
import com.josebieco.vpmissions.mc.net.payloads.SyncActiveMissions;
import com.josebieco.vpmissions.mc.net.payloads.SyncRank;
import com.josebieco.vpmissions.mc.net.payloads.TurnIn;
import com.josebieco.vpmissions.mc.registry.VpmBlocks;
import com.josebieco.vpmissions.mc.service.HistoryQuery;
import com.josebieco.vpmissions.mc.service.IssuerInteractions;
import com.josebieco.vpmissions.mc.service.IssuerResolver;
import com.josebieco.vpmissions.mc.service.LootPreview;
import com.josebieco.vpmissions.mc.service.ServerMissions;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.phys.Vec3;

/** Task 9 GameTests: C→S handlers with validation, delta batching, payload codecs and the client cache. */
@SuppressWarnings("removal") // makeMockServerPlayerInLevel: the only in-level mock player in 26.3 (api-notes §14)
final class NetGameTests {
    private static final BlockPos BOARD_REL = new BlockPos(1, 1, 1);
    private static final BlockPos VILLAGER_REL = new BlockPos(0, 1, 0);

    private NetGameTests() {}

    /**
     * Brief step 1: at 20 blocks nothing is accepted; at 3 blocks one mission; the same offer again is taken.
     * R24: opening sends OpenBoardScreen with refresh=false; the re-sends after OK and OFFER_TAKEN have refresh=true.
     */
    static void acceptViaHandlerValidates(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = placeBoard(h);
        Issuer issuer = IssuerResolver.board(level, pos);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        SentPayloads sent = SentPayloads.capture(p);
        try {
            IssuerInteractions.openBoard(p, level, pos);
            h.assertValueEqual(sent.of(OpenBoardScreen.class).size(), 1, "screens sent on open");
            h.assertFalse(sent.of(OpenBoardScreen.class).get(0).refresh(), "opening is not a refresh");

            MissionOffer offer = noviceBoardOffers(level, pos, issuer).get(0);
            AcceptOffer msg = AcceptOffer.of(issuer, offer.offerId());

            p.setPos(Vec3.atCenterOf(pos).add(20, 0, 0));
            h.assertValueEqual(ServerPayloadHandlers.accept(p, msg), ActionResult.TOO_FAR, "accept at 20 blocks");
            h.assertValueEqual(ServerMissions.state(p).active().size(), 0, "missions after accept at 20 blocks");
            h.assertTrue(offered(level, issuer, offer.offerId()), "offer still on the board after a refused accept");

            p.setPos(Vec3.atCenterOf(pos).add(3, 0, 0));
            h.assertValueEqual(ServerPayloadHandlers.accept(p, msg), ActionResult.OK, "accept at 3 blocks");
            h.assertValueEqual(sent.of(OpenBoardScreen.class).size(), 2, "screen re-sent after accept (refused accept sent none)");
            h.assertTrue(sent.of(OpenBoardScreen.class).get(1).refresh(), "re-send after accept is a refresh");
            List<MissionInstance> active = ServerMissions.state(p).active();
            h.assertValueEqual(active.size(), 1, "missions after accept at 3 blocks");
            h.assertValueEqual(active.get(0).getTemplateId(), offer.templateId(), "accepted template");
            h.assertValueEqual(active.get(0).getIssuer(), issuer, "accepted mission issuer");
            h.assertFalse(offered(level, issuer, offer.offerId()), "accepted offer left the board");

            h.assertValueEqual(ServerPayloadHandlers.accept(p, msg), ActionResult.OFFER_TAKEN, "same offer again");
            h.assertValueEqual(sent.of(OpenBoardScreen.class).size(), 3, "screen re-sent after offer_taken");
            h.assertTrue(sent.of(OpenBoardScreen.class).get(2).refresh(), "re-send after offer_taken is a refresh");
            h.assertValueEqual(ActionResult.OFFER_TAKEN.messageKey(), "vpmissions.msg.offer_taken", "message key");
            h.assertValueEqual(ServerMissions.state(p).active().size(), 1, "missions after the second accept");

            // M2: another offer of the template already active (as from a second board) is refused
            MissionOffer sameTemplate = new MissionOffer(UUID.randomUUID(), offer.templateId(), offer.objective(),
                    offer.tier(), offer.reward(), offer.timeLimitTicks(), offer.requiredRank());
            if (!(level.getBlockEntity(pos) instanceof MissionBoardBlockEntity board)) throw new IllegalStateException("no board");
            board.set(List.of(sameTemplate), board.cycle());
            h.assertValueEqual(ServerPayloadHandlers.accept(p, AcceptOffer.of(issuer, sameTemplate.offerId())),
                    ActionResult.ALREADY_ACTIVE, "same template while active");
            h.assertValueEqual(ActionResult.ALREADY_ACTIVE.messageKey(), "vpmissions.msg.already_active", "message key");
            h.assertTrue(offered(level, issuer, sameTemplate.offerId()), "refused offer stays on the board");
            h.assertValueEqual(ServerMissions.state(p).active().size(), 1, "missions after the same-template accept");

            h.assertValueEqual(ServerPayloadHandlers.accept(p, new AcceptOffer("{not an issuer", offer.offerId())),
                    ActionResult.IGNORED, "garbage issuer");
            Issuer elsewhere = new Issuer(IssuerType.BOARD, "minecraft:overworld", pos.above(5).asLong(), null, null, null);
            h.assertValueEqual(ServerPayloadHandlers.accept(p, AcceptOffer.of(elsewhere, offer.offerId())),
                    ActionResult.IGNORED, "no board at the claimed position");
        } finally {
            sent.close();
            remove(h, p);
        }
        h.succeed();
    }

    /** Review focus 1: two players accept the same offer in the same tick; then the rank's slot limit applies. */
    static void acceptRaceAndSlots(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = placeBoard(h);
        Issuer issuer = IssuerResolver.board(level, pos);
        ServerPlayer a = h.makeMockServerPlayerInLevel();
        ServerPlayer b = h.makeMockServerPlayerInLevel();
        try {
            a.setPos(Vec3.atCenterOf(pos).add(2, 0, 0));
            b.setPos(Vec3.atCenterOf(pos).add(-2, 0, 0));
            List<MissionOffer> offers = noviceBoardOffers(level, pos, issuer);
            AcceptOffer first = AcceptOffer.of(issuer, offers.get(0).offerId());

            h.assertValueEqual(ServerPayloadHandlers.accept(a, first), ActionResult.OK, "first player");
            h.assertValueEqual(ServerPayloadHandlers.accept(b, first), ActionResult.OFFER_TAKEN, "second player");
            h.assertValueEqual(ServerMissions.state(b).active().size(), 0, "second player missions");

            h.assertValueEqual(ServerPayloadHandlers.accept(a, AcceptOffer.of(issuer, offers.get(1).offerId())),
                    ActionResult.OK, "second slot (novice has 2)");
            UUID third = offers.get(2).offerId();
            h.assertValueEqual(ServerPayloadHandlers.accept(a, AcceptOffer.of(issuer, third)), ActionResult.NO_SLOT,
                    "third accept with full slots");
            h.assertTrue(offered(level, issuer, third), "refused offer stays on the board");
            h.assertValueEqual(ServerMissions.state(a).active().size(), Rank.NOVICE.maxActive(), "missions of a");
        } finally {
            remove(h, a);
            remove(h, b);
        }
        h.succeed();
    }

    /** Turn-in: distance, readiness, TurnInRules (villager mission at a board while the villager lives). */
    static void turnInViaHandlerValidates(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = placeBoard(h);
        Issuer board = IssuerResolver.board(level, pos);
        Villager villager = villager(h);
        Issuer villagerIssuer = IssuerResolver.villager(villager).orElseThrow();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        try {
            Vec3 near = Vec3.atCenterOf(pos).add(2, 0, 0);
            p.setPos(near);
            h.assertValueEqual(ServerPayloadHandlers.accept(p, AcceptOffer.of(board,
                    noviceBoardOffers(level, pos, board).get(0).offerId())), ActionResult.OK, "accept board offer");
            h.assertValueEqual(ServerPayloadHandlers.accept(p, AcceptOffer.of(villagerIssuer,
                    OfferStore.offersFor(level, villagerIssuer).get(0).offerId())), ActionResult.OK, "accept villager offer");
            PlayerMissionState s = ServerMissions.state(p);
            MissionInstance boardMission = s.active().get(0);
            MissionInstance villagerMission = s.active().get(1);
            h.assertValueEqual(villagerMission.getIssuer().villagerUuid(), villager.getUUID(), "villager mission issuer");

            h.assertValueEqual(ServerPayloadHandlers.turnIn(p, TurnIn.of(boardMission.getId(), board)),
                    ActionResult.IGNORED, "turn in an unfinished mining mission");
            ServerMissions.service().addProgress(s, boardMission.getId(), boardMission.getObjective().count());
            p.setPos(Vec3.atCenterOf(pos).add(20, 0, 0));
            h.assertValueEqual(ServerPayloadHandlers.turnIn(p, TurnIn.of(boardMission.getId(), board)),
                    ActionResult.TOO_FAR, "turn in at 20 blocks");
            p.setPos(near);
            h.assertValueEqual(ServerPayloadHandlers.turnIn(p, TurnIn.of(boardMission.getId(), board)),
                    ActionResult.OK, "turn in a ready board mission at a board");
            h.assertFalse(s.active().contains(boardMission), "turned-in mission left the active list");
            h.assertValueEqual(s.history().peekFirst().getId(), boardMission.getId(), "turned-in mission in history");
            h.assertValueEqual(s.history().peekFirst().getStatus(), MissionStatus.COMPLETED, "history status");
            h.assertValueEqual(s.rankPoints(), boardMission.getTier().rankPoints(), "rank points after turn-in");

            ServerMissions.service().addProgress(s, villagerMission.getId(), villagerMission.getObjective().count());
            h.assertValueEqual(ServerPayloadHandlers.turnIn(p, TurnIn.of(villagerMission.getId(), board)),
                    ActionResult.WRONG_ISSUER, "villager mission at a board while the villager lives");
            h.assertValueEqual(ServerPayloadHandlers.turnIn(p, TurnIn.of(villagerMission.getId(), villagerIssuer)),
                    ActionResult.OK, "villager mission at its villager");
            h.assertValueEqual(s.active().size(), 0, "no active missions left");
            h.assertValueEqual(ServerPayloadHandlers.turnIn(p, TurnIn.of(UUID.randomUUID(), board)),
                    ActionResult.IGNORED, "unknown mission");

            // M5: a custom name of any length still fits the size-capped C→S payloads that echo the issuer
            villager.setCustomName(Component.literal("Very long name ".repeat(400)));
            Issuer named = IssuerResolver.villager(villager).orElseThrow();
            h.assertValueEqual(named.villagerName().length(), Issuer.MAX_VILLAGER_NAME, "clipped villager name");
            roundTrip(h, AcceptOffer.STREAM_CODEC, AcceptOffer.of(named, UUID.randomUUID()));
            roundTrip(h, TurnIn.STREAM_CODEC, TurnIn.of(UUID.randomUUID(), named));
        } finally {
            remove(h, p);
        }
        h.succeed();
    }

    /** Cancel works anywhere; an unknown mission is ignored; the history request answers with the cancelled one. */
    static void cancelAndHistoryViaHandler(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        try {
            PlayerMissionState s = ServerMissions.state(p);
            MissionInstance m = ServerMissions.service().accept(s, offer("minecraft:iron_ore"), boardIssuer(),
                    h.getLevel().getGameTime());
            h.assertValueEqual(ServerPayloadHandlers.cancel(p, new CancelMission(m.getId())), ActionResult.OK, "cancel");
            h.assertValueEqual(s.active().size(), 0, "active after cancel");
            h.assertValueEqual(s.history().peekFirst().getStatus(), MissionStatus.CANCELLED, "history status");
            h.assertValueEqual(ServerPayloadHandlers.cancel(p, new CancelMission(m.getId())), ActionResult.IGNORED,
                    "cancel again");

            HistoryPage closed = ServerPayloadHandlers.history(p,
                    new RequestHistory(HistoryFilter.CANCELLED_OR_EXPIRED, "", 0));
            h.assertValueEqual(closed.totalCount(), 1, "cancelled/expired count");
            h.assertValueEqual(closed.entries().get(0).getId(), m.getId(), "cancelled mission in the page");
            h.assertValueEqual(closed.filter(), HistoryFilter.CANCELLED_OR_EXPIRED, "echoed filter");
            HistoryPage completed = ServerPayloadHandlers.history(p, new RequestHistory(HistoryFilter.COMPLETED, "", 0));
            h.assertValueEqual(completed.totalCount(), 0, "completed count");
        } finally {
            remove(h, p);
        }
        h.succeed();
    }

    /** 20 per page, clamped page, status filter, case-insensitive search on the target id and en_us name (R8). */
    static void historyQueryFiltersAndSearches(GameTestHelper h) {
        List<MissionInstance> history = new ArrayList<>(); // most recent first
        for (int i = 0; i < 3; i++) history.add(closed(ObjectiveKind.KILL_ENTITY, "minecraft:zombie", MissionStatus.COMPLETED));
        for (int i = 0; i < 2; i++) history.add(closed(ObjectiveKind.FISH_ITEM, "minecraft:cod", MissionStatus.CANCELLED));
        for (int i = 0; i < 22; i++) history.add(closed(ObjectiveKind.MINE_BLOCK, "minecraft:iron_ore", MissionStatus.COMPLETED));
        history.add(closed(ObjectiveKind.FISH_ITEM, "minecraft:cod", MissionStatus.EXPIRED));
        history.add(closed(ObjectiveKind.VISIT, "minecraft:ancient_city", MissionStatus.CANCELLED));
        history.add(closed(ObjectiveKind.MINE_BLOCK, "#minecraft:diamond_ores", MissionStatus.CANCELLED));

        HistoryQuery.Page p0 = HistoryQuery.page(history, HistoryFilter.COMPLETED, "", 0);
        h.assertValueEqual(p0.totalCount(), 25, "completed total");
        h.assertValueEqual(p0.entries().size(), HistoryPage.PAGE_SIZE, "first page size");
        h.assertValueEqual(p0.entries().get(0), history.get(0), "most recent first");
        HistoryQuery.Page p1 = HistoryQuery.page(history, HistoryFilter.COMPLETED, "", 1);
        h.assertValueEqual(p1.entries().size(), 5, "second page size");
        h.assertValueEqual(HistoryQuery.page(history, HistoryFilter.COMPLETED, "", 9).page(), 1, "page clamped to last");
        h.assertValueEqual(HistoryQuery.page(history, HistoryFilter.COMPLETED, "", -3).page(), 0, "negative page");
        h.assertValueEqual(HistoryQuery.page(history, HistoryFilter.CANCELLED_OR_EXPIRED, "", 0).totalCount(), 5,
                "cancelled + expired");

        h.assertValueEqual(HistoryQuery.page(history, HistoryFilter.COMPLETED, "ZOMBIE", 0).totalCount(), 3, "id search");
        h.assertValueEqual(HistoryQuery.page(history, HistoryFilter.COMPLETED, "iron ore", 0).totalCount(), 22,
                "en_us block name search");
        h.assertValueEqual(HistoryQuery.page(history, HistoryFilter.CANCELLED_OR_EXPIRED, "raw cod", 0).totalCount(), 3,
                "en_us item name search");
        h.assertValueEqual(HistoryQuery.page(history, HistoryFilter.COMPLETED, "raw cod", 0).totalCount(), 0,
                "search respects the status filter");
        withModLanguage(() -> {
            h.assertValueEqual(HistoryQuery.page(history, HistoryFilter.CANCELLED_OR_EXPIRED, "ancient city", 0).totalCount(),
                    1, "en_us structure name search (vpmissions.structure.*)");
            h.assertValueEqual(HistoryQuery.page(history, HistoryFilter.CANCELLED_OR_EXPIRED, "diamond ore", 0).totalCount(),
                    1, "en_us tag name search (vpmissions.tag.*)");
        });
        HistoryQuery.Page empty = HistoryQuery.page(history, HistoryFilter.COMPLETED, "nothing like this", 3);
        h.assertValueEqual(empty.totalCount(), 0, "no match");
        h.assertValueEqual(empty.page(), 0, "no match page");
        h.succeed();
    }

    /**
     * M3: a client → server payload type is handled at most once per {@link PayloadThrottle#COOLDOWN_TICKS} per
     * player: a second accept/turn-in/cancel in the same tick is ignored (other types are not). A second history
     * request in the same tick is not answered now but, being the latest, after the cooldown.
     */
    static void payloadThrottleIgnoresSameTickRepeats(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        SentPayloads sent = SentPayloads.capture(p);
        CancelMission cancel = new CancelMission(UUID.randomUUID());
        h.assertTrue(PayloadThrottle.allow(p, cancel), "first cancel");
        h.assertFalse(PayloadThrottle.allow(p, cancel), "second cancel in the same tick is ignored");
        h.assertTrue(PayloadThrottle.allow(p, AcceptOffer.of(boardIssuer(), UUID.randomUUID())), "another payload type");

        PayloadThrottle.latest(p, new RequestHistory(HistoryFilter.COMPLETED, "first", 0), ServerPayloadHandlers::history);
        PayloadThrottle.latest(p, new RequestHistory(HistoryFilter.COMPLETED, "second", 0), ServerPayloadHandlers::history);
        PayloadThrottle.latest(p, new RequestHistory(HistoryFilter.COMPLETED, "third", 0), ServerPayloadHandlers::history);
        h.assertValueEqual(sent.of(HistoryPage.class).stream().map(HistoryPage::query).toList(), List.of("first"),
                "answered in the same tick");
        h.runAfterDelay(PayloadThrottle.COOLDOWN_TICKS + 1, () -> {
            try {
                h.assertValueEqual(sent.of(HistoryPage.class).stream().map(HistoryPage::query).toList(),
                        List.of("first", "third"), "the latest deferred request is answered after the cooldown");
                h.assertTrue(PayloadThrottle.allow(p, cancel), "cancel after the cooldown");
            } finally {
                sent.close();
                remove(h, p);
            }
            h.succeed();
        });
    }

    /**
     * Runs {@code body} with the mod's en_us strings in {@link Language}, as on a dedicated server (Forge loads mod
     * language files in {@code handleServerStarting}, which the GameTest server never calls; api-notes §14).
     */
    private static void withModLanguage(Runnable body) {
        Language previous = Language.getInstance();
        Map<String, String> mod = new HashMap<>();
        try (InputStream in = VpMissions.class.getResourceAsStream("/assets/vpmissions/lang/en_us.json")) {
            Language.loadFromJson(Objects.requireNonNull(in, "en_us.json"), mod::put);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Language.inject(new Language() {
            @Override
            public String getOrDefault(String key, String fallback) {
                return mod.containsKey(key) ? mod.get(key) : previous.getOrDefault(key, fallback);
            }

            @Override
            public boolean has(String key) {
                return mod.containsKey(key) || previous.has(key);
            }

            @Override
            public boolean isDefaultRightToLeft() {
                return previous.isDefaultRightToLeft();
            }

            @Override
            public FormattedCharSequence getVisualOrder(FormattedText text) {
                return previous.getVisualOrder(text);
            }
        });
        try {
            body.run();
        } finally {
            Language.inject(previous);
        }
    }

    /** Deltas are merged per mission and sent at most once per tick (flushed at the end of the server tick). */
    static void deltasBatchedPerTick(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        boolean handedOver = false;
        try {
            UUID m1 = UUID.randomUUID();
            UUID m2 = UUID.randomUUID();
            MissionSync.queue(p, new ProgressChange(m1, 3, MissionStatus.ACTIVE, false));
            MissionSync.queue(p, new ProgressChange(m2, 1, MissionStatus.ACTIVE, false));
            MissionSync.queue(p, new ProgressChange(m1, 16, MissionStatus.READY_TO_TURN_IN, true));
            MissionSync.queue(p, new ProgressChange(m1, 16, MissionStatus.READY_TO_TURN_IN, false));
            List<MissionDelta.Change> pending = MissionSync.pending(p.getUUID());
            h.assertValueEqual(pending, List.of(
                    new MissionDelta.Change(m1, 16, MissionStatus.READY_TO_TURN_IN, true),
                    new MissionDelta.Change(m2, 1, MissionStatus.ACTIVE, false)), "merged pending changes");
            MissionSync.flush(h.getLevel().getServer());
            h.assertValueEqual(MissionSync.pending(p.getUUID()), List.of(), "pending after flush");

            ServerMissions.sendDelta(p, new ProgressChange(m2, 2, MissionStatus.ACTIVE, false));
            h.assertValueEqual(MissionSync.pending(p.getUUID()).size(), 1, "sendDelta queues");
            handedOver = true;
            h.runAfterDelay(2, () -> {
                try {
                    h.assertValueEqual(MissionSync.pending(p.getUUID()), List.of(), "flushed by the server tick");
                } finally {
                    remove(h, p);
                }
                h.succeed();
            });
        } finally {
            if (!handedOver) remove(h, p);
        }
    }

    /**
     * A full sync drops the queued deltas: nothing for missions no longer active, no stale values; a queued status
     * change of a still-active mission is kept with its current values (R7 READY toast).
     */
    static void fullSyncPrunesQueuedDeltas(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        try {
            PlayerMissionState s = ServerMissions.state(p);
            MissionInstance ready = ServerMissions.service().accept(s, offer("minecraft:iron_ore"), boardIssuer(), 0L);
            MissionInstance plain = ServerMissions.service().accept(s, offer("minecraft:iron_ore"), boardIssuer(), 0L);
            UUID gone = UUID.randomUUID();
            MissionSync.queue(p, new ProgressChange(ready.getId(), 10, MissionStatus.ACTIVE, false));
            MissionSync.queue(p, new ProgressChange(ready.getId(), 16, MissionStatus.READY_TO_TURN_IN, true));
            MissionSync.queue(p, new ProgressChange(gone, 1, MissionStatus.READY_TO_TURN_IN, true));
            MissionSync.queue(p, new ProgressChange(plain.getId(), 4, MissionStatus.ACTIVE, false));
            ServerMissions.service().addProgress(s, ready.getId(), 16); // current state: READY, progress 16
            ServerMissions.service().addProgress(s, plain.getId(), 6);

            ServerMissions.markDirtyAndSync(p);
            h.assertValueEqual(MissionSync.pending(p.getUUID()), List.of(
                    new MissionDelta.Change(ready.getId(), 16, MissionStatus.READY_TO_TURN_IN, true)),
                    "pending after a full sync");
            MissionSync.flush(h.getLevel().getServer());
            MissionSync.full(p);
            h.assertValueEqual(MissionSync.pending(p.getUUID()), List.of(), "nothing queued, nothing kept");
        } finally {
            remove(h, p);
        }
        h.succeed();
    }

    /** RANK_TOO_LOW: a novice cannot take an apprentice offer, and the offer is not consumed. */
    static void acceptRankTooLowKeepsOffer(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = placeBoard(h);
        Issuer issuer = IssuerResolver.board(level, pos);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        try {
            OfferStore.offersFor(level, issuer); // fixes the current cycle
            if (!(level.getBlockEntity(pos) instanceof MissionBoardBlockEntity board)) {
                throw new IllegalStateException("no mission board block entity");
            }
            MissionOffer high = new MissionOffer(UUID.randomUUID(), "vpmissions:mine_iron",
                    new ObjectiveSpec(ObjectiveKind.MINE_BLOCK, "minecraft:iron_ore", 16), Tier.UNCOMMON,
                    new RewardSpec(200, "vpmissions:rewards/uncommon"), 72000L, Rank.APPRENTICE);
            board.set(List.of(high), board.cycle());
            p.setPos(Vec3.atCenterOf(pos).add(2, 0, 0));

            h.assertValueEqual(ServerPayloadHandlers.accept(p, AcceptOffer.of(issuer, high.offerId())),
                    ActionResult.RANK_TOO_LOW, "novice accepts an apprentice offer");
            h.assertValueEqual(ActionResult.RANK_TOO_LOW.messageKey(), "vpmissions.msg.rank_too_low", "message key");
            h.assertValueEqual(ServerMissions.state(p).active().size(), 0, "missions after a refused accept");
            h.assertTrue(offered(level, issuer, high.offerId()), "offer not consumed");
        } finally {
            remove(h, p);
        }
        h.succeed();
    }

    /** Every payload survives its stream codec; the S→C ones update the client cache and notify listeners. */
    static void payloadsRoundTripIntoCache(GameTestHelper h) {
        PlayerMissionState s = new PlayerMissionState();
        MissionOffer offer = offer("minecraft:iron_ore");
        MissionInstance m = ServerMissions.service().accept(s, offer, boardIssuer(), 100L);
        ClientMissionCache cache = new ClientMissionCache();
        AtomicInteger changes = new AtomicInteger();
        Runnable unsubscribe = cache.onChange(changes::incrementAndGet);

        cache.apply(roundTrip(h, SyncActiveMissions.STREAM_CODEC, SyncActiveMissions.of(s.active())));
        h.assertValueEqual(cache.active().size(), 1, "cached missions");
        h.assertValueEqual(cache.active().get(0).getId(), m.getId(), "cached mission id");
        h.assertValueEqual(cache.active().get(0).getIssuer(), boardIssuer(), "cached mission issuer");

        PlayerMissionState ranked = new PlayerMissionState(List.of(), List.of(), 45);
        ranked.stats().setByStatus(MissionStatus.COMPLETED, 4);
        ranked.stats().setCompletedByKind(ObjectiveKind.KILL_BOSS, 1);
        ranked.stats().bossesKilled().put("minecraft:wither", 1);
        cache.apply(roundTrip(h, SyncRank.STREAM_CODEC, SyncRank.of(ranked)));
        h.assertValueEqual(cache.rankPoints(), 45, "cached rank points");
        h.assertValueEqual(cache.rank(), Rank.ADVENTURER, "cached rank");
        h.assertValueEqual(cache.stats().byStatus(MissionStatus.COMPLETED), 4, "cached completed count");
        h.assertValueEqual(cache.stats().completedByKind(ObjectiveKind.KILL_BOSS), 1, "cached boss missions");
        h.assertValueEqual(cache.stats().bossesKilled().get("minecraft:wither"), 1, "cached bosses killed");

        cache.apply(roundTrip(h, MissionDelta.STREAM_CODEC, new MissionDelta(List.of(
                new MissionDelta.Change(m.getId(), 16, MissionStatus.READY_TO_TURN_IN, true),
                new MissionDelta.Change(UUID.randomUUID(), 1, MissionStatus.ACTIVE, false)))));
        h.assertValueEqual(cache.active().get(0).getProgress(), 16, "progress after delta");
        h.assertValueEqual(cache.active().get(0).getStatus(), MissionStatus.READY_TO_TURN_IN, "status after delta");
        h.assertValueEqual(cache.active().size(), 1, "unknown mission in a delta is ignored");

        OpenBoardScreen screen = OpenBoardScreen.of(boardIssuer(), List.of(offer), List.of(m.getId()),
                List.of(List.of("minecraft:bread", "minecraft:emerald")), 1.5, true);
        cache.apply(roundTrip(h, OpenBoardScreen.STREAM_CODEC, screen));
        OpenBoardScreen got = cache.board().orElseThrow();
        h.assertValueEqual(got.issuer(), boardIssuer(), "screen issuer");
        h.assertValueEqual(got.offers(), List.of(offer), "screen offers");
        h.assertValueEqual(got.turnInIds(), List.of(m.getId()), "screen turn-ins");
        h.assertValueEqual(got.lootItems(), List.of(List.of("minecraft:bread", "minecraft:emerald")), "screen loot");
        h.assertValueEqual(got.xpMultiplier(), 1.5, "screen XP multiplier (M4)");
        h.assertTrue(got.refresh(), "screen refresh flag (R24)");

        cache.apply(roundTrip(h, HistoryPage.STREAM_CODEC, HistoryPage.of(HistoryFilter.COMPLETED, "iron", 1, 21, List.of(m))));
        HistoryPage page = cache.history().orElseThrow();
        h.assertValueEqual(page.page(), 1, "history page");
        h.assertValueEqual(page.totalPages(), 2, "history total pages");
        h.assertValueEqual(page.query(), "iron", "history query");
        h.assertValueEqual(page.entries().get(0).getId(), m.getId(), "history entry");
        h.assertValueEqual(changes.get(), 5, "one change notification per payload");

        unsubscribe.run();
        cache.apply(roundTrip(h, SyncActiveMissions.STREAM_CODEC, SyncActiveMissions.of(List.of())));
        h.assertValueEqual(cache.active().size(), 0, "full sync replaces the list");
        h.assertValueEqual(changes.get(), 5, "no notification after unsubscribing");
        cache.clear();
        h.assertValueEqual(cache.rankPoints(), 0, "rank after clear");
        h.assertTrue(cache.board().isEmpty() && cache.history().isEmpty(), "screens after clear");

        AcceptOffer accept = AcceptOffer.of(boardIssuer(), offer.offerId());
        h.assertValueEqual(roundTrip(h, AcceptOffer.STREAM_CODEC, accept), accept, "AcceptOffer codec");
        h.assertValueEqual(accept.issuer(), boardIssuer(), "AcceptOffer issuer");
        TurnIn turnIn = TurnIn.of(m.getId(), boardIssuer());
        h.assertValueEqual(roundTrip(h, TurnIn.STREAM_CODEC, turnIn), turnIn, "TurnIn codec");
        CancelMission cancel = new CancelMission(m.getId());
        h.assertValueEqual(roundTrip(h, CancelMission.STREAM_CODEC, cancel), cancel, "CancelMission codec");
        RequestHistory request = new RequestHistory(HistoryFilter.CANCELLED_OR_EXPIRED, "zombie", 3);
        h.assertValueEqual(roundTrip(h, RequestHistory.STREAM_CODEC, request), request, "RequestHistory codec");
        h.succeed();
    }

    /** R6: the possible items of a loot table, following nested tables; unknown table → nothing. */
    static void lootPreviewListsItems(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        List<String> fish = LootPreview.possibleItems(server, "minecraft:gameplay/fishing/fish");
        h.assertValueEqual(fish, List.of("minecraft:cod", "minecraft:salmon", "minecraft:tropical_fish",
                "minecraft:pufferfish"), "fish table items");
        List<String> fishing = LootPreview.possibleItems(server, "minecraft:gameplay/fishing");
        h.assertTrue(fishing.containsAll(fish), "nested fish table followed");
        h.assertTrue(fishing.contains("minecraft:name_tag"), "nested treasure table followed");
        h.assertValueEqual(LootPreview.possibleItems(server, "vpmissions:no_such_table"), List.of(), "unknown table");
        h.assertValueEqual(LootPreview.possibleItems(server, "not a valid id"), List.of(), "invalid id");
        h.succeed();
    }

    /** OpenBoardScreen carries the offers, the missions that can be turned in here and one loot list per offer. */
    static void openScreenListsOffersTurnInsAndLoot(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = placeBoard(h);
        Issuer board = IssuerResolver.board(level, pos);
        Villager villager = villager(h);
        Issuer villagerIssuer = IssuerResolver.villager(villager).orElseThrow();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        try {
            PlayerMissionState s = ServerMissions.state(p);
            MissionInstance boardMission = ServerMissions.service().accept(s, offer("minecraft:iron_ore"), board, 0L);
            MissionInstance villagerMission = ServerMissions.service().accept(s, offer("minecraft:iron_ore"), villagerIssuer, 0L);

            OpenBoardScreen atBoard = IssuerInteractions.screenFor(p, level, board, false);
            h.assertValueEqual(atBoard.issuer(), board, "screen issuer");
            h.assertValueEqual(atBoard.offers(), OfferStore.offersFor(level, board), "screen offers");
            h.assertValueEqual(atBoard.lootItems().size(), atBoard.offers().size(), "one loot list per offer");
            h.assertValueEqual(atBoard.turnInIds(), List.of(boardMission.getId()), "board turn-ins while villager lives");
            h.assertValueEqual(atBoard.xpMultiplier(), VpmServerConfig.XP_MULTIPLIER.get(), "server XP multiplier sent (M4)");

            OpenBoardScreen atVillager = IssuerInteractions.screenFor(p, level, villagerIssuer, false);
            h.assertValueEqual(atVillager.turnInIds(), List.of(villagerMission.getId()), "villager turn-ins");

            villager.discard();
            h.assertValueEqual(IssuerInteractions.screenFor(p, level, board, false).turnInIds(),
                    List.of(boardMission.getId(), villagerMission.getId()), "board turn-ins after the villager is gone");
        } finally {
            remove(h, p);
        }
        h.succeed();
    }

    // ---- helpers ----

    private static <T> T roundTrip(GameTestHelper h, StreamCodec<RegistryFriendlyByteBuf, T> codec, T value) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        try {
            codec.encode(buf, value);
            T decoded = codec.decode(buf);
            h.assertValueEqual(buf.readableBytes(), 0, "bytes left after decoding " + value.getClass().getSimpleName());
            return decoded;
        } finally {
            buf.release();
        }
    }

    private static boolean offered(ServerLevel level, Issuer issuer, UUID offerId) {
        return OfferStore.offersFor(level, issuer).stream().anyMatch(o -> o.offerId().equals(offerId));
    }

    private static BlockPos placeBoard(GameTestHelper h) {
        h.setBlock(BOARD_REL, VpmBlocks.MISSION_BOARD.get().defaultBlockState());
        return h.absolutePos(BOARD_REL);
    }

    private static Villager villager(GameTestHelper h) {
        Villager v = h.spawn(EntityTypes.VILLAGER, VILLAGER_REL);
        v.setNoAi(true);
        v.setVillagerData(v.getVillagerData().withProfession(h.getLevel().registryAccess(), VillagerProfession.ARMORER)
                .withLevel(1));
        return v;
    }

    private static void remove(GameTestHelper h, ServerPlayer p) {
        h.getLevel().getServer().getPlayerList().remove(p);
    }

    /**
     * Replaces the board's generated offers with four novice-rank ones: the bundled templates make generated offers
     * span every tier, but these tests exercise accepting, not generation.
     */
    private static List<MissionOffer> noviceBoardOffers(ServerLevel level, BlockPos pos, Issuer issuer) {
        OfferStore.offersFor(level, issuer); // fixes the current cycle
        if (!(level.getBlockEntity(pos) instanceof MissionBoardBlockEntity board)) {
            throw new IllegalStateException("no mission board block entity");
        }
        List<MissionOffer> offers = List.of(offer("minecraft:iron_ore"), offer("minecraft:coal_ore"),
                offer("minecraft:gold_ore"), offer("minecraft:copper_ore"));
        board.set(offers, board.cycle());
        return offers;
    }

    private static Issuer boardIssuer() {
        return new Issuer(IssuerType.BOARD, "minecraft:overworld", 0L, null, null, null);
    }

    /** A unique template id per offer: a template can be active only once per player (fix M2). */
    private static MissionOffer offer(String target) {
        return new MissionOffer(UUID.randomUUID(), "vpmissions:test_" + UUID.randomUUID(),
                new ObjectiveSpec(ObjectiveKind.MINE_BLOCK, target, 16), Tier.COMMON,
                new RewardSpec(80, "vpmissions:rewards/common"), 72000L, Rank.NOVICE);
    }

    private static MissionInstance closed(ObjectiveKind kind, String target, MissionStatus status) {
        MissionInstance m = new MissionInstance(UUID.randomUUID(), "vpmissions:test", new ObjectiveSpec(kind, target, 1),
                Tier.COMMON, new RewardSpec(10, "vpmissions:rewards/common"), boardIssuer(), 0L, null);
        m.setStatus(status);
        return m;
    }
}
