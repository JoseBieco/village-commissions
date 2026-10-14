package com.josebieco.vpmissions.core.state;

import com.josebieco.vpmissions.core.model.GrantedRewards;
import com.josebieco.vpmissions.core.model.Issuer;
import com.josebieco.vpmissions.core.model.Location;
import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.MissionOffer;
import com.josebieco.vpmissions.core.model.MissionStatus;
import com.josebieco.vpmissions.core.model.ObjectiveKind;
import com.josebieco.vpmissions.core.model.Rank;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class MissionService {
    private final int maxHistory;

    public MissionService(int maxHistory) { this.maxHistory = maxHistory; }

    public AcceptResult canAccept(PlayerMissionState s, MissionOffer o) {
        Rank rank = s.rank();
        if (o.requiredRank().compareTo(rank) > 0) return AcceptResult.RANK_TOO_LOW;
        // One event credits every matching active mission, so the same template twice would double-count.
        for (MissionInstance m : s.active()) {
            if (m.getTemplateId().equals(o.templateId())) return AcceptResult.ALREADY_ACTIVE;
        }
        if (s.active().size() >= rank.maxActive()) return AcceptResult.NO_SLOT;
        return AcceptResult.OK;
    }

    public MissionInstance accept(PlayerMissionState s, MissionOffer o, Issuer issuer, long gameTime) {
        AcceptResult r = canAccept(s, o);
        if (r != AcceptResult.OK) throw new IllegalStateException("Cannot accept offer: " + r);
        return acceptUnchecked(s, o, issuer, gameTime);
    }

    /** Admin path: accepts the offer ignoring the rank, slot and one-per-template limits. */
    public MissionInstance acceptUnchecked(PlayerMissionState s, MissionOffer o, Issuer issuer, long gameTime) {
        Long deadline = o.timeLimitTicks() > 0 ? gameTime + o.timeLimitTicks() : null;
        MissionInstance m = new MissionInstance(UUID.randomUUID(), o.templateId(), o.objective(), o.tier(),
                o.reward(), issuer, gameTime, deadline);
        s.active().add(m);
        return m;
    }

    /** For cumulative objectives. A READY mission never reverts. */
    public Optional<ProgressChange> addProgress(PlayerMissionState s, UUID id, int amount) {
        MissionInstance m = find(s, id);
        if (m == null || m.getStatus() != MissionStatus.ACTIVE) return Optional.empty();
        return applyProgress(m, m.getProgress() + amount);
    }

    /** For collect objectives (inventory count): can move READY back to ACTIVE. */
    public Optional<ProgressChange> setProgress(PlayerMissionState s, UUID id, int value) {
        MissionInstance m = find(s, id);
        if (m == null) return Optional.empty();
        if (m.getObjective().kind().cumulative() && m.getStatus() == MissionStatus.READY_TO_TURN_IN) {
            return Optional.empty();
        }
        return applyProgress(m, value);
    }

    private Optional<ProgressChange> applyProgress(MissionInstance m, int raw) {
        int count = m.getObjective().count();
        int progress = Math.max(0, Math.min(count, raw));
        MissionStatus before = m.getStatus();
        MissionStatus after = progress >= count ? MissionStatus.READY_TO_TURN_IN : MissionStatus.ACTIVE;
        if (progress == m.getProgress() && after == before) return Optional.empty();
        m.setProgress(progress);
        m.setStatus(after);
        return Optional.of(new ProgressChange(m.getId(), progress, after, after != before));
    }

    public TurnInResult turnIn(PlayerMissionState s, UUID id, GrantedRewards g, Location at, long gameTime, long epochMillis) {
        MissionInstance m = find(s, id);
        if (m == null) throw new IllegalArgumentException("Unknown active mission: " + id);
        if (m.getStatus() != MissionStatus.READY_TO_TURN_IN) {
            throw new IllegalStateException("Mission not ready to turn in: " + m.getStatus());
        }
        Rank before = s.rank();
        m.setRewardsGranted(g);
        m.setClosedLocation(at);
        close(s, m, MissionStatus.COMPLETED, gameTime, epochMillis);
        s.addRankPoints(m.getTier().rankPoints());
        s.stats().incrementCompleted(m.getObjective().kind());
        if (m.getObjective().kind() == ObjectiveKind.KILL_BOSS) s.stats().incrementBoss(m.getObjective().target());
        return new TurnInResult(before, s.rank());
    }

    public boolean cancel(PlayerMissionState s, UUID id, long gameTime, long epochMillis) {
        MissionInstance m = find(s, id);
        if (m == null) return false;
        close(s, m, MissionStatus.CANCELLED, gameTime, epochMillis);
        return true;
    }

    /** Expires active missions (ACTIVE or READY_TO_TURN_IN) whose deadline has passed. */
    public List<MissionInstance> expireDue(PlayerMissionState s, long gameTime, long epochMillis) {
        List<MissionInstance> due = new ArrayList<>();
        for (MissionInstance m : s.active()) {
            Long d = m.getDeadlineGameTime();
            if (d != null && gameTime >= d) due.add(m);
        }
        for (MissionInstance m : due) close(s, m, MissionStatus.EXPIRED, m.getDeadlineGameTime(), epochMillis);
        return due;
    }

    private void close(PlayerMissionState s, MissionInstance m, MissionStatus status, long gameTime, long epochMillis) {
        s.active().remove(m);
        m.setStatus(status);
        m.setClosedAtGameTime(gameTime);
        m.setClosedAtEpochMillis(epochMillis);
        s.history().addFirst(m);
        while (s.history().size() > maxHistory) s.history().removeLast();
        s.stats().incrementStatus(status);
    }

    private static MissionInstance find(PlayerMissionState s, UUID id) {
        for (MissionInstance m : s.active()) if (m.getId().equals(id)) return m;
        return null;
    }
}
