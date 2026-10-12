package com.josebieco.vpmissions.core.model;

import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/** Mutable persisted mission state (spec 9.2). */
public final class MissionInstance {
    private final UUID id;
    private final String templateId;
    private final ObjectiveSpec objective;
    private int progress;
    private MissionStatus status;
    private final Tier tier;
    private final RewardSpec rewardSpec;
    private final Issuer issuer;
    private final long acceptedAtGameTime;
    @Nullable private Long deadlineGameTime;
    @Nullable private Long closedAtGameTime;
    @Nullable private Long closedAtEpochMillis;
    @Nullable private Location closedLocation;
    @Nullable private GrantedRewards rewardsGranted;

    /** New ACTIVE mission with zero progress. */
    public MissionInstance(UUID id, String templateId, ObjectiveSpec objective, Tier tier, RewardSpec rewardSpec,
                           Issuer issuer, long acceptedAtGameTime, @Nullable Long deadlineGameTime) {
        this.id = id;
        this.templateId = templateId;
        this.objective = objective;
        this.tier = tier;
        this.rewardSpec = rewardSpec;
        this.issuer = issuer;
        this.acceptedAtGameTime = acceptedAtGameTime;
        this.deadlineGameTime = deadlineGameTime;
        this.progress = 0;
        this.status = MissionStatus.ACTIVE;
    }

    public UUID getId() { return id; }
    public String getTemplateId() { return templateId; }
    public ObjectiveSpec getObjective() { return objective; }
    public int getProgress() { return progress; }
    public void setProgress(int progress) { this.progress = progress; }
    public MissionStatus getStatus() { return status; }
    public void setStatus(MissionStatus status) { this.status = status; }
    public Tier getTier() { return tier; }
    public RewardSpec getRewardSpec() { return rewardSpec; }
    public Issuer getIssuer() { return issuer; }
    public long getAcceptedAtGameTime() { return acceptedAtGameTime; }
    @Nullable public Long getDeadlineGameTime() { return deadlineGameTime; }
    public void setDeadlineGameTime(@Nullable Long v) { this.deadlineGameTime = v; }
    @Nullable public Long getClosedAtGameTime() { return closedAtGameTime; }
    public void setClosedAtGameTime(@Nullable Long v) { this.closedAtGameTime = v; }
    @Nullable public Long getClosedAtEpochMillis() { return closedAtEpochMillis; }
    public void setClosedAtEpochMillis(@Nullable Long v) { this.closedAtEpochMillis = v; }
    @Nullable public Location getClosedLocation() { return closedLocation; }
    public void setClosedLocation(@Nullable Location v) { this.closedLocation = v; }
    @Nullable public GrantedRewards getRewardsGranted() { return rewardsGranted; }
    public void setRewardsGranted(@Nullable GrantedRewards v) { this.rewardsGranted = v; }
}
