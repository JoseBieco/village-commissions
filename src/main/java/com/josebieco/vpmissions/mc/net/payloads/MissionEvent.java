package com.josebieco.vpmissions.mc.net.payloads;

import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.Rank;
import com.josebieco.vpmissions.core.state.TurnInResult;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * S→C: a one-off mission event the client shows as a toast (Task 14): a mission turned in or expired, or a rank up.
 * Full syncs cannot tell these apart (a mission that leaves the active list may have been turned in, cancelled or
 * expired), so the server says what happened. {@code missionJson} is the closed mission as CoreJson (with its
 * rewards for TURNED_IN), empty for RANK_UP; {@code rank} is the player's rank after the event. Sounds are played by
 * the server, not by the toast.
 */
public record MissionEvent(Type type, String missionJson, Rank rank) {
    public enum Type { TURNED_IN, EXPIRED, RANK_UP }

    private static final StreamCodec<ByteBuf, Type> TYPE = ByteBufCodecs.idMapper(i -> Type.values()[i], Type::ordinal);
    private static final StreamCodec<ByteBuf, Rank> RANK = ByteBufCodecs.idMapper(i -> Rank.values()[i], Rank::ordinal);
    public static final StreamCodec<RegistryFriendlyByteBuf, MissionEvent> STREAM_CODEC = StreamCodec.composite(
            TYPE, MissionEvent::type,
            WireJson.LARGE, MissionEvent::missionJson,
            RANK, MissionEvent::rank,
            MissionEvent::new);

    /** The events of a turn-in: TURNED_IN, then RANK_UP if the rank changed. */
    public static List<MissionEvent> turnedIn(MissionInstance completed, TurnInResult result) {
        List<MissionEvent> events = new ArrayList<>();
        events.add(new MissionEvent(Type.TURNED_IN, WireJson.instance(completed), result.after()));
        if (result.rankedUp()) events.add(new MissionEvent(Type.RANK_UP, "", result.after()));
        return events;
    }

    public static MissionEvent expired(MissionInstance expired, Rank rank) {
        return new MissionEvent(Type.EXPIRED, WireJson.instance(expired), rank);
    }

    /** The closed mission (fresh object on every call); empty for RANK_UP or an unreadable body. */
    public Optional<MissionInstance> mission() {
        return missionJson.isEmpty() ? Optional.empty() : WireJson.instance(missionJson);
    }
}
