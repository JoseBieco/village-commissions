package com.josebieco.vpmissions.mc.net;

import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.state.PlayerMissionState;
import com.josebieco.vpmissions.core.state.ProgressChange;
import com.josebieco.vpmissions.mc.net.payloads.MissionDelta;
import com.josebieco.vpmissions.mc.net.payloads.SyncActiveMissions;
import com.josebieco.vpmissions.mc.net.payloads.SyncRank;
import com.josebieco.vpmissions.mc.service.ServerMissions;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

/**
 * Server → client mission sync (spec §9.3). Full sync ({@link SyncActiveMissions} + {@link SyncRank}) on login,
 * respawn, dimension change and after any state change; progress changes are queued per player and sent as one
 * {@link MissionDelta} at the end of the server tick (at most once per tick per player). Server thread only.
 */
public final class MissionSync {
    /** player uuid → mission id → merged change, in first-change order. */
    private static final Map<UUID, LinkedHashMap<UUID, MissionDelta.Change>> PENDING = new HashMap<>();

    private MissionSync() {}

    public static void register() {
        TickEvent.ServerTickEvent.Post.BUS.addListener(e -> flush(e.server()));
        PlayerEvent.PlayerLoggedInEvent.BUS.addListener(e -> fullIfServer(e.getEntity()));
        PlayerEvent.PlayerRespawnEvent.BUS.addListener(e -> fullIfServer(e.getEntity()));
        PlayerEvent.PlayerChangedDimensionEvent.BUS.addListener(e -> fullIfServer(e.getEntity()));
        PlayerEvent.PlayerLoggedOutEvent.BUS.addListener(e -> PENDING.remove(e.getEntity().getUUID()));
    }

    /**
     * Sends the player's active missions and rank points, and drops the player's queued deltas: none may name a
     * mission the client no longer has (turned in, cancelled, expired) or carry values older than this sync. A queued
     * status change of a still-active mission is kept, rewritten to its current progress/status, so the READY toast
     * (R7) is not lost when a full sync happens in the same tick.
     */
    public static void full(ServerPlayer p) {
        PlayerMissionState state = ServerMissions.state(p);
        LinkedHashMap<UUID, MissionDelta.Change> queued = PENDING.remove(p.getUUID());
        if (queued != null) {
            LinkedHashMap<UUID, MissionDelta.Change> kept = new LinkedHashMap<>();
            for (MissionInstance m : state.active()) {
                MissionDelta.Change c = queued.get(m.getId());
                if (c != null && c.statusChanged()) {
                    kept.put(m.getId(), new MissionDelta.Change(m.getId(), m.getProgress(), m.getStatus(), true));
                }
            }
            if (!kept.isEmpty()) PENDING.put(p.getUUID(), kept);
        }
        VpmNetwork.sendToPlayer(p, SyncActiveMissions.of(state.active()));
        VpmNetwork.sendToPlayer(p, new SyncRank(state.rankPoints()));
    }

    /** Queues a progress change; several changes of one mission within a tick are merged. */
    public static void queue(ServerPlayer p, ProgressChange c) {
        MissionDelta.Change change = MissionDelta.Change.of(c);
        PENDING.computeIfAbsent(p.getUUID(), k -> new LinkedHashMap<>())
                .merge(change.missionId(), change, MissionDelta.Change::then);
    }

    /** Sends every queued delta to its player (if still online) and clears the queue. */
    public static void flush(MinecraftServer server) {
        if (PENDING.isEmpty()) return;
        for (Map.Entry<UUID, LinkedHashMap<UUID, MissionDelta.Change>> e : PENDING.entrySet()) {
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey()); // current object (respawn replaces it)
            if (p != null) VpmNetwork.sendToPlayer(p, new MissionDelta(List.copyOf(e.getValue().values())));
        }
        PENDING.clear();
    }

    /** The changes waiting for the end of the tick (tests and diagnostics). */
    public static List<MissionDelta.Change> pending(UUID player) {
        LinkedHashMap<UUID, MissionDelta.Change> changes = PENDING.get(player);
        return changes == null ? List.of() : List.copyOf(changes.values());
    }

    private static void fullIfServer(Player player) {
        if (player instanceof ServerPlayer sp) full(sp);
    }
}
