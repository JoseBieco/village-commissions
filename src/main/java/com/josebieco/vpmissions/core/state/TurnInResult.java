package com.josebieco.vpmissions.core.state;

import com.josebieco.vpmissions.core.model.Rank;

public record TurnInResult(Rank before, Rank after) {
    public boolean rankedUp() { return after != before; }
}
