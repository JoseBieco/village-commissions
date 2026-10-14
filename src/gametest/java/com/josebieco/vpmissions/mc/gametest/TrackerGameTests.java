package com.josebieco.vpmissions.mc.gametest;

import com.josebieco.vpmissions.core.model.Issuer;
import com.josebieco.vpmissions.core.model.IssuerType;
import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.MissionStatus;
import com.josebieco.vpmissions.core.model.ObjectiveKind;
import com.josebieco.vpmissions.core.model.ObjectiveSpec;
import com.josebieco.vpmissions.core.model.RewardSpec;
import com.josebieco.vpmissions.core.model.Tier;
import com.josebieco.vpmissions.mc.config.VpmServerConfig;
import com.josebieco.vpmissions.mc.data.PlacedBlocksAttachment;
import com.josebieco.vpmissions.mc.net.MissionSync;
import com.josebieco.vpmissions.mc.net.payloads.MissionDelta;
import com.josebieco.vpmissions.mc.service.ServerMissions;
import com.josebieco.vpmissions.mc.track.BossParticipation;
import com.josebieco.vpmissions.mc.track.ObjectiveTrackers;
import com.josebieco.vpmissions.mc.track.TargetMatcher;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Task 10 GameTests: objective trackers driven through the real game events. */
@SuppressWarnings("removal") // makeMockServerPlayerInLevel: the only in-level mock player in 26.3 (api-notes §14)
final class TrackerGameTests {
    private TrackerGameTests() {}

    /** A natural (not player-placed) iron ore broken by the player counts for "#minecraft:iron_ores". */
    static void mineCountsNaturalOre(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        try {
            MissionInstance m = give(h, p, ObjectiveKind.MINE_BLOCK, "#minecraft:iron_ores", 16);
            MissionInstance other = give(h, p, ObjectiveKind.MINE_BLOCK, "minecraft:diamond_ore", 16);
            BlockPos rel = new BlockPos(1, 1, 1);
            h.setBlock(rel, Blocks.IRON_ORE);
            h.assertTrue(p.gameMode.destroyBlock(h.absolutePos(rel)), "block destroyed");
            h.assertBlockNotPresent(Blocks.IRON_ORE, rel);
            h.assertValueEqual(m.getProgress(), 1, "iron ore progress");
            h.assertValueEqual(other.getProgress(), 0, "unrelated mission progress");
            h.assertValueEqual(pendingProgress(p, m), 1, "queued delta progress");
        } finally {
            remove(h, p);
        }
        h.succeed();
    }

    /**
     * An iron ore placed by a player (real placement path) is recorded and does not count when broken; the
     * position is removed on break. A placed block that is no loaded template's MINE_BLOCK target is not recorded.
     */
    static void minePlacedOreDoesNotCount(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        try {
            MissionInstance m = give(h, p, ObjectiveKind.MINE_BLOCK, "#minecraft:iron_ores", 16);
            BlockPos ore = h.absolutePos(new BlockPos(1, 1, 1));
            BlockPos glass = h.absolutePos(new BlockPos(0, 1, 1));
            place(h, p, level, Items.IRON_ORE, ore);
            place(h, p, level, Items.GLASS, glass);
            h.assertBlockPresent(Blocks.IRON_ORE, new BlockPos(1, 1, 1));
            h.assertBlockPresent(Blocks.GLASS, new BlockPos(0, 1, 1));
            PlacedBlocksAttachment placed = PlacedBlocksAttachment.get(level);
            h.assertTrue(placed.contains(ore), "placed iron ore recorded");
            h.assertFalse(placed.contains(glass), "glass is no MINE_BLOCK target: not recorded");

            h.assertTrue(p.gameMode.destroyBlock(ore), "block destroyed");
            h.assertValueEqual(m.getProgress(), 0, "placed ore progress");
            h.assertFalse(placed.contains(ore), "position removed on break");

            h.setBlock(new BlockPos(1, 1, 1), Blocks.IRON_ORE); // same position, now natural
            h.assertTrue(p.gameMode.destroyBlock(ore), "block destroyed again");
            h.assertValueEqual(m.getProgress(), 1, "natural ore at a formerly placed position");
        } finally {
            remove(h, p);
        }
        h.succeed();
    }

    /** Only the player's final blow counts (melee or own projectile); environment and tamed-pet kills don't. */
    static void killCountsOnlyPlayerFinalBlow(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        try {
            MissionInstance m = give(h, p, ObjectiveKind.KILL_ENTITY, "minecraft:zombie", 10);
            MissionInstance undead = give(h, p, ObjectiveKind.KILL_ENTITY, "#minecraft:undead", 10);

            Zombie hitThenEnv = zombie(h);
            hitThenEnv.hurtServer(level, level.damageSources().playerAttack(p), 1.0F);
            hitThenEnv.hurtServer(level, level.damageSources().generic(), 1000.0F);
            h.assertFalse(hitThenEnv.isAlive(), "zombie 1 dead");
            h.assertValueEqual(m.getProgress(), 0, "environment final blow");

            Wolf wolf = h.spawn(EntityTypes.WOLF, new BlockPos(0, 1, 0));
            wolf.setNoAi(true);
            wolf.tame(p);
            Zombie byPet = zombie(h);
            byPet.hurtServer(level, level.damageSources().mobAttack(wolf), 1000.0F);
            h.assertFalse(byPet.isAlive(), "zombie 2 dead");
            h.assertValueEqual(m.getProgress(), 0, "tamed pet final blow");

            Zombie melee = zombie(h);
            melee.hurtServer(level, level.damageSources().playerAttack(p), 1000.0F);
            h.assertFalse(melee.isAlive(), "zombie 3 dead");
            h.assertValueEqual(m.getProgress(), 1, "player melee final blow");

            Zombie shot = zombie(h);
            Arrow arrow = new Arrow(level, p, new ItemStack(Items.ARROW), null);
            shot.hurtServer(level, level.damageSources().arrow(arrow, p), 1000.0F);
            h.assertFalse(shot.isAlive(), "zombie 4 dead");
            h.assertValueEqual(m.getProgress(), 2, "player's arrow final blow");
            h.assertValueEqual(undead.getProgress(), 2, "entity tag target");
        } finally {
            remove(h, p);
        }
        h.succeed();
    }

    /** COLLECT counts main inventory + hotbar + offhand (not armor), goes READY, and reverts when items leave. */
    static void collectTracksInventoryAndReverts(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        try {
            MissionInstance m = give(h, p, ObjectiveKind.COLLECT_ITEM, "minecraft:diamond", 10);
            p.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 3));   // hotbar
            p.getInventory().setItem(20, new ItemStack(Items.DIAMOND, 3));  // main inventory
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND, 5)); // armor slot: ignored
            ObjectiveTrackers.updateCollect(p);
            h.assertValueEqual(m.getProgress(), 6, "hotbar + main");
            h.assertValueEqual(m.getStatus(), MissionStatus.ACTIVE, "status with 6");

            p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.DIAMOND, 4));
            ObjectiveTrackers.updateCollect(p);
            h.assertValueEqual(m.getProgress(), 10, "with offhand");
            h.assertValueEqual(m.getStatus(), MissionStatus.READY_TO_TURN_IN, "ready");
            h.assertTrue(pending(p, m).statusChanged(), "READY delta carries statusChanged");

            p.getInventory().setItem(20, ItemStack.EMPTY);
            ObjectiveTrackers.updateCollect(p);
            h.assertValueEqual(m.getProgress(), 7, "after dropping 3");
            h.assertValueEqual(m.getStatus(), MissionStatus.ACTIVE, "reverted to active");
        } finally {
            remove(h, p);
        }
        h.succeed();
    }

    /** Items inside a shulker box (or bundle) in the inventory are not counted. */
    static void collectIgnoresShulkerContents(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        try {
            MissionInstance m = give(h, p, ObjectiveKind.COLLECT_ITEM, "minecraft:diamond", 10);
            ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
            shulker.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, 64))));
            p.getInventory().setItem(1, shulker);
            p.getInventory().setItem(2, new ItemStack(Items.DIAMOND, 2));
            ObjectiveTrackers.updateCollect(p);
            h.assertValueEqual(m.getProgress(), 2, "only loose diamonds count");
        } finally {
            remove(h, p);
        }
        h.succeed();
    }

    /** Shift-clicking the result of 2 oak logs crafts twice: 8 planks counted. */
    static void craftCountsShiftClick(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        try {
            MissionInstance m = give(h, p, ObjectiveKind.CRAFT_ITEM, "#minecraft:planks", 64);
            p.getInventory().clearContent();
            CraftingMenu menu = new CraftingMenu(1, p.getInventory(), ContainerLevelAccess.create(level, h.absolutePos(BlockPos.ZERO)));
            menu.getSlot(1).set(new ItemStack(Items.OAK_LOG, 2));
            h.assertValueEqual(menu.getSlot(CraftingMenu.RESULT_SLOT).getItem().getCount(), 4, "result count per craft");
            menu.clicked(CraftingMenu.RESULT_SLOT, 0, ContainerInput.QUICK_MOVE, p);
            int planks = 0;
            for (ItemStack s : p.getInventory().getNonEquipmentItems()) if (s.is(Items.OAK_PLANKS)) planks += s.getCount();
            h.assertValueEqual(planks, 8, "planks in inventory");
            h.assertValueEqual(m.getProgress(), 8, "crafted planks counted");
        } finally {
            remove(h, p);
        }
        h.succeed();
    }

    /**
     * A Wither damaged by 3 players with KILL_BOSS missions: two at 50 blocks, one at 200 (radius 128). Only the two
     * nearby are credited. A damage record older than 600 ticks does not make a participant. Runs with
     * enableBossMissions=false: that flag only filters offers, accepted boss missions are still credited (ruling R20).
     */
    static void bossCreditsAllParticipantsInRadius(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        List<ServerPlayer> players = new ArrayList<>();
        boolean bossMissions = VpmServerConfig.ENABLE_BOSS_MISSIONS.get();
        VpmServerConfig.ENABLE_BOSS_MISSIONS.set(false);
        try {
            WitherBoss wither = h.spawn(EntityTypes.WITHER, new BlockPos(1, 1, 1));
            wither.setNoAi(true);
            Vec3 at = wither.position();
            double[] offsets = {50, -50, 200};
            List<MissionInstance> missions = new ArrayList<>();
            float damage = 1.0F; // increasing: a hit within the damage cooldown only counts if stronger than the last
            for (double dx : offsets) {
                ServerPlayer p = h.makeMockServerPlayerInLevel();
                players.add(p);
                p.setPos(at.add(dx, 0, 0));
                missions.add(give(h, p, ObjectiveKind.KILL_BOSS, "minecraft:wither", 1));
                h.assertTrue(wither.hurtServer(level, level.damageSources().playerAttack(p), damage++), "wither hurt");
            }
            long now = level.getGameTime();
            h.assertValueEqual(BossParticipation.participants(wither, now, 1000).size(), 3, "all damaged, radius 1000");
            h.assertValueEqual(BossParticipation.participants(wither, now + 601, 1000).size(), 0, "records expire after 600 ticks");

            wither.hurtServer(level, level.damageSources().playerAttack(players.get(0)), 10000.0F);
            h.assertFalse(wither.isAlive(), "wither dead");
            h.assertValueEqual(missions.get(0).getStatus(), MissionStatus.READY_TO_TURN_IN, "killer at 50 credited");
            h.assertValueEqual(missions.get(1).getStatus(), MissionStatus.READY_TO_TURN_IN, "helper at 50 credited");
            h.assertValueEqual(missions.get(2).getProgress(), 0, "player at 200 not credited");
            h.assertValueEqual(BossParticipation.participants(wither, now, 1000).size(), 0, "records cleared on death");
        } finally {
            VpmServerConfig.ENABLE_BOSS_MISSIONS.set(bossMissions);
            for (ServerPlayer p : players) remove(h, p);
        }
        h.succeed();
    }

    /** VISIT of the biome id / a biome tag the player stands in completes; other biomes don't. */
    static void visitBiome(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        try {
            p.setPos(Vec3.atCenterOf(h.absolutePos(new BlockPos(1, 1, 1))));
            Holder<Biome> here = level.getBiome(p.blockPosition());
            String id = here.unwrapKey().orElseThrow().identifier().toString();
            MissionInstance byId = give(h, p, ObjectiveKind.VISIT, id, 1);
            MissionInstance nether = give(h, p, ObjectiveKind.VISIT, "minecraft:basalt_deltas", 1);
            MissionInstance netherTag = give(h, p, ObjectiveKind.VISIT, "#minecraft:is_nether", 1);
            MissionInstance byTag = here.tags().findFirst()
                    .map(t -> give(h, p, ObjectiveKind.VISIT, "#" + t.location(), 1)).orElse(null);
            ObjectiveTrackers.updateVisit(p);
            h.assertValueEqual(byId.getStatus(), MissionStatus.READY_TO_TURN_IN, "biome id " + id);
            if (byTag != null) h.assertValueEqual(byTag.getProgress(), 1, "biome tag " + byTag.getObjective().target());
            h.assertValueEqual(nether.getProgress(), 0, "other biome");
            h.assertValueEqual(netherTag.getProgress(), 0, "other biome tag");

            RegistryAccess access = level.registryAccess();
            h.assertTrue(TargetMatcher.isStructureTarget("minecraft:village_plains", access), "structure id");
            h.assertTrue(TargetMatcher.isStructureTarget("#minecraft:village", access), "structure tag");
            h.assertFalse(TargetMatcher.isStructureTarget("minecraft:plains", access), "biome id");
            h.assertFalse(TargetMatcher.isStructureTarget("#minecraft:is_forest", access), "biome tag");
        } finally {
            remove(h, p);
        }
        h.succeed();
    }

    /** A baby born from breeding credits BREED_ANIMAL to the player who fed the parents (love cause). */
    static void breedCreditsLoveCause(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        try {
            MissionInstance cows = give(h, p, ObjectiveKind.BREED_ANIMAL, "minecraft:cow", 5);
            MissionInstance pigs = give(h, p, ObjectiveKind.BREED_ANIMAL, "minecraft:pig", 5);
            Cow a = h.spawn(EntityTypes.COW, new BlockPos(0, 1, 0));
            Cow b = h.spawn(EntityTypes.COW, new BlockPos(2, 1, 2));
            a.setInLove(p);
            b.setInLove(null);
            a.spawnChildFromBreeding(level, b);
            h.assertValueEqual(cows.getProgress(), 1, "cow bred");
            h.assertValueEqual(pigs.getProgress(), 0, "other animal");
        } finally {
            remove(h, p);
        }
        h.succeed();
    }

    // --- helpers ---

    /** Adds an active mission directly (no rank slot limit: tests need several missions at once). */
    private static MissionInstance give(GameTestHelper h, ServerPlayer p, ObjectiveKind kind, String target, int count) {
        Issuer issuer = new Issuer(IssuerType.BOARD, "minecraft:overworld", 0L, null, null, null);
        MissionInstance m = new MissionInstance(UUID.randomUUID(), "vpmissions:test_" + kind.id(),
                new ObjectiveSpec(kind, target, count), Tier.COMMON, new RewardSpec(10, "vpmissions:rewards/common"),
                issuer, h.getLevel().getGameTime(), null);
        ServerMissions.state(p).active().add(m);
        return m;
    }

    private static Zombie zombie(GameTestHelper h) {
        Zombie z = h.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 1, 1));
        z.setNoAi(true);
        return z;
    }

    private static void place(GameTestHelper h, ServerPlayer p, ServerLevel level, net.minecraft.world.item.Item item, BlockPos at) {
        ItemStack stack = new ItemStack(item);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos below = at.below();
        level.setBlockAndUpdate(below, Blocks.STONE.defaultBlockState()); // solid support to click on
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(below).add(0, 0.5, 0), Direction.UP, below, false);
        var result = p.gameMode.useItemOn(p, level, stack, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(result.consumesAction(), "placing " + item + " at " + at + ": " + result);
    }

    private static MissionDelta.Change pending(ServerPlayer p, MissionInstance m) {
        return MissionSync.pending(p.getUUID()).stream().filter(c -> c.missionId().equals(m.getId())).findFirst()
                .orElseThrow(() -> new AssertionError("no delta queued for mission " + m.getId()));
    }

    private static int pendingProgress(ServerPlayer p, MissionInstance m) {
        return pending(p, m).progress();
    }

    private static void remove(GameTestHelper h, ServerPlayer p) {
        h.getLevel().getServer().getPlayerList().remove(p);
    }
}
