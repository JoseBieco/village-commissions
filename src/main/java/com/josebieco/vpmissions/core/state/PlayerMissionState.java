package com.josebieco.vpmissions.core.state;

import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.Rank;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public final class PlayerMissionState {
    private final List<MissionInstance> active = new ArrayList<>();
    private final Deque<MissionInstance> history = new ArrayDeque<>();
    private int rankPoints;
    private final MissionStats stats = new MissionStats();

    public PlayerMissionState() {}

    /** Restore constructor; history is most recent first. Restore stats via stats() setters. */
    public PlayerMissionState(List<MissionInstance> active, List<MissionInstance> history, int rankPoints) {
        this.active.addAll(active);
        this.history.addAll(history);
        this.rankPoints = rankPoints;
    }

    public List<MissionInstance> active() { return active; }
    public Deque<MissionInstance> history() { return history; }
    public int rankPoints() { return rankPoints; }
    public Rank rank() { return Rank.forPoints(rankPoints); }
    public MissionStats stats() { return stats; }

    void addRankPoints(int n) { rankPoints += n; }

    /** Admin override (points otherwise only ever grow, through turn-ins). */
    public void setRankPoints(int points) {
        if (points < 0) throw new IllegalArgumentException("rank points must be >= 0: " + points);
        rankPoints = points;
    }
}
