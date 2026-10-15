package com.josebieco.vpmissions.mc.gametest;

import com.josebieco.vpmissions.core.model.IssuerType;
import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.MissionOffer;
import com.josebieco.vpmissions.core.model.MissionStatus;
import com.josebieco.vpmissions.core.model.Rank;
import com.josebieco.vpmissions.core.state.PlayerMissionState;
import com.josebieco.vpmissions.mc.board.MissionBoardBlockEntity;
import com.josebieco.vpmissions.mc.board.OfferStore;
import com.josebieco.vpmissions.mc.command.VpmCommands;
import com.josebieco.vpmissions.mc.registry.VpmBlocks;
import com.josebieco.vpmissions.mc.service.IssuerResolver;
import com.josebieco.vpmissions.mc.service.ServerMissions;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.phys.Vec2;

/** Task 12 GameTests: the {@code /vpmissions} admin commands, run through the real dispatcher. */
@SuppressWarnings("removal") // makeMockServerPlayerInLevel: the only in-level mock player in 26.3 (api-notes §14)
final class CommandGameTests {
    private static final String TEMPLATE = "vpmissions:mine_iron";
    private static final BlockPos REL = new BlockPos(1, 1, 1);

    private CommandGameTests() {}

    static void giveAndCompleteCommands(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        try {
            String name = "@s"; // mock players share a name; @s targets exactly this one
            // permission 2 is required
            h.assertTrue(fails(level, player, PermissionSet.NO_PERMISSIONS, "vpmissions give " + name + " " + TEMPLATE),
                    "give without permission must not run");
            h.assertTrue(ServerMissions.state(player).active().isEmpty(), "nothing given without permission");

            // give: bypasses the slot limit (novice has fewer than 4 slots)
            for (int i = 0; i < 4; i++) run(level, player, "vpmissions give " + name + " " + TEMPLATE);
            PlayerMissionState state = ServerMissions.state(player);
            h.assertValueEqual(state.active().size(), 4, "active after 4 gives (slot limit bypassed)");
            MissionInstance given = state.active().get(0);
            h.assertValueEqual(given.getTemplateId(), TEMPLATE, "template");
            h.assertValueEqual(given.getProgress(), 0, "progress");
            h.assertValueEqual(given.getIssuer().type(), IssuerType.BOARD, "issuer type");
            h.assertValueEqual(given.getIssuer().dimension(), "minecraft:overworld", "issuer dimension");
            h.assertValueEqual(given.getIssuer().packedPos(), player.blockPosition().asLong(), "issuer pos");
            h.assertTrue(given.getObjective().count() > 0, "count rolled");
            h.assertTrue(fails(level, player, "vpmissions give " + name + " vpmissions:does_not_exist"),
                    "unknown template must fail");

            // complete
            run(level, player, "vpmissions complete " + name + " " + given.getId());
            h.assertValueEqual(given.getStatus(), MissionStatus.READY_TO_TURN_IN, "status after complete");
            h.assertValueEqual(given.getProgress(), given.getObjective().count(), "progress after complete");
            h.assertTrue(fails(level, player, "vpmissions complete " + name + " " + UUID.randomUUID()),
                    "unknown mission must fail");

            // rank set
            run(level, player, "vpmissions rank set " + name + " 120");
            h.assertValueEqual(ServerMissions.state(player).rankPoints(), 120, "rank points");
            h.assertTrue(ServerMissions.state(player).rank() != Rank.NOVICE, "rank follows points");
            h.assertTrue(fails(level, player, "vpmissions rank set " + name + " -1"), "negative points must fail");

            // M6: give stops at VpmCommands.MAX_GIVEN_ACTIVE active missions (the full sync must fit its payload cap)
            while (ServerMissions.state(player).active().size() < VpmCommands.MAX_GIVEN_ACTIVE) {
                run(level, player, "vpmissions give " + name + " " + TEMPLATE);
            }
            h.assertTrue(fails(level, player, "vpmissions give " + name + " " + TEMPLATE), "give past the cap must fail");
            h.assertValueEqual(ServerMissions.state(player).active().size(), VpmCommands.MAX_GIVEN_ACTIVE,
                    "active missions after a refused give");

            // reset
            run(level, player, "vpmissions reset " + name);
            PlayerMissionState fresh = ServerMissions.state(player);
            h.assertTrue(fresh.active().isEmpty(), "active after reset");
            h.assertTrue(fresh.history().isEmpty(), "history after reset");
            h.assertValueEqual(fresh.rankPoints(), 0, "rank points after reset");
        } catch (CommandSyntaxException e) {
            h.fail("command failed: " + e.getMessage());
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        h.succeed();
    }

    static void refreshCommand(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        try {
            h.setBlock(REL, VpmBlocks.MISSION_BOARD.get().defaultBlockState());
            BlockPos pos = h.absolutePos(REL);
            var issuer = IssuerResolver.board(level, pos);
            List<MissionOffer> offers = OfferStore.offersFor(level, issuer);
            h.assertFalse(offers.isEmpty(), "board has offers");
            OfferStore.take(level, issuer, offers.get(0).offerId());
            h.assertValueEqual(OfferStore.offersFor(level, issuer).size(), offers.size() - 1, "offers after take");

            run(level, player, "vpmissions refresh " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
            h.assertValueEqual(((MissionBoardBlockEntity) level.getBlockEntity(pos)).cycle(),
                    MissionBoardBlockEntity.NO_CYCLE, "cycle cleared");
            List<MissionOffer> fresh = OfferStore.offersFor(level, issuer);
            h.assertValueEqual(fresh.size(), offers.size(), "offers regenerated");
            java.util.Set<UUID> before = offers.stream().map(MissionOffer::offerId).collect(java.util.stream.Collectors.toSet());
            h.assertTrue(fresh.stream().noneMatch(o -> before.contains(o.offerId())), "refresh gives fresh offers (taken one does not reappear)");

            BlockPos empty = pos.above(1);
            h.assertTrue(fails(level, player, "vpmissions refresh " + empty.getX() + " " + empty.getY() + " " + empty.getZ()),
                    "refresh without a board must fail");
        } catch (CommandSyntaxException e) {
            h.fail("command failed: " + e.getMessage());
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        h.succeed();
    }

    private static boolean fails(ServerLevel level, ServerPlayer player, String command) {
        return fails(level, player, LevelBasedPermissionSet.GAMEMASTER, command);
    }

    private static boolean fails(ServerLevel level, ServerPlayer player, PermissionSet permissions, String command) {
        try {
            run(level, player, permissions, command);
            return false;
        } catch (CommandSyntaxException e) {
            return true;
        }
    }

    private static int run(ServerLevel level, ServerPlayer player, String command) throws CommandSyntaxException {
        return run(level, player, LevelBasedPermissionSet.GAMEMASTER, command);
    }

    private static int run(ServerLevel level, ServerPlayer player, PermissionSet permissions, String command)
            throws CommandSyntaxException {
        CommandSourceStack source = new CommandSourceStack(CommandSource.NULL, player.position(), Vec2.ZERO, level,
                permissions, Component.literal("test"), level.getServer()).withEntity(player);
        return level.getServer().getCommands().getDispatcher().execute(command, source);
    }
}
