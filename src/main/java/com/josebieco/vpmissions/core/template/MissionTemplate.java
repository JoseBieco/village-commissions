package com.josebieco.vpmissions.core.template;

import com.josebieco.vpmissions.core.model.*;
import java.util.Set;
import org.jetbrains.annotations.Nullable;

/** A parsed datapack mission template. {@code lootTable} is stored resolved (never null from the parser). */
public record MissionTemplate(String id, ObjectiveKind kind, String target, IntRange count, Tier tier,
                              Set<OfferSource> sources, Set<String> professions, Rank minRank, int weight,
                              @Nullable IntRange timeLimitDays, @Nullable IntRange xp, @Nullable String lootTable) {}
