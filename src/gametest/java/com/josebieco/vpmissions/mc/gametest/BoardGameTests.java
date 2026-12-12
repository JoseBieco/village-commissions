package com.josebieco.vpmissions.mc.gametest;

import com.josebieco.vpmissions.VpMissions;
import com.josebieco.vpmissions.core.model.Issuer;
import com.josebieco.vpmissions.core.model.IssuerType;
import com.josebieco.vpmissions.core.gen.MissionGenerator;
import com.josebieco.vpmissions.core.gen.OfferContext;
import com.josebieco.vpmissions.core.model.MissionOffer;
import com.josebieco.vpmissions.core.model.ObjectiveKind;
import com.josebieco.vpmissions.core.model.OfferSource;
import com.josebieco.vpmissions.core.template.TemplateIndex;
import com.josebieco.vpmissions.mc.data.MissionTemplateLoader;
import com.josebieco.vpmissions.mc.board.MissionBoardBlock;
import com.josebieco.vpmissions.mc.board.MissionBoardBlockEntity;
import com.josebieco.vpmissions.mc.board.OfferStore;
import com.josebieco.vpmissions.mc.config.VpmServerConfig;
import com.josebieco.vpmissions.mc.registry.VpmBlocks;
import com.josebieco.vpmissions.mc.service.IssuerInteractions;
import com.josebieco.vpmissions.mc.service.IssuerResolver;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

/** Task 8 GameTests: mission board offers, the offer store and villager issuers (registered in {@link VpmGameTests}). */
final class BoardGameTests {
    private static final BlockPos REL = new BlockPos(1, 1, 1);

    private BoardGameTests() {}

    /** Same issuer, same cycle: the same offers, and the board issuer identifies the block position. */
    static void boardOffersStableWithinCycle(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = placeBoard(h);
        Issuer issuer = IssuerResolver.board(level, pos);
        h.assertValueEqual(issuer.type(), IssuerType.BOARD, "issuer type");
        h.assertValueEqual(issuer.packedPos(), pos.asLong(), "issuer pos");
        h.assertValueEqual(issuer.dimension(), "minecraft:overworld", "issuer dimension");

        List<MissionOffer> first = OfferStore.offersFor(level, issuer);
        h.assertValueEqual(first.size(), VpmServerConfig.BOARD_OFFER_COUNT.get(), "board offer count");
        h.assertValueEqual(OfferStore.offersFor(level, issuer), first, "offers on second call in the same cycle");
        h.succeed();
    }

    /** R14: breaking and placing the board again at the same position, same cycle, gives fresh offers. */
    static void replacedBoardGetsFreshOffers(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = placeBoard(h);
        Issuer issuer = IssuerResolver.board(level, pos);
        List<MissionOffer> first = OfferStore.offersFor(level, issuer);
        h.assertFalse(first.isEmpty(), "board has offers");
        h.assertValueEqual(OfferStore.offersFor(level, issuer), first, "same block entity, same cycle: stable offers");
        long cycle = board(h, pos).cycle();

        h.setBlock(REL, Blocks.AIR);
        placeBoard(h);
        List<MissionOffer> replaced = OfferStore.offersFor(level, issuer);
        h.assertValueEqual(board(h, pos).cycle(), cycle, "still the same cycle");
        h.assertValueEqual(replaced.size(), first.size(), "replaced board offer count");
        Set<UUID> firstIds = first.stream().map(MissionOffer::offerId).collect(Collectors.toSet());
        h.assertTrue(replaced.stream().noneMatch(o -> firstIds.contains(o.offerId())), "replaced board has fresh offers");
        h.succeed();
    }

    /** Advancing gameTime by 2 days (offerRefreshDays default) moves to the next cycle and regenerates the offers. */
    static void boardOffersRefreshNextCycle(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = placeBoard(h);
        Issuer issuer = IssuerResolver.board(level, pos);
        List<MissionOffer> before = OfferStore.offersFor(level, issuer);
        long cycleBefore = board(h, pos).cycle();
        h.assertFalse(before.isEmpty(), "board has offers");

        setGameTime(h, level.getGameTime() + 2 * 24000L);
        List<MissionOffer> after = OfferStore.offersFor(level, issuer);
        h.assertValueEqual(board(h, pos).cycle(), cycleBefore + 1, "cycle after 2 days");
        h.assertValueEqual(after.size(), VpmServerConfig.BOARD_OFFER_COUNT.get(), "offer count after refresh");
        Set<UUID> beforeIds = before.stream().map(MissionOffer::offerId).collect(Collectors.toSet());
        h.assertTrue(after.stream().noneMatch(o -> beforeIds.contains(o.offerId())), "refreshed offers are new offers");
        h.succeed();
    }

    /** Review focus 1: taking the same offer twice succeeds once; the offer leaves the list for everyone. */
    static void takeIsAtomic(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Issuer issuer = IssuerResolver.board(level, placeBoard(h));
        List<MissionOffer> offers = OfferStore.offersFor(level, issuer);
        h.assertFalse(offers.isEmpty(), "board has offers");
        UUID id = offers.get(0).offerId();

        h.assertTrue(OfferStore.take(level, issuer, id), "first take");
        h.assertFalse(OfferStore.take(level, issuer, id), "second take of the same offer");
        List<MissionOffer> left = OfferStore.offersFor(level, issuer);
        h.assertValueEqual(left.size(), offers.size() - 1, "offers left");
        h.assertTrue(left.stream().noneMatch(o -> o.offerId().equals(id)), "taken offer is gone");
        h.assertFalse(OfferStore.take(level, issuer, UUID.randomUUID()), "take of an unknown offer");
        h.succeed();
    }

    /** Nitwits are not issuers and have no offers, even through a forged issuer. */
    static void nitwitHasNoOffers(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Villager nitwit = villager(h, VillagerProfession.NITWIT, 1);
        h.assertTrue(IssuerResolver.villager(nitwit).isEmpty(), "nitwit must not be an issuer");
        Issuer forged = new Issuer(IssuerType.VILLAGER, "minecraft:overworld", nitwit.blockPosition().asLong(),
                nitwit.getUUID(), null, "minecraft:nitwit");
        h.assertValueEqual(OfferStore.offersFor(level, forged), List.of(), "nitwit offers");
        h.assertFalse(OfferStore.take(level, forged, UUID.randomUUID()), "take from nitwit");
        h.succeed();
    }

    /** Unemployed and baby villagers are not issuers; 1 offer at level 1, 2 offers from level 2 (spec §3). */
    static void villagerOfferSlots(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        h.assertTrue(IssuerResolver.villager(villager(h, VillagerProfession.NONE, 1)).isEmpty(), "unemployed issuer");
        Villager baby = villager(h, VillagerProfession.ARMORER, 1);
        baby.setBaby(true);
        h.assertTrue(IssuerResolver.villager(baby).isEmpty(), "baby issuer");

        Villager novice = villager(h, VillagerProfession.ARMORER, 1);
        novice.setCustomName(Component.literal("Bob"));
        Optional<Issuer> noviceIssuer = IssuerResolver.villager(novice);
        h.assertTrue(noviceIssuer.isPresent(), "armorer is an issuer");
        h.assertValueEqual(noviceIssuer.get().type(), IssuerType.VILLAGER, "issuer type");
        h.assertValueEqual(noviceIssuer.get().villagerUuid(), novice.getUUID(), "issuer uuid");
        h.assertValueEqual(noviceIssuer.get().villagerName(), "Bob", "issuer name");
        h.assertValueEqual(noviceIssuer.get().profession(), "minecraft:armorer", "issuer profession");
        List<MissionOffer> noviceOffers = OfferStore.offersFor(level, noviceIssuer.get());
        h.assertValueEqual(noviceOffers.size(), 1, "level 1 villager offers");
        h.assertValueEqual(OfferStore.offersFor(level, noviceIssuer.get()), noviceOffers, "villager offers stable");

        Villager apprentice = villager(h, VillagerProfession.ARMORER, 2);
        Issuer apprenticeIssuer = IssuerResolver.villager(apprentice).orElseThrow();
        h.assertValueEqual(OfferStore.offersFor(level, apprenticeIssuer).size(), 2, "level 2 villager offers");
        h.assertTrue(OfferStore.take(level, apprenticeIssuer, OfferStore.offersFor(level, apprenticeIssuer).get(0).offerId()),
                "take from villager");
        h.assertValueEqual(OfferStore.offersFor(level, apprenticeIssuer).size(), 1, "villager offers after take");

        h.assertTrue(IssuerResolver.villagerReachable(level, apprentice.getUUID()), "live villager reachable");
        apprentice.discard();
        h.assertFalse(IssuerResolver.villagerReachable(level, apprentice.getUUID()), "removed villager reachable");
        h.assertValueEqual(OfferStore.offersFor(level, apprenticeIssuer), List.of(), "offers of a removed villager");
        h.succeed();
    }

    /** Board offers and cycle survive the block entity save/load. */
    static void boardOffersPersist(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = placeBoard(h);
        Issuer issuer = IssuerResolver.board(level, pos);
        List<MissionOffer> offers = OfferStore.offersFor(level, issuer);
        OfferStore.take(level, issuer, offers.get(0).offerId());
        MissionBoardBlockEntity original = board(h, pos);

        CompoundTag saved = original.saveCustomOnly(level.registryAccess());
        MissionBoardBlockEntity copy = new MissionBoardBlockEntity(pos, original.getBlockState());
        copy.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved));
        h.assertValueEqual(copy.offers(), original.offers(), "offers after reload");
        h.assertValueEqual(copy.cycle(), original.cycle(), "cycle after reload");
        h.assertValueEqual(copy.salt(), original.salt(), "salt after reload");
        h.assertValueEqual(copy.offers().size(), offers.size() - 1, "taken offer stays taken after reload");
        h.succeed();
    }

    /** Shift + right-click on a working villager cancels the trade UI; a normal click or a nitwit is left alone. */
    @SuppressWarnings("removal") // makeMockServerPlayerInLevel: the only in-level mock player in 26.3 (api-notes §14)
    static void shiftClickVillagerOpensMissions(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        try {
            Villager armorer = villager(h, VillagerProfession.ARMORER, 1);
            Villager nitwit = villager(h, VillagerProfession.NITWIT, 1);

            player.setShiftKeyDown(false);
            h.assertFalse(IssuerInteractions.onEntityInteract(interact(player, armorer)), "normal click keeps trading");

            player.setShiftKeyDown(true);
            PlayerInteractEvent.EntityInteractSpecific e = interact(player, armorer);
            h.assertTrue(IssuerInteractions.onEntityInteract(e), "shift click cancels trading");
            h.assertValueEqual(e.getCancellationResult(), InteractionResult.SUCCESS, "cancellation result");
            h.assertFalse(IssuerInteractions.onEntityInteract(interact(player, nitwit)), "shift click on a nitwit");
        } finally {
            h.getLevel().getServer().getPlayerList().remove(player);
        }
        h.succeed();
    }

    /**
     * Bundled content is loaded, and enableBossMissions=false removes boss templates from generation (ruling R20)
     * while true keeps them: over many board seeds, boss offers appear only when enabled.
     */
    static void bossFilterAppliesToGeneration(GameTestHelper h) {
        h.assertTrue(MissionTemplateLoader.current().size() >= 40, "bundled templates loaded");
        boolean enabled = VpmServerConfig.ENABLE_BOSS_MISSIONS.get();
        try {
            VpmServerConfig.ENABLE_BOSS_MISSIONS.set(false);
            TemplateIndex off = OfferStore.generationIndex();
            h.assertTrue(off.all().stream().noneMatch(t -> t.kind() == ObjectiveKind.KILL_BOSS), "boss templates filtered");
            h.assertTrue(off.size() > 0 && off.size() < MissionTemplateLoader.current().size(), "only bosses removed");
            h.assertFalse(bossOfferSeen(off), "no boss offer when disabled");

            VpmServerConfig.ENABLE_BOSS_MISSIONS.set(true);
            TemplateIndex on = OfferStore.generationIndex();
            h.assertValueEqual(on.size(), MissionTemplateLoader.current().size(), "nothing filtered when enabled");
            h.assertTrue(bossOfferSeen(on), "boss offers are generated when enabled");
        } finally {
            VpmServerConfig.ENABLE_BOSS_MISSIONS.set(enabled);
        }
        h.succeed();
    }

    private static boolean bossOfferSeen(TemplateIndex index) {
        for (long seed = 0; seed < 400; seed++) {
            OfferContext ctx = new OfferContext(OfferSource.BOARD, null, 0, seed, 6);
            if (MissionGenerator.generate(ctx, index).stream().anyMatch(o -> o.objective().kind() == ObjectiveKind.KILL_BOSS)) {
                return true;
            }
        }
        return false;
    }

    /** The shaped recipe (PPP / WBW / WWW) and the block loot table are loaded from the mod's data. */
    static void boardContentLoaded(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        Identifier id = Identifier.fromNamespaceAndPath(VpMissions.MODID, "mission_board");
        Optional<RecipeHolder<?>> recipe = server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id));
        h.assertTrue(recipe.isPresent(), "mission_board recipe not loaded");
        h.assertTrue(recipe.get().value() instanceof ShapedRecipe, "recipe is shaped");
        LootTable loot = server.reloadableRegistries().getLootTable(
                ResourceKey.create(Registries.LOOT_TABLE, id.withPrefix("blocks/")));
        h.assertTrue(loot != LootTable.EMPTY, "mission_board block loot table not loaded");
        h.succeed();
    }

    /** A wall board (facing north, leaning on the block south of it) pops off when that block is removed. */
    static void wallBoardNeedsSupport(GameTestHelper h) {
        BlockPos support = REL.south();
        h.setBlock(support, Blocks.STONE);
        BlockState wall = VpmBlocks.MISSION_BOARD.get().defaultBlockState()
                .setValue(MissionBoardBlock.FACE, AttachFace.WALL).setValue(MissionBoardBlock.FACING, Direction.NORTH);
        h.assertTrue(wall.canSurvive(h.getLevel(), h.absolutePos(REL)), "wall board survives with support");
        h.setBlock(REL, wall);
        h.setBlock(support, Blocks.AIR);
        h.succeedWhen(() -> h.assertBlockNotPresent(VpmBlocks.MISSION_BOARD.get(), REL));
    }

    /** The board is two blocks tall: removing the top half takes the bottom half (and its block entity) with it. */
    static void boardHalvesBreakTogether(GameTestHelper h) {
        h.setBlock(REL.below(), Blocks.STONE);
        BlockState lower = VpmBlocks.MISSION_BOARD.get().defaultBlockState();
        h.setBlock(REL, lower);
        h.setBlock(REL.above(), lower.setValue(MissionBoardBlock.HALF, DoubleBlockHalf.UPPER));
        h.assertTrue(h.getLevel().getBlockEntity(h.absolutePos(REL)) instanceof MissionBoardBlockEntity, "lower half owns the block entity");
        h.assertTrue(h.getLevel().getBlockEntity(h.absolutePos(REL.above())) == null, "upper half has no block entity");
        h.getLevel().destroyBlock(h.absolutePos(REL.above()), false);
        h.succeedWhen(() -> h.assertBlockNotPresent(VpmBlocks.MISSION_BOARD.get(), REL));
    }

    private static PlayerInteractEvent.EntityInteractSpecific interact(ServerPlayer p, Villager v) {
        return new PlayerInteractEvent.EntityInteractSpecific(p, InteractionHand.MAIN_HAND, v, Vec3.ZERO);
    }

    private static BlockPos placeBoard(GameTestHelper h) {
        h.setBlock(REL, VpmBlocks.MISSION_BOARD.get().defaultBlockState());
        return h.absolutePos(REL);
    }

    private static MissionBoardBlockEntity board(GameTestHelper h, BlockPos absolute) {
        if (h.getLevel().getBlockEntity(absolute) instanceof MissionBoardBlockEntity be) return be;
        throw new IllegalStateException("no mission board block entity at " + absolute);
    }

    private static Villager villager(GameTestHelper h, ResourceKey<VillagerProfession> profession, int level) {
        Villager v = h.spawn(EntityTypes.VILLAGER, REL);
        v.setVillagerData(v.getVillagerData().withProfession(h.getLevel().registryAccess(), profession).withLevel(level));
        return v;
    }

    private static void setGameTime(GameTestHelper h, long time) {
        if (!(h.getLevel().getLevelData() instanceof ServerLevelData data)) {
            throw new IllegalStateException("overworld level data is not ServerLevelData");
        }
        data.setGameTime(time);
    }
}
