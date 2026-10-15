package com.josebieco.vpmissions.mc.command;

import com.josebieco.vpmissions.core.gen.MissionGenerator;
import com.josebieco.vpmissions.core.model.Issuer;
import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.MissionOffer;
import com.josebieco.vpmissions.core.model.MissionStatus;
import com.josebieco.vpmissions.core.state.PlayerMissionState;
import com.josebieco.vpmissions.core.state.ProgressChange;
import com.josebieco.vpmissions.core.template.MissionTemplate;
import com.josebieco.vpmissions.mc.board.MissionBoardBlockEntity;
import com.josebieco.vpmissions.mc.data.MissionTemplateLoader;
import com.josebieco.vpmissions.mc.service.IssuerResolver;
import com.josebieco.vpmissions.mc.service.ServerMissions;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;

/**
 * {@code /vpmissions give|complete|reset|rank set|refresh} (spec §9.5), all permission level 2. Feedback is
 * translatable ({@code vpmissions.command.*}); failures are command exceptions with translatable messages.
 */
public final class VpmCommands {
    private static final String PLAYER = "player";
    private static final String TEMPLATE = "template";
    private static final String MISSION = "missionId";
    private static final String POINTS = "points";
    private static final String POS = "pos";
    /**
     * Highest active-mission count {@code give} builds up to: give ignores the rank's slot limit, and hundreds of
     * missions would overflow the full-sync payload cap and kick the player on every login.
     */
    public static final int MAX_GIVEN_ACTIVE = 50;

    private VpmCommands() {}

    public static void register() {
        RegisterCommandsEvent.BUS.addListener(e -> e.getDispatcher().register(tree()));
    }

    static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> tree() {
        return Commands.literal("vpmissions")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("give").then(Commands.argument(PLAYER, EntityArgument.player())
                        .then(Commands.argument(TEMPLATE, IdentifierArgument.id())
                                .suggests(VpmCommands::suggestTemplates)
                                .executes(ctx -> give(ctx.getSource(), EntityArgument.getPlayer(ctx, PLAYER),
                                        IdentifierArgument.getId(ctx, TEMPLATE).toString())))))
                .then(Commands.literal("complete").then(Commands.argument(PLAYER, EntityArgument.player())
                        .then(Commands.argument(MISSION, UuidArgument.uuid())
                                .suggests(VpmCommands::suggestMissions)
                                .executes(ctx -> complete(ctx.getSource(), EntityArgument.getPlayer(ctx, PLAYER),
                                        UuidArgument.getUuid(ctx, MISSION))))))
                .then(Commands.literal("reset").then(Commands.argument(PLAYER, EntityArgument.player())
                        .executes(ctx -> reset(ctx.getSource(), EntityArgument.getPlayer(ctx, PLAYER)))))
                .then(Commands.literal("rank").then(Commands.literal("set")
                        .then(Commands.argument(PLAYER, EntityArgument.player())
                                .then(Commands.argument(POINTS, IntegerArgumentType.integer(0))
                                        .executes(ctx -> setRank(ctx.getSource(), EntityArgument.getPlayer(ctx, PLAYER),
                                                IntegerArgumentType.getInteger(ctx, POINTS)))))))
                .then(Commands.literal("refresh").then(Commands.argument(POS, BlockPosArgument.blockPos())
                        .executes(ctx -> refresh(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, POS)))));
    }

    /**
     * Gives the player a mission rolled from the template (same roll as board offers), ignoring the rank, slot and
     * one-per-template limits, up to {@value #MAX_GIVEN_ACTIVE} active missions. The issuer is a board issuer at the
     * player's position in their dimension.
     */
    static int give(CommandSourceStack source, ServerPlayer target, String templateId) throws CommandSyntaxException {
        Optional<MissionTemplate> template = MissionTemplateLoader.current().get(templateId);
        if (template.isEmpty()) throw fail("vpmissions.command.unknown_template", templateId);
        if (ServerMissions.state(target).active().size() >= MAX_GIVEN_ACTIVE) {
            throw fail("vpmissions.command.too_many_active", MAX_GIVEN_ACTIVE);
        }
        MissionOffer offer = MissionGenerator.rollOffer(template.get(), UUID.randomUUID(), new Random());
        ServerLevel level = target.level();
        Issuer issuer = IssuerResolver.board(level, target.blockPosition());
        ServerMissions.service().acceptUnchecked(ServerMissions.state(target), offer, issuer, level.getGameTime());
        ServerMissions.markDirtyAndSync(target);
        source.sendSuccess(() -> Component.translatable("vpmissions.command.give", templateId, target.getDisplayName()), true);
        return 1;
    }

    /**
     * Sets the mission's progress to its count (status READY_TO_TURN_IN). For COLLECT objectives the collect tracker
     * recounts the inventory every 20 ticks and reverts this if the items are missing; fine for a test command.
     */
    static int complete(CommandSourceStack source, ServerPlayer target, UUID missionId) throws CommandSyntaxException {
        PlayerMissionState state = ServerMissions.state(target);
        MissionInstance mission = state.active().stream().filter(m -> m.getId().equals(missionId)).findFirst()
                .orElseThrow(() -> fail("vpmissions.command.unknown_mission", missionId.toString()));
        Optional<ProgressChange> change = ServerMissions.service()
                .setProgress(state, missionId, mission.getObjective().count());
        if (change.isEmpty() || mission.getStatus() != MissionStatus.READY_TO_TURN_IN) {
            throw fail("vpmissions.command.already_ready", missionId.toString());
        }
        ServerMissions.sendDelta(target, change.get());
        source.sendSuccess(() -> Component.translatable("vpmissions.command.complete", missionId.toString(),
                target.getDisplayName()), true);
        return 1;
    }

    static int reset(CommandSourceStack source, ServerPlayer target) {
        ServerMissions.reset(target);
        source.sendSuccess(() -> Component.translatable("vpmissions.command.reset", target.getDisplayName()), true);
        return 1;
    }

    static int setRank(CommandSourceStack source, ServerPlayer target, int points) {
        ServerMissions.state(target).setRankPoints(points);
        ServerMissions.syncRank(target);
        source.sendSuccess(() -> Component.translatable("vpmissions.command.rank_set", target.getDisplayName(), points), true);
        return 1;
    }

    /** Re-rolls the board salt (R14) and clears its stored cycle, so fresh offers are generated on the next access. */
    static int refresh(CommandSourceStack source, BlockPos pos) throws CommandSyntaxException {
        if (!(source.getLevel().getBlockEntity(pos) instanceof MissionBoardBlockEntity board)) {
            throw fail("vpmissions.command.no_board", pos.getX() + " " + pos.getY() + " " + pos.getZ());
        }
        board.reroll();
        source.sendSuccess(() -> Component.translatable("vpmissions.command.refresh",
                pos.getX() + " " + pos.getY() + " " + pos.getZ()), true);
        return 1;
    }

    private static CompletableFuture<Suggestions> suggestTemplates(CommandContext<CommandSourceStack> ctx,
                                                                   SuggestionsBuilder builder) {
        return SharedSuggestionProvider.suggest(
                MissionTemplateLoader.current().all().stream().map(MissionTemplate::id), builder);
    }

    private static CompletableFuture<Suggestions> suggestMissions(CommandContext<CommandSourceStack> ctx,
                                                                  SuggestionsBuilder builder) {
        try {
            ServerPlayer target = EntityArgument.getPlayer(ctx, PLAYER);
            return SharedSuggestionProvider.suggest(
                    ServerMissions.state(target).active().stream().map(m -> m.getId().toString()), builder);
        } catch (CommandSyntaxException | RuntimeException e) { // selector not resolvable yet: nothing to suggest
            return builder.buildFuture();
        }
    }

    private static CommandSyntaxException fail(String key, Object... args) {
        return new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(Component.translatable(key, args))
                .create();
    }
}
