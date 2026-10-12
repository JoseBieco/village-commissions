package com.josebieco.vpmissions.core.gen;

import com.josebieco.vpmissions.core.model.OfferSource;
import org.jetbrains.annotations.Nullable;

/** villagerLevel is 1..5 for villagers, 0 for the board. */
public record OfferContext(OfferSource source, @Nullable String profession, int villagerLevel, long seed, int slots) {}
