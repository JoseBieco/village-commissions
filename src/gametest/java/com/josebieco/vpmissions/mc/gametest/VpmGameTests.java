package com.josebieco.vpmissions.mc.gametest;

import com.josebieco.vpmissions.VpMissions;
import com.josebieco.vpmissions.core.model.Issuer;
import com.josebieco.vpmissions.core.model.IssuerType;
import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.MissionOffer;
import com.josebieco.vpmissions.core.model.ObjectiveKind;
import com.josebieco.vpmissions.core.model.ObjectiveSpec;
import com.josebieco.vpmissions.core.model.Rank;
import com.josebieco.vpmissions.core.model.RewardSpec;
import com.josebieco.vpmissions.core.model.Tier;
import com.josebieco.vpmissions.core.state.PlayerMissionState;
import com.josebieco.vpmissions.core.template.MissionTemplate;
import com.josebieco.vpmissions.mc.data.Attachments;
import com.josebieco.vpmissions.mc.data.MissionTemplateLoader;
import com.josebieco.vpmissions.mc.data.PlacedBlocksAttachment;
import com.josebieco.vpmissions.mc.data.PlayerMissionAttachment;
import com.josebieco.vpmissions.mc.data.VillagerOffersAttachment;
import com.josebieco.vpmissions.mc.service.ServerMissions;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/**
 * GameTests, registered the vanilla way (ruling R9): each function here has a matching
 * {@code data/vpmissions/test_instance/<name>.json} using the {@code vpmissions:empty3x3x3} structure.
 */
public final class VpmGameTests {
    public static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS =
            DeferredRegister.create(Registries.TEST_FUNCTION, VpMissions.MODID);

    public static final RegistryObject<Consumer<GameTestHelper>> TEMPLATES_LOADED =
            TEST_FUNCTIONS.register("templates_loaded", () -> VpmGameTests::templatesLoaded);
    public static final RegistryObject<Consumer<GameTestHelper>> STATE_SURVIVES_DEATH =
            TEST_FUNCTIONS.register("state_survives_death", () -> VpmGameTests::stateSurvivesDeath);
    public static final RegistryObject<Consumer<GameTestHelper>> UNREADABLE_STATE_PRESERVED =
            TEST_FUNCTIONS.register("unreadable_state_preserved", () -> VpmGameTests::unreadableStatePreserved);
    public static final RegistryObject<Consumer<GameTestHelper>> VILLAGER_OFFERS_ROUND_TRIP =
            TEST_FUNCTIONS.register("villager_offers_round_trip", () -> VpmGameTests::villagerOffersRoundTrip);
    public static final RegistryObject<Consumer<GameTestHelper>> PLACED_BLOCKS_ROUND_TRIP =
            TEST_FUNCTIONS.register("placed_blocks_round_trip", () -> VpmGameTests::placedBlocksRoundTrip);
    public static final RegistryObject<Consumer<GameTestHelper>> BOARD_OFFERS_STABLE_WITHIN_CYCLE =
            TEST_FUNCTIONS.register("board_offers_stable_within_cycle", () -> BoardGameTests::boardOffersStableWithinCycle);
    public static final RegistryObject<Consumer<GameTestHelper>> BOARD_OFFERS_REFRESH_NEXT_CYCLE =
            TEST_FUNCTIONS.register("board_offers_refresh_next_cycle", () -> BoardGameTests::boardOffersRefreshNextCycle);
    public static final RegistryObject<Consumer<GameTestHelper>> TAKE_IS_ATOMIC =
            TEST_FUNCTIONS.register("take_is_atomic", () -> BoardGameTests::takeIsAtomic);
    public static final RegistryObject<Consumer<GameTestHelper>> NITWIT_HAS_NO_OFFERS =
            TEST_FUNCTIONS.register("nitwit_has_no_offers", () -> BoardGameTests::nitwitHasNoOffers);
    public static final RegistryObject<Consumer<GameTestHelper>> VILLAGER_OFFER_SLOTS =
            TEST_FUNCTIONS.register("villager_offer_slots", () -> BoardGameTests::villagerOfferSlots);
    public static final RegistryObject<Consumer<GameTestHelper>> BOARD_OFFERS_PERSIST =
            TEST_FUNCTIONS.register("board_offers_persist", () -> BoardGameTests::boardOffersPersist);
    public static final RegistryObject<Consumer<GameTestHelper>> SHIFT_CLICK_VILLAGER_OPENS_MISSIONS =
            TEST_FUNCTIONS.register("shift_click_villager_opens_missions", () -> BoardGameTests::shiftClickVillagerOpensMissions);
    public static final RegistryObject<Consumer<GameTestHelper>> REPLACED_BOARD_GETS_FRESH_OFFERS =
            TEST_FUNCTIONS.register("replaced_board_gets_fresh_offers", () -> BoardGameTests::replacedBoardGetsFreshOffers);
    public static final RegistryObject<Consumer<GameTestHelper>> BOARD_CONTENT_LOADED =
            TEST_FUNCTIONS.register("board_content_loaded", () -> BoardGameTests::boardContentLoaded);
    public static final RegistryObject<Consumer<GameTestHelper>> BOSS_FILTER_APPLIES_TO_GENERATION =
            TEST_FUNCTIONS.register("boss_filter_applies_to_generation", () -> BoardGameTests::bossFilterAppliesToGeneration);
    public static final RegistryObject<Consumer<GameTestHelper>> WALL_BOARD_NEEDS_SUPPORT =
            TEST_FUNCTIONS.register("wall_board_needs_support", () -> BoardGameTests::wallBoardNeedsSupport);
    public static final RegistryObject<Consumer<GameTestHelper>> BOARD_HALVES_BREAK_TOGETHER =
            TEST_FUNCTIONS.register("board_halves_break_together", () -> BoardGameTests::boardHalvesBreakTogether);
    public static final RegistryObject<Consumer<GameTestHelper>> ACCEPT_VIA_HANDLER_VALIDATES =
            TEST_FUNCTIONS.register("accept_via_handler_validates", () -> NetGameTests::acceptViaHandlerValidates);
    public static final RegistryObject<Consumer<GameTestHelper>> ACCEPT_RACE_AND_SLOTS =
            TEST_FUNCTIONS.register("accept_race_and_slots", () -> NetGameTests::acceptRaceAndSlots);
    public static final RegistryObject<Consumer<GameTestHelper>> TURN_IN_VIA_HANDLER_VALIDATES =
            TEST_FUNCTIONS.register("turn_in_via_handler_validates", () -> NetGameTests::turnInViaHandlerValidates);
    public static final RegistryObject<Consumer<GameTestHelper>> CANCEL_AND_HISTORY_VIA_HANDLER =
            TEST_FUNCTIONS.register("cancel_and_history_via_handler", () -> NetGameTests::cancelAndHistoryViaHandler);
    public static final RegistryObject<Consumer<GameTestHelper>> HISTORY_QUERY_FILTERS_AND_SEARCHES =
            TEST_FUNCTIONS.register("history_query_filters_and_searches", () -> NetGameTests::historyQueryFiltersAndSearches);
    public static final RegistryObject<Consumer<GameTestHelper>> PAYLOAD_THROTTLE_IGNORES_SAME_TICK_REPEATS =
            TEST_FUNCTIONS.register("payload_throttle_ignores_same_tick_repeats", () -> NetGameTests::payloadThrottleIgnoresSameTickRepeats);
    public static final RegistryObject<Consumer<GameTestHelper>> DELTAS_BATCHED_PER_TICK =
            TEST_FUNCTIONS.register("deltas_batched_per_tick", () -> NetGameTests::deltasBatchedPerTick);
    public static final RegistryObject<Consumer<GameTestHelper>> FULL_SYNC_PRUNES_QUEUED_DELTAS =
            TEST_FUNCTIONS.register("full_sync_prunes_queued_deltas", () -> NetGameTests::fullSyncPrunesQueuedDeltas);
    public static final RegistryObject<Consumer<GameTestHelper>> ACCEPT_RANK_TOO_LOW_KEEPS_OFFER =
            TEST_FUNCTIONS.register("accept_rank_too_low_keeps_offer", () -> NetGameTests::acceptRankTooLowKeepsOffer);
    public static final RegistryObject<Consumer<GameTestHelper>> PAYLOADS_ROUND_TRIP_INTO_CACHE =
            TEST_FUNCTIONS.register("payloads_round_trip_into_cache", () -> NetGameTests::payloadsRoundTripIntoCache);
    public static final RegistryObject<Consumer<GameTestHelper>> LOOT_PREVIEW_LISTS_ITEMS =
            TEST_FUNCTIONS.register("loot_preview_lists_items", () -> NetGameTests::lootPreviewListsItems);
    public static final RegistryObject<Consumer<GameTestHelper>> OPEN_SCREEN_LISTS_OFFERS_TURN_INS_AND_LOOT =
            TEST_FUNCTIONS.register("open_screen_lists_offers_turn_ins_and_loot", () -> NetGameTests::openScreenListsOffersTurnInsAndLoot);

    public static final RegistryObject<Consumer<GameTestHelper>> MINE_COUNTS_NATURAL_ORE =
            TEST_FUNCTIONS.register("mine_counts_natural_ore", () -> TrackerGameTests::mineCountsNaturalOre);
    public static final RegistryObject<Consumer<GameTestHelper>> MINE_PLACED_ORE_DOES_NOT_COUNT =
            TEST_FUNCTIONS.register("mine_placed_ore_does_not_count", () -> TrackerGameTests::minePlacedOreDoesNotCount);
    public static final RegistryObject<Consumer<GameTestHelper>> KILL_COUNTS_ONLY_PLAYER_FINAL_BLOW =
            TEST_FUNCTIONS.register("kill_counts_only_player_final_blow", () -> TrackerGameTests::killCountsOnlyPlayerFinalBlow);
    public static final RegistryObject<Consumer<GameTestHelper>> COLLECT_TRACKS_INVENTORY_AND_REVERTS =
            TEST_FUNCTIONS.register("collect_tracks_inventory_and_reverts", () -> TrackerGameTests::collectTracksInventoryAndReverts);
    public static final RegistryObject<Consumer<GameTestHelper>> COLLECT_IGNORES_SHULKER_CONTENTS =
            TEST_FUNCTIONS.register("collect_ignores_shulker_contents", () -> TrackerGameTests::collectIgnoresShulkerContents);
    public static final RegistryObject<Consumer<GameTestHelper>> CRAFT_COUNTS_SHIFT_CLICK =
            TEST_FUNCTIONS.register("craft_counts_shift_click", () -> TrackerGameTests::craftCountsShiftClick);
    public static final RegistryObject<Consumer<GameTestHelper>> BOSS_CREDITS_ALL_PARTICIPANTS_IN_RADIUS =
            TEST_FUNCTIONS.register("boss_credits_all_participants_in_radius", () -> TrackerGameTests::bossCreditsAllParticipantsInRadius);
    public static final RegistryObject<Consumer<GameTestHelper>> VISIT_BIOME =
            TEST_FUNCTIONS.register("visit_biome", () -> TrackerGameTests::visitBiome);
    public static final RegistryObject<Consumer<GameTestHelper>> BREED_CREDITS_LOVE_CAUSE =
            TEST_FUNCTIONS.register("breed_credits_love_cause", () -> TrackerGameTests::breedCreditsLoveCause);

    public static final RegistryObject<Consumer<GameTestHelper>> TURN_IN_GRANTS_XP_AND_ITEMS =
            TEST_FUNCTIONS.register("turn_in_grants_xp_and_items", () -> RewardGameTests::turnInGrantsXpAndItems);
    public static final RegistryObject<Consumer<GameTestHelper>> TURN_IN_COLLECT_CONSUMES_ITEMS =
            TEST_FUNCTIONS.register("turn_in_collect_consumes_items", () -> RewardGameTests::turnInCollectConsumesItems);
    public static final RegistryObject<Consumer<GameTestHelper>> TURN_IN_FULL_INVENTORY_DROPS =
            TEST_FUNCTIONS.register("turn_in_full_inventory_drops", () -> RewardGameTests::turnInFullInventoryDrops);
    public static final RegistryObject<Consumer<GameTestHelper>> VILLAGER_MISSION_AT_OTHER_VILLAGER_REJECTED =
            TEST_FUNCTIONS.register("villager_mission_at_other_villager_rejected", () -> RewardGameTests::villagerMissionAtOtherVillagerRejected);
    public static final RegistryObject<Consumer<GameTestHelper>> EXPIRES_AFTER_DEADLINE =
            TEST_FUNCTIONS.register("expires_after_deadline", () -> RewardGameTests::expiresAfterDeadline);
    public static final RegistryObject<Consumer<GameTestHelper>> EXPIRES_ON_LOGIN_WHEN_OFFLINE_PAST_DEADLINE =
            TEST_FUNCTIONS.register("expires_on_login_when_offline_past_deadline", () -> RewardGameTests::expiresOnLoginWhenOfflinePastDeadline);
    public static final RegistryObject<Consumer<GameTestHelper>> MISSION_EVENT_PAYLOADS =
            TEST_FUNCTIONS.register("mission_event_payloads", () -> RewardGameTests::missionEventPayloads);
    public static final RegistryObject<Consumer<GameTestHelper>> REWARD_TABLES_RESPECT_TIERS =
            TEST_FUNCTIONS.register("reward_tables_respect_tiers", () -> RewardGameTests::rewardTablesRespectTiers);
    public static final RegistryObject<Consumer<GameTestHelper>> TURN_IN_PAST_DEADLINE_EXPIRES =
            TEST_FUNCTIONS.register("turn_in_past_deadline_expires", () -> RewardGameTests::turnInPastDeadlineExpires);
    public static final RegistryObject<Consumer<GameTestHelper>> TURN_IN_RANK_UP_VIA_HANDLER =
            TEST_FUNCTIONS.register("turn_in_rank_up_via_handler", () -> RewardGameTests::turnInRankUpViaHandler);

    public static final RegistryObject<Consumer<GameTestHelper>> GIVE_AND_COMPLETE_COMMANDS =
            TEST_FUNCTIONS.register("give_and_complete_commands", () -> CommandGameTests::giveAndCompleteCommands);
    public static final RegistryObject<Consumer<GameTestHelper>> REFRESH_COMMAND =
            TEST_FUNCTIONS.register("refresh_command", () -> CommandGameTests::refreshCommand);

    public static final RegistryObject<Consumer<GameTestHelper>> VILLAGE_BOARD_POOLS_INJECTED =
            TEST_FUNCTIONS.register("village_board_pools_injected", () -> WorldgenGameTests::villageBoardPoolsInjected);
    public static final RegistryObject<Consumer<GameTestHelper>> VILLAGE_BOARD_PIECE_GETS_FRESH_SALT =
            TEST_FUNCTIONS.register("village_board_piece_gets_fresh_salt", () -> WorldgenGameTests::villageBoardPieceGetsFreshSalt);

    private VpmGameTests() {}

    /** The example template shipped in data/vpmissions/vpmissions/missions is loaded and indexed by "<ns>:<path>". */
    public static void templatesLoaded(GameTestHelper h) {
        Optional<MissionTemplate> t = MissionTemplateLoader.current().get("vpmissions:mine_iron");
        h.assertTrue(t.isPresent(), "template vpmissions:mine_iron not loaded");
        h.assertValueEqual(t.get().kind(), ObjectiveKind.MINE_BLOCK, "kind");
        h.assertValueEqual(t.get().target(), "#minecraft:iron_ores", "target");
        h.assertValueEqual(t.get().tier(), Tier.COMMON, "tier");
        h.succeed();
    }

    /**
     * Gives a mission through ServerMissions, kills the mock player and respawns it through the real
     * {@link PlayerList#respawn} death path (fires PlayerEvent.Clone with wasDeath=true), then runs the
     * End-return path (keepAllPlayerData=true, wasDeath=false). The mission must survive both.
     */
    @SuppressWarnings("removal") // makeMockServerPlayerInLevel is the only in-level (PlayerList) mock player in 26.3
    public static void stateSurvivesDeath(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PlayerList players = level.getServer().getPlayerList();
        ServerPlayer player = h.makeMockServerPlayerInLevel();

        MissionOffer offer = sampleOffer();
        Issuer issuer = new Issuer(IssuerType.BOARD, "minecraft:overworld", 0L, null, null, null);
        PlayerMissionState state = ServerMissions.state(player);
        MissionInstance given = ServerMissions.service().accept(state, offer, issuer, level.getGameTime());
        ServerMissions.service().addProgress(state, given.getId(), 3);
        ServerMissions.markDirtyAndSync(player);

        player.kill(level);
        ServerPlayer respawned = players.respawn(player, false, Entity.RemovalReason.KILLED);
        h.assertTrue(respawned != player, "respawn must create a new player object");
        assertHasMission(h, respawned, given, "after death");

        ServerPlayer backFromEnd = players.respawn(respawned, true, Entity.RemovalReason.CHANGED_DIMENSION);
        h.assertTrue(backFromEnd != respawned, "End return must create a new player object");
        assertHasMission(h, backFromEnd, given, "after End return");

        players.remove(backFromEnd);
        h.succeed();
    }

    private static void assertHasMission(GameTestHelper h, ServerPlayer p, MissionInstance expected, String when) {
        PlayerMissionState s = ServerMissions.state(p);
        h.assertValueEqual(s.active().size(), 1, "active missions " + when);
        MissionInstance m = s.active().get(0);
        h.assertValueEqual(m.getId(), expected.getId(), "mission id " + when);
        h.assertValueEqual(m.getProgress(), 3, "progress " + when);
        h.assertValueEqual(m.getTemplateId(), "vpmissions:mine_iron", "template " + when);
    }

    /** Ruling R12: an unreadable stored state (unknown version or corrupt) is written back untouched. */
    public static void unreadableStatePreserved(GameTestHelper h) {
        String futureVersion = "{\"v\":99,\"rankPoints\":40,\"active\":[],\"history\":[]}";
        String corrupt = "{not json";
        for (String raw : new String[] {futureVersion, corrupt}) {
            CompoundTag stored = new CompoundTag();
            stored.putString(PlayerMissionAttachment.KEY_STATE, raw);
            PlayerMissionAttachment a = new PlayerMissionAttachment();
            a.deserialize(stored);
            h.assertValueEqual(a.serialize().getStringOr(PlayerMissionAttachment.KEY_STATE, ""), raw,
                    "unmodified unreadable state written back");

            a.markDirty(); // the player then changes something: new state saved, raw kept aside
            CompoundTag after = a.serialize();
            h.assertValueEqual(after.getStringOr(PlayerMissionAttachment.KEY_UNREADABLE, ""), raw,
                    "raw state kept after a change");
            PlayerMissionAttachment reloaded = new PlayerMissionAttachment();
            reloaded.deserialize(after);
            h.assertValueEqual(reloaded.serialize().getStringOr(PlayerMissionAttachment.KEY_UNREADABLE, ""), raw,
                    "raw state kept across reloads");
        }
        h.succeed();
    }

    /** A spawned villager carries the offers capability, and offers + cycle survive serialization. */
    public static void villagerOffersRoundTrip(GameTestHelper h) {
        Villager villager = h.spawn(EntityTypes.VILLAGER, new BlockPos(1, 1, 1));
        Optional<VillagerOffersAttachment> attached = Attachments.villager(villager);
        h.assertTrue(attached.isPresent(), "villager has no offers capability");
        h.assertValueEqual(attached.get().cycle(), VillagerOffersAttachment.NO_CYCLE, "fresh cycle");

        MissionOffer offer = sampleOffer();
        attached.get().set(List.of(offer), 7L);
        VillagerOffersAttachment copy = new VillagerOffersAttachment();
        copy.deserialize(attached.get().serialize());
        h.assertValueEqual(copy.cycle(), 7L, "cycle");
        h.assertValueEqual(copy.offers(), List.of(offer), "offers");

        CompoundTag corrupt = new CompoundTag();
        corrupt.putString("offers", "[{\"offerId\":\"nope\"}]");
        corrupt.putLong("cycle", 7L);
        copy.deserialize(corrupt);
        h.assertValueEqual(copy.offers(), List.of(), "offers after corrupt load");
        h.assertValueEqual(copy.cycle(), VillagerOffersAttachment.NO_CYCLE, "cycle after corrupt load");
        h.succeed();
    }

    /** Placed positions are tracked per chunk, removable, and survive the SavedData codec. */
    public static void placedBlocksRoundTrip(GameTestHelper h) {
        PlacedBlocksAttachment data = new PlacedBlocksAttachment();
        BlockPos a = new BlockPos(5, 64, 5);
        BlockPos b = new BlockPos(5, 65, 5);      // same chunk as a
        BlockPos c = new BlockPos(-40, 12, 300);  // another chunk
        h.assertTrue(data.add(a) && data.add(b) && data.add(c), "first adds return true");
        h.assertFalse(data.add(a), "duplicate add returns false");
        h.assertTrue(data.remove(b), "remove tracked");
        h.assertFalse(data.remove(b), "remove untracked");

        Tag encoded = PlacedBlocksAttachment.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        PlacedBlocksAttachment decoded = PlacedBlocksAttachment.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
        h.assertTrue(decoded.contains(a) && decoded.contains(c), "positions survive codec");
        h.assertFalse(decoded.contains(b), "removed position stays removed");
        h.assertTrue(PlacedBlocksAttachment.get(h.getLevel()) == PlacedBlocksAttachment.get(h.getLevel()),
                "one instance per level");
        h.succeed();
    }

    private static MissionOffer sampleOffer() {
        return new MissionOffer(UUID.randomUUID(), "vpmissions:mine_iron",
                new ObjectiveSpec(ObjectiveKind.MINE_BLOCK, "#minecraft:iron_ores", 16), Tier.COMMON,
                new RewardSpec(80, "vpmissions:rewards/common"), 72000L, Rank.NOVICE);
    }
}
