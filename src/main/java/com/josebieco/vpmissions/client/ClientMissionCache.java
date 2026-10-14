package com.josebieco.vpmissions.client;

import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.Rank;
import com.josebieco.vpmissions.core.state.MissionStats;
import com.josebieco.vpmissions.mc.net.payloads.HistoryPage;
import com.josebieco.vpmissions.mc.net.payloads.MissionDelta;
import com.josebieco.vpmissions.mc.net.payloads.OpenBoardScreen;
import com.josebieco.vpmissions.mc.net.payloads.SyncActiveMissions;
import com.josebieco.vpmissions.mc.net.payloads.SyncRank;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import org.jspecify.annotations.Nullable;

/**
 * Client mirror of the player's mission state, fed by the server payloads (spec §9.1). Client main thread only:
 * {@link ClientPayloadHandler} applies payloads there (the channel's handlers run on the main thread) and the HUD
 * and screens read it there; it is not thread-safe. Uses no client classes itself.
 */
public final class ClientMissionCache {
    private static final ClientMissionCache INSTANCE = new ClientMissionCache();

    private final List<MissionInstance> active = new ArrayList<>();
    private int rankPoints;
    private MissionStats stats = new MissionStats();
    private @Nullable OpenBoardScreen board;
    private @Nullable HistoryPage history;
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    /** The game's cache. Tests create their own instances. */
    public static ClientMissionCache get() {
        return INSTANCE;
    }

    /** Active missions as last synced (read-only view). */
    public List<MissionInstance> active() {
        return Collections.unmodifiableList(active);
    }

    public int rankPoints() {
        return rankPoints;
    }

    public Rank rank() {
        return Rank.forPoints(rankPoints);
    }

    /** Lifetime statistics as last synced (journal, R18). */
    public MissionStats stats() {
        return stats;
    }

    /** The last board/villager screen data received. */
    public Optional<OpenBoardScreen> board() {
        return Optional.ofNullable(board);
    }

    /** The last history page received. */
    public Optional<HistoryPage> history() {
        return Optional.ofNullable(history);
    }

    /** Forgets the last history page without notifying listeners (the journal sends a new request). */
    public void clearHistory() {
        history = null;
    }

    public void apply(SyncActiveMissions msg) {
        active.clear();
        active.addAll(msg.missions());
        changed();
    }

    /** Updates the listed missions; changes of missions the cache does not know are ignored. */
    public void apply(MissionDelta msg) {
        for (MissionDelta.Change c : msg.changes()) {
            for (MissionInstance m : active) {
                if (m.getId().equals(c.missionId())) {
                    m.setProgress(c.progress());
                    m.setStatus(c.status());
                }
            }
        }
        changed();
    }

    public void apply(SyncRank msg) {
        rankPoints = msg.rankPoints();
        stats = msg.stats();
        changed();
    }

    public void apply(OpenBoardScreen msg) {
        board = msg;
        changed();
    }

    public void apply(HistoryPage msg) {
        history = msg;
        changed();
    }

    /** Runs the listener after every applied payload; returns the action that unregisters it. */
    public Runnable onChange(Runnable listener) {
        listeners.add(listener);
        return () -> listeners.remove(listener);
    }

    /** Forgets everything (on disconnect). */
    public void clear() {
        active.clear();
        rankPoints = 0;
        stats = new MissionStats();
        board = null;
        history = null;
        changed();
    }

    private void changed() {
        for (Runnable l : listeners) l.run();
    }
}
