package com.josebieco.vpmissions.core.gen;

import com.josebieco.vpmissions.core.model.*;
import com.josebieco.vpmissions.core.template.MissionTemplate;
import com.josebieco.vpmissions.core.template.TemplateIndex;
import java.util.*;

public final class MissionGenerator {
    private static final long TICKS_PER_DAY = 24000L;

    private MissionGenerator() {}

    public static List<MissionOffer> generate(OfferContext ctx, TemplateIndex idx) {
        Random r = new Random(ctx.seed());
        List<MissionOffer> out = new ArrayList<>();
        Set<String> used = new HashSet<>();
        for (int slot = 0; slot < ctx.slots(); slot++) {
            Tier tier = rollTier(r);
            Tier cap = cap(ctx);
            if (cap != null && tier.compareTo(cap) > 0) tier = cap;
            MissionTemplate t = pick(ctx, idx, tier, used, r);
            if (t == null) t = pick(ctx, idx, tier, Set.of(), r); // no alternatives left: allow a repeat
            if (t == null) continue;
            used.add(t.id());
            out.add(rollOffer(t, new UUID(ctx.seed(), slot), r));
        }
        return out;
    }

    private static Tier cap(OfferContext ctx) {
        if (ctx.source() != OfferSource.VILLAGER) return null;
        return switch (ctx.villagerLevel()) {
            case 1 -> Tier.COMMON;
            case 2 -> Tier.UNCOMMON;
            case 3 -> Tier.RARE;
            default -> Tier.EPIC;
        };
    }

    private static Tier rollTier(Random r) {
        int total = 0;
        for (Tier t : Tier.values()) total += t.offerWeight();
        int roll = r.nextInt(total);
        for (Tier t : Tier.values()) {
            roll -= t.offerWeight();
            if (roll < 0) return t;
        }
        return Tier.COMMON;
    }

    /** Walks from the rolled tier down to COMMON, returning the first non-empty weighted pick, or null. */
    private static MissionTemplate pick(OfferContext ctx, TemplateIndex idx, Tier start, Set<String> exclude, Random r) {
        for (Tier tier = start; tier != null; tier = tier.lower()) {
            List<MissionTemplate> pool = idx.eligible(tier, ctx.source(), ctx.profession()).stream()
                    .filter(t -> !exclude.contains(t.id())).toList();
            if (pool.isEmpty()) continue;
            int total = 0;
            for (MissionTemplate t : pool) total += Math.max(t.weight(), 0);
            if (total <= 0) return pool.get(r.nextInt(pool.size()));
            int roll = r.nextInt(total);
            for (MissionTemplate t : pool) {
                roll -= Math.max(t.weight(), 0);
                if (roll < 0) return t;
            }
        }
        return null;
    }

    /** Rolls count, time limit and xp of a template into an offer (the same roll the generator uses for board slots). */
    public static MissionOffer rollOffer(MissionTemplate t, UUID offerId, Random r) {
        int count = t.count().roll(r);
        long ticks = t.timeLimitDays() == null ? 0L : t.timeLimitDays().roll(r) * TICKS_PER_DAY;
        int xp = (t.xp() != null ? t.xp() : t.tier().defaultXp()).roll(r);
        return new MissionOffer(offerId, t.id(), new ObjectiveSpec(t.kind(), t.target(), count),
                t.tier(), new RewardSpec(xp, t.lootTable()), ticks, t.minRank());
    }
}
