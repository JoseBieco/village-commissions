package com.josebieco.vpmissions.core.model;

import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/**
 * Who offered a mission. The villager's custom name is clipped to {@value #MAX_VILLAGER_NAME} code points: the issuer
 * travels as JSON inside size-capped payloads (the client echoes it back in accept / turn-in), and a custom name set
 * by command can be arbitrarily long. Clipping here also covers issuers read from older saves.
 */
public record Issuer(IssuerType type, String dimension, long packedPos,
                     @Nullable UUID villagerUuid, @Nullable String villagerName, @Nullable String profession) {
    public static final int MAX_VILLAGER_NAME = 64;

    public Issuer {
        if (villagerName != null && villagerName.codePointCount(0, villagerName.length()) > MAX_VILLAGER_NAME) {
            villagerName = villagerName.substring(0, villagerName.offsetByCodePoints(0, MAX_VILLAGER_NAME));
        }
    }
}
