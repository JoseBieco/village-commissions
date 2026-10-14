package com.josebieco.vpmissions.client;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Remembers which active missions already showed the READY toast, so a collect mission flipping
 * READY → ACTIVE → READY (items dropped and picked up again) toasts only once. An id is forgotten when its mission
 * leaves the client cache (turned in, cancelled, expired) and on logout.
 */
final class ReadyToastTracker {
    private final Set<UUID> toasted = new HashSet<>();

    /** True the first time {@code missionId} becomes READY while active; false for every later READY of it. */
    boolean firstReady(UUID missionId) {
        return toasted.add(missionId);
    }

    /** Forgets the ids that are no longer active. */
    void retainActive(Collection<UUID> activeIds) {
        toasted.retainAll(Set.copyOf(activeIds));
    }

    void clear() {
        toasted.clear();
    }
}
