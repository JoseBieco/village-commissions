package com.josebieco.vpmissions.core.template;

public sealed interface ParseResult {
    record Ok(MissionTemplate t) implements ParseResult {}

    record Error(String id, String reason) implements ParseResult {}
}
