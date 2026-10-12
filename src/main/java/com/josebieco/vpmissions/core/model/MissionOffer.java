package com.josebieco.vpmissions.core.model;

import java.util.UUID;

/** timeLimitTicks: 0 means no deadline. */
public record MissionOffer(UUID offerId, String templateId, ObjectiveSpec objective, Tier tier,
                           RewardSpec reward, long timeLimitTicks, Rank requiredRank) {}
