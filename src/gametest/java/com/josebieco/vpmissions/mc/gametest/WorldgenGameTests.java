package com.josebieco.vpmissions.mc.gametest;

import com.josebieco.vpmissions.mc.board.MissionBoardBlock;
import com.josebieco.vpmissions.mc.board.MissionBoardBlockEntity;
import com.josebieco.vpmissions.mc.registry.VpmBlocks;
import com.josebieco.vpmissions.mc.worldgen.VillageBoardInjector;
import com.mojang.datafixers.util.Pair;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** Task 18 GameTests: the mission board in vanilla villages (registered in {@link VpmGameTests}). */
final class WorldgenGameTests {
    private WorldgenGameTests() {}

    /**
     * After server start each of the five village houses pools draws the board slot with weight
     * {@link VillageBoardInjector#WEIGHT} on top of its vanilla weights, the slot's board pool is loaded, and
     * injecting again changes nothing.
     */
    static void villageBoardPoolsInjected(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        for (String type : VillageBoardInjector.VILLAGE_TYPES) {
            StructureTemplatePool pool = pool(h, server, type);
            int vanilla = pool.getTemplates().stream().mapToInt(Pair::getSecond).sum();
            h.assertValueEqual(VillageBoardInjector.copiesOf(pool, VillageBoardInjector.slotPiece(type)),
                    VillageBoardInjector.WEIGHT, type + " board copies");
            h.assertValueEqual(pool.size(), vanilla + VillageBoardInjector.WEIGHT, type + " pool size");
            StructureTemplatePool boards = server.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL)
                    .getValue(VillageBoardInjector.boardPool(type));
            h.assertTrue(boards != null && VillageBoardInjector.copiesOf(boards, VillageBoardInjector.boardPiece(type)) > 0,
                    type + " board pool missing or without the board piece");
        }
        VillageBoardInjector.inject(server); // e.g. a second start event for the same server
        for (String type : VillageBoardInjector.VILLAGE_TYPES) {
            StructureTemplatePool pool = pool(h, server, type);
            int vanilla = pool.getTemplates().stream().mapToInt(Pair::getSecond).sum();
            h.assertValueEqual(pool.size(), vanilla + VillageBoardInjector.WEIGHT, type + " pool size after re-inject");
        }
        h.succeed();
    }

    /**
     * Each board piece holds one standing board above the jigsaw that attaches it to the slot (and becomes its log
     * post), with no stored block entity data: every placed copy gets its own fresh salt (R14).
     */
    static void villageBoardPieceGetsFreshSalt(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Set<Long> salts = new HashSet<>();
        for (String type : VillageBoardInjector.VILLAGE_TYPES) {
            Optional<StructureTemplate> found = level.getStructureTemplateManager().get(VillageBoardInjector.boardPiece(type));
            h.assertTrue(found.isPresent(), "missing template " + VillageBoardInjector.boardPiece(type));
            StructureTemplate template = found.get();
            StructurePlaceSettings settings = new StructurePlaceSettings();

            List<StructureTemplate.StructureBlockInfo> boards = template.filterBlocks(BlockPos.ZERO, settings, VpmBlocks.MISSION_BOARD.get())
                    .stream().filter(b -> b.state().getValue(MissionBoardBlock.HALF) == DoubleBlockHalf.LOWER).toList();
            h.assertValueEqual(boards.size(), 1, type + " lower board halves in template");
            h.assertTrue(boards.get(0).nbt() == null, type + " board must not ship block entity data (salt)");
            List<StructureTemplate.StructureBlockInfo> jigsaws = template.filterBlocks(BlockPos.ZERO, settings, Blocks.JIGSAW);
            h.assertValueEqual(jigsaws.size(), 1, type + " jigsaws in template");
            StructureTemplate.JigsawBlockInfo jigsaw = StructureTemplate.JigsawBlockInfo.parse(jigsaws.get(0));
            h.assertValueEqual(jigsaw.name().toString(), "vpmissions:mission_board", type + " jigsaw name");

            for (int copy = 0; copy < 2; copy++) {
                BlockPos origin = h.absolutePos(new BlockPos(0, 0, copy * 2));
                h.assertTrue(template.placeInWorld(level, origin, origin, settings, level.getRandom(), Block.UPDATE_CLIENTS),
                        type + " template placed");
                BlockPos boardPos = origin.offset(boards.get(0).pos());
                BlockEntity be = level.getBlockEntity(boardPos);
                h.assertTrue(be instanceof MissionBoardBlockEntity, type + " board block entity at " + boardPos);
                long salt = ((MissionBoardBlockEntity) be).salt();
                h.assertTrue(salt != 0L, type + " board salt is zero");
                h.assertTrue(salts.add(salt), type + " board salt repeated: " + salt);
                level.setBlock(boardPos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(boardPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        h.succeed();
    }

    private static StructureTemplatePool pool(GameTestHelper h, MinecraftServer server, String type) {
        StructureTemplatePool pool = server.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL)
                .getValue(VillageBoardInjector.housesPool(type));
        h.assertTrue(pool != null, "missing pool " + VillageBoardInjector.housesPool(type));
        return pool;
    }
}
