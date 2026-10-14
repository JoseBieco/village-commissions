package com.josebieco.vpmissions.mc.net;

import org.jspecify.annotations.Nullable;

/**
 * Outcome of a client action handled by {@link ServerPayloadHandlers}. Failures the player can understand carry a
 * translated system message; {@link #IGNORED} is an invalid packet, dropped silently with a DEBUG log (spec §11).
 */
public enum ActionResult {
    OK(null),
    IGNORED(null),
    OFFER_TAKEN("vpmissions.msg.offer_taken"),
    NO_SLOT("vpmissions.msg.no_slot"),
    RANK_TOO_LOW("vpmissions.msg.rank_too_low"),
    ALREADY_ACTIVE("vpmissions.msg.already_active"),
    TOO_FAR("vpmissions.msg.too_far"),
    MISSING_ITEMS("vpmissions.msg.missing_items"),
    WRONG_ISSUER("vpmissions.msg.wrong_issuer");

    private final @Nullable String messageKey;

    ActionResult(@Nullable String messageKey) {
        this.messageKey = messageKey;
    }

    /** Translation key of the system message sent to the player, or null when nothing is shown. */
    public @Nullable String messageKey() {
        return messageKey;
    }
}
