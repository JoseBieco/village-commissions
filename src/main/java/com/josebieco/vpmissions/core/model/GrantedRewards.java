package com.josebieco.vpmissions.core.model;

import java.util.List;

public record GrantedRewards(int xp, List<ItemReward> items) {
    public GrantedRewards {
        items = List.copyOf(items);
    }
}
