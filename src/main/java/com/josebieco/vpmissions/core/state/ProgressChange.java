package com.josebieco.vpmissions.core.state;

import com.josebieco.vpmissions.core.model.MissionStatus;
import java.util.UUID;

public record ProgressChange(UUID missionId, int progress, MissionStatus status, boolean statusChanged) {}
