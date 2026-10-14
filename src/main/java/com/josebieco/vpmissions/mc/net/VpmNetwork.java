package com.josebieco.vpmissions.mc.net;

import com.josebieco.vpmissions.VpMissions;
import com.josebieco.vpmissions.mc.net.payloads.AcceptOffer;
import com.josebieco.vpmissions.mc.net.payloads.CancelMission;
import com.josebieco.vpmissions.mc.net.payloads.HistoryPage;
import com.josebieco.vpmissions.mc.net.payloads.MissionDelta;
import com.josebieco.vpmissions.mc.net.payloads.MissionEvent;
import com.josebieco.vpmissions.mc.net.payloads.OpenBoardScreen;
import com.josebieco.vpmissions.mc.net.payloads.RequestHistory;
import com.josebieco.vpmissions.mc.net.payloads.SyncActiveMissions;
import com.josebieco.vpmissions.mc.net.payloads.SyncRank;
import com.josebieco.vpmissions.mc.net.payloads.TurnIn;
import java.util.function.BiConsumer;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.network.CustomPayloadEvent;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

/**
 * The mod's single play channel (spec §9.3, api-notes §5). Every handler runs on the main thread ({@code addMain}).
 * Client → server handlers go to {@link ServerPayloadHandlers} (rate-limited by {@link PayloadThrottle}); server →
 * client payloads go to the installed {@link ClientPayloadSink}.
 */
public final class VpmNetwork {
    public static final int PROTOCOL_VERSION = 1;

    private static volatile ClientPayloadSink clientSink = ClientPayloadSink.NONE;

    public static final SimpleChannel CHANNEL = ChannelBuilder
            .named(Identifier.fromNamespaceAndPath(VpMissions.MODID, "main"))
            .networkProtocolVersion(PROTOCOL_VERSION)
            .simpleChannel()
            .play()
                .clientbound()
                    .addMain(SyncActiveMissions.class, SyncActiveMissions.STREAM_CODEC, (msg, ctx) -> clientSink.handle(msg))
                    .addMain(MissionDelta.class, MissionDelta.STREAM_CODEC, (msg, ctx) -> clientSink.handle(msg))
                    .addMain(SyncRank.class, SyncRank.STREAM_CODEC, (msg, ctx) -> clientSink.handle(msg))
                    .addMain(OpenBoardScreen.class, OpenBoardScreen.STREAM_CODEC, (msg, ctx) -> clientSink.handle(msg))
                    .addMain(HistoryPage.class, HistoryPage.STREAM_CODEC, (msg, ctx) -> clientSink.handle(msg))
                    .addMain(MissionEvent.class, MissionEvent.STREAM_CODEC, (msg, ctx) -> clientSink.handle(msg))
                .serverbound()
                    .addMain(AcceptOffer.class, AcceptOffer.STREAM_CODEC, fromPlayer(ServerPayloadHandlers::accept))
                    .addMain(TurnIn.class, TurnIn.STREAM_CODEC, fromPlayer(ServerPayloadHandlers::turnIn))
                    .addMain(CancelMission.class, CancelMission.STREAM_CODEC, fromPlayer(ServerPayloadHandlers::cancel))
                    .addMain(RequestHistory.class, RequestHistory.STREAM_CODEC, latestFromPlayer(ServerPayloadHandlers::history))
            .build();

    private VpmNetwork() {}

    /** Forces the channel to be built; call from the mod constructor. */
    public static void init() {
        VpMissions.LOGGER.debug("Network channel {} ready", CHANNEL.getName());
    }

    /** Called once by the client at startup. */
    public static void setClientSink(ClientPayloadSink sink) {
        clientSink = sink;
    }

    public static void sendToPlayer(ServerPlayer player, Object msg) {
        CHANNEL.send(msg, PacketDistributor.PLAYER.with(player));
    }

    public static void sendToServer(Object msg) {
        CHANNEL.send(msg, PacketDistributor.SERVER.noArg());
    }

    /** History requests: the journal waits for the answer to its latest request, so a throttled one is deferred. */
    private static <M> BiConsumer<M, CustomPayloadEvent.Context> latestFromPlayer(BiConsumer<ServerPlayer, M> handler) {
        return (msg, ctx) -> {
            ServerPlayer sender = ctx.getSender();
            if (sender != null) PayloadThrottle.latest(sender, msg, handler);
        };
    }

    private static <M> BiConsumer<M, CustomPayloadEvent.Context> fromPlayer(BiConsumer<ServerPlayer, M> handler) {
        return (msg, ctx) -> {
            ServerPlayer sender = ctx.getSender();
            if (sender != null && PayloadThrottle.allow(sender, msg)) handler.accept(sender, msg);
        };
    }
}
