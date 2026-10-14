package com.josebieco.vpmissions.client.screen.journal;

import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Delays the history search until the player stops typing: {@link #tick()} returns the text {@link #DELAY_TICKS}
 * client ticks (300 ms) after the last {@link #changed}. Pure (JUnit-tested).
 */
public final class SearchDebounce {
    public static final int DELAY_TICKS = 6;

    private @Nullable String pending;
    private int countdown;

    public void changed(String value) {
        pending = value;
        countdown = DELAY_TICKS;
    }

    public void cancel() {
        pending = null;
        countdown = 0;
    }

    /** Call once per client tick; the pending text when its delay has just elapsed. */
    public Optional<String> tick() {
        if (pending == null || --countdown > 0) return Optional.empty();
        String due = pending;
        pending = null;
        return Optional.of(due);
    }
}
