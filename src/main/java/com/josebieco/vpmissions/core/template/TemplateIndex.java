package com.josebieco.vpmissions.core.template;

import com.josebieco.vpmissions.core.model.OfferSource;
import com.josebieco.vpmissions.core.model.Tier;
import java.util.*;
import java.util.function.Predicate;
import org.jetbrains.annotations.Nullable;

/** Immutable lookup of templates. Results are ordered by id so generation is deterministic. */
public final class TemplateIndex {
    private final Map<String, MissionTemplate> byId;
    private final List<MissionTemplate> sorted;

    private TemplateIndex(Map<String, MissionTemplate> byId) {
        this.byId = byId;
        this.sorted = byId.values().stream().sorted(Comparator.comparing(MissionTemplate::id)).toList();
    }

    /** Later templates with a duplicate id replace earlier ones. */
    public static TemplateIndex of(Collection<MissionTemplate> ts) {
        Map<String, MissionTemplate> m = new HashMap<>();
        for (MissionTemplate t : ts) m.put(t.id(), t);
        return new TemplateIndex(Map.copyOf(m));
    }

    public List<MissionTemplate> eligible(Tier tier, OfferSource src, @Nullable String profession) {
        return sorted.stream()
                .filter(t -> t.tier() == tier && t.sources().contains(src))
                .filter(t -> src != OfferSource.VILLAGER || (profession != null && t.professions().contains(profession)))
                .toList();
    }

    public Optional<MissionTemplate> get(String id) { return Optional.ofNullable(byId.get(id)); }

    /** Every template, ordered by id. */
    public List<MissionTemplate> all() { return sorted; }

    /** A view without the templates matching {@code excluded}; this index is unchanged. */
    public TemplateIndex without(Predicate<MissionTemplate> excluded) {
        return of(sorted.stream().filter(t -> !excluded.test(t)).toList());
    }

    public int size() { return byId.size(); }
}
