package com.josebieco.vpmissions.mc.gametest;

import com.josebieco.vpmissions.core.json.CoreJson;
import com.josebieco.vpmissions.core.model.GrantedRewards;
import com.josebieco.vpmissions.core.model.Issuer;
import com.josebieco.vpmissions.core.model.ItemReward;
import com.josebieco.vpmissions.core.model.Location;
import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.MissionOffer;
import com.josebieco.vpmissions.core.model.MissionStatus;
import com.josebieco.vpmissions.core.model.ObjectiveKind;
import com.josebieco.vpmissions.core.model.ObjectiveSpec;
import com.josebieco.vpmissions.core.model.Rank;
import com.josebieco.vpmissions.core.model.RewardSpec;
import com.josebieco.vpmissions.core.model.Tier;
import com.josebieco.vpmissions.core.reward.RewardCalculator;
import com.josebieco.vpmissions.core.state.PlayerMissionState;
import com.josebieco.vpmissions.core.state.TurnInResult;
import com.josebieco.vpmissions.mc.config.VpmServerConfig;
import com.josebieco.vpmissions.mc.data.Attachments;
import com.josebieco.vpmissions.mc.data.PlayerMissionAttachment;
import com.josebieco.vpmissions.mc.net.ActionResult;
import com.josebieco.vpmissions.mc.net.ServerPayloadHandlers;
import com.josebieco.vpmissions.mc.net.VpmNetwork;
import com.josebieco.vpmissions.mc.net.payloads.MissionEvent;
import com.josebieco.vpmissions.mc.net.payloads.SyncRank;
import com.josebieco.vpmissions.mc.net.payloads.TurnIn;
import com.josebieco.vpmissions.mc.registry.VpmBlocks;
import com.josebieco.vpmissions.mc.service.ExpiryTicker;
import com.josebieco.vpmissions.mc.service.IssuerResolver;
import com.josebieco.vpmissions.mc.service.LootPreview;
import com.josebieco.vpmissions.mc.service.ServerMissions;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;

/** Task 11 GameTests: turn-in with rewards (XP, loot, inventory/drop), item consumption, issuer rules and expiry. */
@SuppressWarnings("removal") // makeMockServerPlayerInLevel: the only in-level mock player in 26.3 (api-notes §14)
final class RewardGameTests {
    private static final BlockPos BOARD_REL = new BlockPos(1, 1, 1);

    private RewardGameTests() {}

    /** A ready mission turned in at a board grants the scaled XP (points) and the rolled loot, recorded in history. */
    static void turnInGrantsXpAndItems(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = placeBoard(h);
        Issuer board = IssuerResolver.board(level, pos);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        try {
            p.setPos(Vec3.atCenterOf(pos).add(2, 0, 0));
            PlayerMissionState s = ServerMissions.state(p);
            MissionInstance m = ServerMissions.service().accept(s, offer(ObjectiveKind.MINE_BLOCK, "minecraft:iron_ore", 4,
                    Tier.COMMON, 80, 72000L), board, level.getGameTime());
            ServerMissions.service().addProgress(s, m.getId(), 4);
            int xpBefore = p.totalExperience;

            h.assertValueEqual(ServerPayloadHandlers.turnIn(p, TurnIn.of(m.getId(), board)), ActionResult.OK, "turn in");
            MissionInstance done = s.history().peekFirst();
            h.assertValueEqual(done.getId(), m.getId(), "turned-in mission in history");
            h.assertValueEqual(done.getStatus(), MissionStatus.COMPLETED, "status");
            GrantedRewards g = done.getRewardsGranted();
            h.assertTrue(g != null, "rewards recorded");
            int xp = RewardCalculator.finalXp(80, VpmServerConfig.XP_MULTIPLIER.get());
            h.assertValueEqual(g.xp(), xp, "recorded XP");
            h.assertValueEqual(p.totalExperience - xpBefore, xp, "XP points given");
            h.assertFalse(g.items().isEmpty(), "the common table always gives items");
            for (Map.Entry<String, Integer> e : totals(g).entrySet()) {
                h.assertValueEqual(countInInventory(p, e.getKey()), e.getValue(), "inventory count of " + e.getKey());
            }
            Location at = done.getClosedLocation();
            h.assertTrue(at != null, "closed location recorded");
            h.assertValueEqual(at.dimension(), "minecraft:overworld", "location dimension");
            h.assertValueEqual(at.packedPos(), p.blockPosition().asLong(), "location position");
            h.assertTrue(at.biome().contains(":"), "location biome id");
        } finally {
            remove(h, p);
        }
        h.succeed();
    }

    /** COLLECT_ITEM: short → missing_items and nothing removed; enough → exactly count removed (main/hotbar/offhand). */
    static void turnInCollectConsumesItems(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = placeBoard(h);
        Issuer board = IssuerResolver.board(level, pos);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        try {
            p.setPos(Vec3.atCenterOf(pos).add(2, 0, 0));
            PlayerMissionState s = ServerMissions.state(p);
            MissionInstance m = ServerMissions.service().accept(s, offer(ObjectiveKind.COLLECT_ITEM, "minecraft:diamond", 5,
                    Tier.COMMON, 80, 72000L), board, level.getGameTime());
            TurnIn msg = TurnIn.of(m.getId(), board);

            // stale READY (progress says 5) but the items are gone: refused, progress corrected
            ServerMissions.service().setProgress(s, m.getId(), 5);
            h.assertValueEqual(ServerPayloadHandlers.turnIn(p, msg), ActionResult.MISSING_ITEMS, "ready but no items");
            h.assertValueEqual(m.getStatus(), MissionStatus.ACTIVE, "status after a refused stale turn-in");

            p.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 3));
            h.assertValueEqual(ServerPayloadHandlers.turnIn(p, msg), ActionResult.MISSING_ITEMS, "3 of 5 diamonds");
            h.assertValueEqual(ActionResult.MISSING_ITEMS.messageKey(), "vpmissions.msg.missing_items", "message key");
            h.assertValueEqual(countInInventory(p, "minecraft:diamond"), 3, "nothing removed when short");
            h.assertTrue(s.active().contains(m), "mission still active");

            p.getInventory().setItem(20, new ItemStack(Items.DIAMOND, 3));
            p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.DIAMOND, 1));
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND, 9)); // armor: not counted, not taken
            h.assertValueEqual(ServerPayloadHandlers.turnIn(p, msg), ActionResult.OK, "7 diamonds for 5");
            h.assertValueEqual(countInInventory(p, "minecraft:diamond"), 2, "exactly 5 removed");
            h.assertValueEqual(p.getItemBySlot(EquipmentSlot.HEAD).getCount(), 9, "armor untouched");
            h.assertValueEqual(s.history().peekFirst().getStatus(), MissionStatus.COMPLETED, "completed");
        } finally {
            remove(h, p);
        }
        h.succeed();
    }

    /** With a full inventory every rewarded item is dropped at the player's feet. */
    static void turnInFullInventoryDrops(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = placeBoard(h);
        Issuer board = IssuerResolver.board(level, pos);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        try {
            p.getAbilities().instabuild = false; // the mock is creative; creative inventories swallow overflow
            p.setPos(Vec3.atCenterOf(pos).add(2, 0, 0));
            List<ItemStack> slots = p.getInventory().getNonEquipmentItems();
            for (int i = 0; i < slots.size(); i++) p.getInventory().setItem(i, new ItemStack(Items.BEDROCK, 64));
            PlayerMissionState s = ServerMissions.state(p);
            MissionInstance m = ServerMissions.service().accept(s, offer(ObjectiveKind.MINE_BLOCK, "minecraft:iron_ore", 1,
                    Tier.COMMON, 80, 72000L), board, level.getGameTime());
            ServerMissions.service().addProgress(s, m.getId(), 1);

            h.assertValueEqual(ServerPayloadHandlers.turnIn(p, TurnIn.of(m.getId(), board)), ActionResult.OK, "turn in");
            GrantedRewards g = s.history().peekFirst().getRewardsGranted();
            h.assertTrue(g != null && !g.items().isEmpty(), "items granted");
            Map<String, Integer> dropped = new HashMap<>();
            for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(4))) {
                dropped.merge(BuiltInRegistries.ITEM.getKey(e.getItem().getItem()).toString(), e.getItem().getCount(), Integer::sum);
            }
            h.assertValueEqual(dropped, totals(g), "every granted item dropped");
            for (ItemStack slot : slots) h.assertTrue(slot.is(Items.BEDROCK) && slot.getCount() == 64, "inventory unchanged");
        } finally {
            remove(h, p);
        }
        h.succeed();
    }

    /** A villager mission can't be turned in at another living villager, only at its own. */
    static void villagerMissionAtOtherVillagerRejected(GameTestHelper h) {
        Villager own = villager(h, new BlockPos(0, 1, 0));
        Villager other = villager(h, new BlockPos(2, 1, 2));
        Issuer ownIssuer = IssuerResolver.villager(own).orElseThrow();
        Issuer otherIssuer = IssuerResolver.villager(other).orElseThrow();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        try {
            p.setPos(own.position().add(1, 0, 1));
            PlayerMissionState s = ServerMissions.state(p);
            MissionInstance m = ServerMissions.service().accept(s, offer(ObjectiveKind.MINE_BLOCK, "minecraft:iron_ore", 1,
                    Tier.COMMON, 80, 72000L), ownIssuer, h.getLevel().getGameTime());
            ServerMissions.service().addProgress(s, m.getId(), 1);

            h.assertValueEqual(ServerPayloadHandlers.turnIn(p, TurnIn.of(m.getId(), otherIssuer)),
                    ActionResult.WRONG_ISSUER, "at another villager");
            h.assertTrue(s.active().contains(m), "still active after the refusal");
            h.assertValueEqual(p.totalExperience, 0, "no XP after the refusal");
            h.assertValueEqual(ServerPayloadHandlers.turnIn(p, TurnIn.of(m.getId(), ownIssuer)), ActionResult.OK,
                    "at its own villager");
        } finally {
            remove(h, p);
        }
        h.succeed();
    }

    /** Not expired before the deadline; the server-tick ticker expires it once gameTime passes the deadline. */
    static void expiresAfterDeadline(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        PlayerMissionState s = ServerMissions.state(p);
        MissionInstance m = ServerMissions.service().accept(s, offer(ObjectiveKind.MINE_BLOCK, "minecraft:iron_ore", 4,
                Tier.COMMON, 80, 20L), boardAt(h), h.getLevel().getGameTime());
        long deadline = m.getDeadlineGameTime();
        h.assertValueEqual(ExpiryTicker.expire(p), List.of(), "nothing due before the deadline");
        h.assertTrue(s.active().contains(m), "active before the deadline");
        AtomicBoolean removed = new AtomicBoolean();
        h.succeedWhen(() -> {
            h.assertTrue(h.getLevel().getGameTime() >= deadline, "deadline reached");
            h.assertFalse(s.active().contains(m), "expired by the ticker");
            MissionInstance closed = s.history().peekFirst();
            h.assertValueEqual(closed.getId(), m.getId(), "expired mission in history");
            h.assertValueEqual(closed.getStatus(), MissionStatus.EXPIRED, "status");
            h.assertValueEqual(closed.getClosedAtGameTime(), deadline, "closed at the deadline");
            if (removed.compareAndSet(false, true)) remove(h, p);
        });
    }

    /** A deadline that passed while the player was offline expires on login, dated at the deadline. */
    static void expiresOnLoginWhenOfflinePastDeadline(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        try {
            PlayerMissionState s = ServerMissions.state(p);
            long now = h.getLevel().getGameTime();
            MissionInstance m = ServerMissions.service().accept(s, offer(ObjectiveKind.MINE_BLOCK, "minecraft:iron_ore", 4,
                    Tier.COMMON, 80, 50L), boardAt(h), now - 500L);
            long deadline = now - 450L;
            h.assertValueEqual(m.getDeadlineGameTime(), deadline, "deadline in the past");

            ForgeEventFactory.firePlayerLoggedIn(p);
            h.assertFalse(s.active().contains(m), "expired on login");
            MissionInstance closed = s.history().peekFirst();
            h.assertValueEqual(closed.getStatus(), MissionStatus.EXPIRED, "status");
            h.assertValueEqual(closed.getClosedAtGameTime(), deadline, "history records the deadline");
        } finally {
            remove(h, p);
        }
        h.succeed();
    }

    /** Turn-in events (with rank up) and expiry events survive the codec and carry the mission. */
    static void missionEventPayloads(GameTestHelper h) {
        PlayerMissionState s = new PlayerMissionState();
        MissionInstance m = ServerMissions.service().accept(s, offer(ObjectiveKind.MINE_BLOCK, "minecraft:iron_ore", 4,
                Tier.RARE, 500, 0L), boardAt(h), 0L);
        m.setRewardsGranted(new GrantedRewards(500, List.of(new ItemReward("minecraft:diamond", 2))));

        List<MissionEvent> plain = MissionEvent.turnedIn(m, new TurnInResult(Rank.NOVICE, Rank.NOVICE));
        h.assertValueEqual(plain.stream().map(MissionEvent::type).toList(), List.of(MissionEvent.Type.TURNED_IN),
                "turn-in without rank up");
        List<MissionEvent> up = MissionEvent.turnedIn(m, new TurnInResult(Rank.NOVICE, Rank.APPRENTICE));
        h.assertValueEqual(up.stream().map(MissionEvent::type).toList(),
                List.of(MissionEvent.Type.TURNED_IN, MissionEvent.Type.RANK_UP), "turn-in with rank up");
        h.assertValueEqual(up.get(1).rank(), Rank.APPRENTICE, "new rank");
        h.assertTrue(up.get(1).mission().isEmpty(), "rank up carries no mission");

        MissionEvent decoded = roundTrip(h, up.get(0));
        h.assertValueEqual(decoded.type(), MissionEvent.Type.TURNED_IN, "decoded type");
        MissionInstance got = decoded.mission().orElseThrow();
        h.assertValueEqual(got.getId(), m.getId(), "decoded mission");
        h.assertValueEqual(got.getRewardsGranted(), m.getRewardsGranted(), "decoded rewards");
        MissionEvent expired = roundTrip(h, MissionEvent.expired(m, Rank.VETERAN));
        h.assertValueEqual(expired.type(), MissionEvent.Type.EXPIRED, "expired type");
        h.assertValueEqual(expired.rank(), Rank.VETERAN, "expired rank");
        h.assertValueEqual(expired.mission().orElseThrow().getId(), m.getId(), "expired mission");
        h.succeed();
    }

    /** Vanilla items only; elytra and totem only in legendary; netherite only in epic and legendary. */
    static void rewardTablesRespectTiers(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        for (Tier t : Tier.values()) {
            List<String> items = LootPreview.possibleItems(server, "vpmissions:rewards/" + t.id());
            h.assertFalse(items.isEmpty(), "table " + t.id() + " has items");
            boolean legendary = t == Tier.LEGENDARY;
            boolean highTier = legendary || t == Tier.EPIC;
            for (String id : items) {
                h.assertTrue(id.startsWith("minecraft:"), t.id() + ": vanilla item " + id);
                if (id.equals("minecraft:elytra") || id.equals("minecraft:totem_of_undying")) {
                    h.assertTrue(legendary, id + " only in legendary, found in " + t.id());
                }
                if (id.contains("netherite")) h.assertTrue(highTier, id + " only in epic/legendary, found in " + t.id());
            }
            if (legendary) {
                h.assertTrue(items.contains("minecraft:elytra") && items.contains("minecraft:totem_of_undying"),
                        "legendary has elytra and totem");
            }
        }
        h.succeed();
    }

    /**
     * A READY mission whose deadline has passed (ticker not run yet) is expired by the turn-in itself: no rewards,
     * EXPIRED in history, EXPIRED event sent. The deadline is put in the past by accepting it in the past, which is
     * equivalent to advancing gameTime without moving the shared overworld clock under the other GameTests.
     */
    static void turnInPastDeadlineExpires(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = placeBoard(h);
        Issuer board = IssuerResolver.board(level, pos);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        List<Object> sent = new ArrayList<>();
        Runnable stopObserving = VpmNetwork.observeSends((to, msg) -> { if (to == p) sent.add(msg); });
        try {
            p.setPos(Vec3.atCenterOf(pos).add(2, 0, 0));
            PlayerMissionState s = ServerMissions.state(p);
            long now = level.getGameTime();
            MissionInstance m = ServerMissions.service().accept(s, offer(ObjectiveKind.MINE_BLOCK, "minecraft:iron_ore", 1,
                    Tier.COMMON, 80, 20L), board, now - 100L);
            ServerMissions.service().addProgress(s, m.getId(), 1);
            h.assertValueEqual(m.getStatus(), MissionStatus.READY_TO_TURN_IN, "ready before the turn-in");
            h.assertTrue(now >= m.getDeadlineGameTime(), "gameTime past the deadline");
            int xpBefore = p.totalExperience;

            h.assertValueEqual(ServerPayloadHandlers.turnIn(p, TurnIn.of(m.getId(), board)), ActionResult.IGNORED,
                    "turn-in of an overdue mission");
            h.assertValueEqual(p.totalExperience, xpBefore, "no XP");
            h.assertTrue(p.getInventory().getNonEquipmentItems().stream().allMatch(ItemStack::isEmpty), "no items");
            MissionInstance closed = s.history().peekFirst();
            h.assertValueEqual(closed.getId(), m.getId(), "mission in history");
            h.assertValueEqual(closed.getStatus(), MissionStatus.EXPIRED, "status");
            h.assertTrue(closed.getRewardsGranted() == null, "no rewards recorded");
            List<MissionEvent> events = sent.stream().filter(MissionEvent.class::isInstance).map(MissionEvent.class::cast).toList();
            h.assertValueEqual(events.stream().map(MissionEvent::type).toList(), List.of(MissionEvent.Type.EXPIRED),
                    "events sent");
            h.assertValueEqual(events.get(0).mission().orElseThrow().getId(), m.getId(), "expired event mission");
        } finally {
            stopObserving.run();
            remove(h, p);
        }
        h.succeed();
    }

    /** End to end: 9 rank points + a COMMON turn-in (1 point) through the handler → APPRENTICE, RANK_UP and SyncRank (points + stats) sent. */
    static void turnInRankUpViaHandler(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = placeBoard(h);
        Issuer board = IssuerResolver.board(level, pos);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        List<Object> sent = new ArrayList<>();
        Runnable stopObserving = VpmNetwork.observeSends((to, msg) -> { if (to == p) sent.add(msg); });
        try {
            // preset 9 points through the attachment's normal load path (restore constructor + CoreJson)
            CompoundTag saved = new CompoundTag();
            saved.putString(PlayerMissionAttachment.KEY_STATE,
                    CoreJson.write(new PlayerMissionState(List.of(), List.of(), 9)).toString());
            Attachments.player(p).orElseThrow().deserialize(saved);
            PlayerMissionState s = ServerMissions.state(p);
            h.assertValueEqual(s.rank(), Rank.NOVICE, "rank with 9 points");

            p.setPos(Vec3.atCenterOf(pos).add(2, 0, 0));
            MissionInstance m = ServerMissions.service().accept(s, offer(ObjectiveKind.MINE_BLOCK, "minecraft:iron_ore", 1,
                    Tier.COMMON, 80, 72000L), board, level.getGameTime());
            ServerMissions.service().addProgress(s, m.getId(), 1);
            sent.clear();

            h.assertValueEqual(ServerPayloadHandlers.turnIn(p, TurnIn.of(m.getId(), board)), ActionResult.OK, "turn in");
            h.assertValueEqual(ServerMissions.state(p).rankPoints(), 10, "rank points");
            h.assertValueEqual(ServerMissions.state(p).rank(), Rank.APPRENTICE, "rank");
            List<MissionEvent> events = sent.stream().filter(MissionEvent.class::isInstance).map(MissionEvent.class::cast).toList();
            h.assertValueEqual(events.stream().map(MissionEvent::type).toList(),
                    List.of(MissionEvent.Type.TURNED_IN, MissionEvent.Type.RANK_UP), "events sent");
            h.assertValueEqual(events.get(1).rank(), Rank.APPRENTICE, "RANK_UP rank");
            List<SyncRank> ranks = sent.stream().filter(SyncRank.class::isInstance).map(SyncRank.class::cast).toList();
            h.assertTrue(ranks.stream().anyMatch(r -> r.rankPoints() == 10
                    && r.stats().byStatus(MissionStatus.COMPLETED) == 1
                    && r.stats().completedByKind(ObjectiveKind.MINE_BLOCK) == 1), "SyncRank(10, 1 completed) sent");
        } finally {
            stopObserving.run();
            remove(h, p);
        }
        h.succeed();
    }

    // ---- helpers ----

    private static MissionEvent roundTrip(GameTestHelper h, MissionEvent e) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        try {
            MissionEvent.STREAM_CODEC.encode(buf, e);
            MissionEvent decoded = MissionEvent.STREAM_CODEC.decode(buf);
            h.assertValueEqual(buf.readableBytes(), 0, "bytes left after decoding");
            return decoded;
        } finally {
            buf.release();
        }
    }

    private static Map<String, Integer> totals(GrantedRewards g) {
        Map<String, Integer> out = new HashMap<>();
        for (ItemReward r : g.items()) out.merge(r.itemId(), r.count(), Integer::sum);
        return out;
    }

    /** Same slot scope as the COLLECT tracker: main inventory + hotbar + offhand. */
    private static int countInInventory(ServerPlayer p, String itemId) {
        int n = 0;
        for (ItemStack s : p.getInventory().getNonEquipmentItems()) n += countIf(s, itemId);
        return n + countIf(p.getOffhandItem(), itemId);
    }

    private static int countIf(ItemStack s, String itemId) {
        return !s.isEmpty() && BuiltInRegistries.ITEM.getKey(s.getItem()).toString().equals(itemId) ? s.getCount() : 0;
    }

    private static MissionOffer offer(ObjectiveKind kind, String target, int count, Tier tier, int xp, long timeLimit) {
        return new MissionOffer(UUID.randomUUID(), "vpmissions:test_mine_iron", new ObjectiveSpec(kind, target, count),
                tier, new RewardSpec(xp, "vpmissions:rewards/" + tier.id()), timeLimit, Rank.NOVICE);
    }

    private static BlockPos placeBoard(GameTestHelper h) {
        h.setBlock(BOARD_REL, VpmBlocks.MISSION_BOARD.get().defaultBlockState());
        return h.absolutePos(BOARD_REL);
    }

    private static Issuer boardAt(GameTestHelper h) {
        return IssuerResolver.board(h.getLevel(), h.absolutePos(BOARD_REL));
    }

    private static Villager villager(GameTestHelper h, BlockPos rel) {
        Villager v = h.spawn(EntityTypes.VILLAGER, rel);
        v.setNoAi(true);
        v.setVillagerData(v.getVillagerData().withProfession(h.getLevel().registryAccess(), VillagerProfession.ARMORER)
                .withLevel(1));
        return v;
    }

    private static void remove(GameTestHelper h, ServerPlayer p) {
        h.getLevel().getServer().getPlayerList().remove(p);
    }
}
