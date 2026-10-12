package com.josebieco.vpmissions.core.model;

import java.util.UUID;
import org.jetbrains.annotations.Nullable;

public record Issuer(IssuerType type, String dimension, long packedPos,
                     @Nullable UUID villagerUuid, @Nullable String villagerName, @Nullable String profession) {}
