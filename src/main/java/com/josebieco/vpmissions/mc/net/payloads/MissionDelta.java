package com.josebieco.vpmissions.mc.net.payloads;

import com.josebieco.vpmissions.core.model.MissionStatus;
import com.josebieco.vpmissions.core.state.ProgressChange;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * S→C: progress/status changes of active missions, at most one payload per player per server tick. A mission
 * appears once; {@code statusChanged} is true if its status changed at any point of the batch (R7: the client
 * shows the READY toast from it).
 */
public record MissionDelta(List<Change> changes) {
    public record Change(UUID missionId, int progress, MissionStatus status, boolean statusChanged) {
        private static final StreamCodec<ByteBuf, MissionStatus> STATUS =
                ByteBufCodecs.idMapper(i -> MissionStatus.values()[i], MissionStatus::ordinal);
        public static final StreamCodec<RegistryFriendlyByteBuf, Change> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Change::missionId,
                ByteBufCodecs.VAR_INT, Change::progress,
                STATUS, Change::status,
                ByteBufCodecs.BOOL, Change::statusChanged,
                Change::new);

        public static Change of(ProgressChange c) {
            return new Change(c.missionId(), c.progress(), c.status(), c.statusChanged());
        }

        /** This change followed by a later one of the same mission: latest values, status change kept. */
        public Change then(Change later) {
            return new Change(missionId, later.progress, later.status, statusChanged || later.statusChanged);
        }
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, MissionDelta> STREAM_CODEC = StreamCodec.composite(
            Change.STREAM_CODEC.apply(ByteBufCodecs.list()), MissionDelta::changes, MissionDelta::new);

    public MissionDelta {
        changes = List.copyOf(changes);
    }
}
