package com.josebieco.vpmissions.core.model;

public enum MissionStatus {
    ACTIVE, READY_TO_TURN_IN, COMPLETED, CANCELLED, EXPIRED;

    public boolean isClosed() {
        return this == COMPLETED || this == CANCELLED || this == EXPIRED;
    }
}
