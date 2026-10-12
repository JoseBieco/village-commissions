package com.josebieco.vpmissions.core.state;

import com.josebieco.vpmissions.core.model.MissionStatus;
import com.josebieco.vpmissions.core.model.ObjectiveKind;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Lifetime counters; never truncated. Public setters exist for restoring from persistence. */
public final class MissionStats {
    private final Map<MissionStatus, Integer> byStatus = new EnumMap<>(MissionStatus.class);
    private final Map<ObjectiveKind, Integer> completedByKind = new EnumMap<>(ObjectiveKind.class);
    private final Map<String, Integer> bossesKilled = new LinkedHashMap<>();

    public int byStatus(MissionStatus s) { return byStatus.getOrDefault(s, 0); }
    public int completedByKind(ObjectiveKind k) { return completedByKind.getOrDefault(k, 0); }
    /** Mutable map; also used to restore from persistence. */
    public Map<String, Integer> bossesKilled() { return bossesKilled; }

    public void setByStatus(MissionStatus s, int n) { byStatus.put(s, n); }
    public void setCompletedByKind(ObjectiveKind k, int n) { completedByKind.put(k, n); }

    void incrementStatus(MissionStatus s) { byStatus.merge(s, 1, Integer::sum); }
    void incrementCompleted(ObjectiveKind k) { completedByKind.merge(k, 1, Integer::sum); }
    void incrementBoss(String target) { bossesKilled.merge(target, 1, Integer::sum); }
}
