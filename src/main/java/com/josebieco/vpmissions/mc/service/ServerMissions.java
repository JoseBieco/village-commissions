package com.josebieco.vpmissions.mc.service;

import com.josebieco.vpmissions.core.state.MissionService;
import com.josebieco.vpmissions.core.state.PlayerMissionState;
import com.josebieco.vpmissions.core.state.ProgressChange;
import com.josebieco.vpmissions.mc.config.VpmServerConfig;
import com.josebieco.vpmissions.mc.data.Attachments;
import com.josebieco.vpmissions.mc.data.PlayerMissionAttachment;
import net.minecraft.server.level.ServerPlayer;

/** The single facade the rest of the mc layer uses to read/change a player's missions. Server thread only. */
public final class ServerMissions {
    private ServerMissions() {}

    public static PlayerMissionState state(ServerPlayer p) {
        return attachment(p).state();
    }

    /** A service using the current {@code maxHistory} server config value (MissionService is stateless). */
    public static MissionService service() {
        return new MissionService(VpmServerConfig.MAX_HISTORY.get());
    }

    /** Call after any change to the player's state: marks it for saving and sends a full sync. */
    public static void markDirtyAndSync(ServerPlayer p) {
        attachment(p).markDirty();
        syncFull(p);
    }

    /** Call after a progress change: marks the state for saving and sends the delta. */
    public static void sendDelta(ServerPlayer p, ProgressChange c) {
        attachment(p).markDirty();
        syncDelta(p, c);
    }

    private static PlayerMissionAttachment attachment(ServerPlayer p) {
        return Attachments.player(p).orElseThrow(() ->
                new IllegalStateException("No mission data attached to player " + p.getScoreboardName()));
    }

    // TODO(Task 9): send SyncActiveMissions + SyncRank to the client. No networking yet: intentionally a no-op.
    private static void syncFull(ServerPlayer p) {}

    // TODO(Task 9): send MissionDelta(c) to the client (batched at most 1x/tick). No networking yet: no-op.
    private static void syncDelta(ServerPlayer p, ProgressChange c) {}
}
