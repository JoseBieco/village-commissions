package com.josebieco.vpmissions.mc.gametest;

import com.josebieco.vpmissions.mc.net.VpmNetwork;
import com.josebieco.vpmissions.mc.net.payloads.HistoryPage;
import com.josebieco.vpmissions.mc.net.payloads.MissionDelta;
import com.josebieco.vpmissions.mc.net.payloads.MissionEvent;
import com.josebieco.vpmissions.mc.net.payloads.OpenBoardScreen;
import com.josebieco.vpmissions.mc.net.payloads.SyncActiveMissions;
import com.josebieco.vpmissions.mc.net.payloads.SyncRank;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.ForgePayload;

/**
 * Records the mod's server → client payloads sent to one mock player, without any test hook in the mod: a Netty
 * handler on the mock player's embedded channel sees each outgoing packet, and the mod's payloads are decoded back
 * with their real stream codecs (so the wire format is exercised too). Close it to remove the handler.
 */
final class SentPayloads implements AutoCloseable {
    /** Clientbound messages in {@link VpmNetwork#CHANNEL} registration order (Forge assigns discriminators 0, 1, …). */
    private static final List<StreamCodec<RegistryFriendlyByteBuf, ?>> CLIENTBOUND = List.of(
            SyncActiveMissions.STREAM_CODEC, MissionDelta.STREAM_CODEC, SyncRank.STREAM_CODEC,
            OpenBoardScreen.STREAM_CODEC, HistoryPage.STREAM_CODEC, MissionEvent.STREAM_CODEC);
    private static final AtomicInteger NEXT_ID = new AtomicInteger();

    private final ServerPlayer player;
    private final Channel channel;
    private final String handlerName = "vpmissions_gametest_capture_" + NEXT_ID.incrementAndGet();
    private final List<Object> sent = new ArrayList<>();

    private SentPayloads(ServerPlayer player) {
        this.player = player;
        this.channel = player.connection.getConnection().channel();
        channel.pipeline().addLast(handlerName, new ChannelOutboundHandlerAdapter() {
            @Override
            public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
                if (msg instanceof ClientboundCustomPayloadPacket packet && packet.payload() instanceof ForgePayload payload
                        && payload.id().equals(VpmNetwork.CHANNEL.getName())) {
                    sent.add(decode(payload));
                }
                super.write(ctx, msg, promise);
            }
        });
    }

    /** Starts recording what is sent to {@code player} (a mock player from {@code makeMockServerPlayerInLevel}). */
    static SentPayloads capture(ServerPlayer player) {
        return new SentPayloads(player);
    }

    /** Every payload of this mod sent so far, in order. */
    List<Object> all() {
        return List.copyOf(sent);
    }

    <T> List<T> of(Class<T> type) {
        return sent.stream().filter(type::isInstance).map(type::cast).toList();
    }

    void clear() {
        sent.clear();
    }

    @Override
    public void close() {
        if (channel.pipeline().get(handlerName) != null) channel.pipeline().remove(handlerName);
    }

    private Object decode(ForgePayload payload) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), player.level().registryAccess());
        try {
            payload.write(buf);
            int index = buf.readVarInt();
            if (index < 0 || index >= CLIENTBOUND.size()) {
                throw new IllegalStateException("Unexpected clientbound discriminator " + index);
            }
            Object msg = CLIENTBOUND.get(index).decode(buf);
            if (discriminatorOf(msg) != index) {
                throw new IllegalStateException("SentPayloads.CLIENTBOUND is out of date with VpmNetwork registration order");
            }
            return msg;
        } finally {
            buf.release();
        }
    }

    private int discriminatorOf(Object msg) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), player.level().registryAccess());
        try {
            VpmNetwork.CHANNEL.encode(buf, msg);
            return buf.readVarInt();
        } finally {
            buf.release();
        }
    }
}
