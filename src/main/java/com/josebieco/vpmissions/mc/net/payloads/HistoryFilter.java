package com.josebieco.vpmissions.mc.net.payloads;

import com.josebieco.vpmissions.core.model.MissionStatus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** The journal's history tabs: completed missions, or cancelled + expired ones. */
public enum HistoryFilter {
    COMPLETED, CANCELLED_OR_EXPIRED;

    public static final StreamCodec<ByteBuf, HistoryFilter> STREAM_CODEC =
            ByteBufCodecs.idMapper(i -> values()[i], HistoryFilter::ordinal);

    public boolean matches(MissionStatus s) {
        return switch (this) {
            case COMPLETED -> s == MissionStatus.COMPLETED;
            case CANCELLED_OR_EXPIRED -> s == MissionStatus.CANCELLED || s == MissionStatus.EXPIRED;
        };
    }
}
