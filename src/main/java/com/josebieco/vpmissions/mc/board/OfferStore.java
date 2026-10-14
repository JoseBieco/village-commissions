package com.josebieco.vpmissions.mc.board;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.josebieco.vpmissions.core.gen.MissionGenerator;
import com.josebieco.vpmissions.core.gen.OfferContext;
import com.josebieco.vpmissions.core.gen.OfferSeeds;
import com.josebieco.vpmissions.core.json.CoreJson;
import com.josebieco.vpmissions.core.model.Issuer;
import com.josebieco.vpmissions.core.model.MissionOffer;
import com.josebieco.vpmissions.core.model.ObjectiveKind;
import com.josebieco.vpmissions.core.model.OfferSource;
import com.josebieco.vpmissions.core.template.TemplateIndex;
import com.josebieco.vpmissions.mc.config.VpmServerConfig;
import com.josebieco.vpmissions.mc.data.Attachments;
import com.josebieco.vpmissions.mc.data.MissionTemplateLoader;
import com.josebieco.vpmissions.mc.service.IssuerResolver;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StrictJsonParser;
import net.minecraft.world.entity.npc.villager.Villager;
import org.jspecify.annotations.Nullable;

/**
 * The offers of an issuer, board or villager alike. Offers belong to the issuer (same for every player) and are
 * regenerated when the stored refresh cycle differs from the current one ({@code level.getGameTime()},
 * {@code offerRefreshDays}). Server thread only: {@link #take} is a single check-and-remove, so of two takes of the
 * same offer only the first succeeds (review focus 1).
 */
public final class OfferStore {
    /** Where an issuer keeps its offers: {@link MissionBoardBlockEntity} or the villager's offers capability. */
    public interface Holder {
        List<MissionOffer> offers();

        long cycle();

        void set(List<MissionOffer> offers, long cycle);
    }

    private OfferStore() {}

    /**
     * The templates offers are generated from. With {@code enableBossMissions=false} boss templates are left out
     * (ruling R20: this only filters generation; accepted boss missions are still credited).
     */
    public static TemplateIndex generationIndex() {
        TemplateIndex all = MissionTemplateLoader.current();
        return VpmServerConfig.ENABLE_BOSS_MISSIONS.get() ? all : all.without(t -> t.kind() == ObjectiveKind.KILL_BOSS);
    }

    /** The issuer's current offers (generated or refreshed for the current cycle); empty if the issuer is gone. */
    public static List<MissionOffer> offersFor(ServerLevel l, Issuer issuer) {
        Resolved r = resolve(l, issuer);
        return r == null ? List.of() : current(l, r);
    }

    /** Removes the offer from the issuer's current offers; false if it is not there (already taken, refreshed, gone). */
    public static boolean take(ServerLevel l, Issuer issuer, UUID offerId) {
        Resolved r = resolve(l, issuer);
        if (r == null) return false;
        List<MissionOffer> offers = current(l, r);
        List<MissionOffer> rest = offers.stream().filter(o -> !o.offerId().equals(offerId)).toList();
        if (rest.size() == offers.size()) return false;
        r.holder().set(rest, r.holder().cycle());
        return true;
    }

    /** Offers as a CoreJson array string, the persisted form used by boards and villagers. */
    public static String encode(List<MissionOffer> offers) {
        JsonArray array = new JsonArray();
        for (MissionOffer o : offers) array.add(CoreJson.write(o));
        return array.toString();
    }

    /** Inverse of {@link #encode}; throws a RuntimeException (JSON or CoreJson) if the string is unreadable. */
    public static List<MissionOffer> decode(String raw) {
        List<MissionOffer> read = new ArrayList<>();
        for (JsonElement e : StrictJsonParser.parse(raw).getAsJsonArray()) read.add(CoreJson.readOffer(e.getAsJsonObject()));
        return List.copyOf(read);
    }

    private record Resolved(Holder holder, OfferSource source, @Nullable String profession, int villagerLevel,
                            int slots, long issuerKey) {}

    private static List<MissionOffer> current(ServerLevel l, Resolved r) {
        long cycle = OfferSeeds.cycle(l.getGameTime(), VpmServerConfig.OFFER_REFRESH_DAYS.get());
        if (r.holder().cycle() != cycle) {
            long seed = OfferSeeds.seed(l.getSeed(), r.issuerKey(), cycle);
            OfferContext ctx = new OfferContext(r.source(), r.profession(), r.villagerLevel(), seed, r.slots());
            r.holder().set(MissionGenerator.generate(ctx, generationIndex()), cycle);
        }
        return r.holder().offers();
    }

    private static @Nullable Resolved resolve(ServerLevel l, Issuer issuer) {
        return switch (issuer.type()) {
            case BOARD -> resolveBoard(l, issuer);
            case VILLAGER -> resolveVillager(l, issuer);
        };
    }

    private static @Nullable Resolved resolveBoard(ServerLevel l, Issuer issuer) {
        if (!issuer.dimension().equals(l.dimension().identifier().toString())) return null;
        BlockPos pos = BlockPos.of(issuer.packedPos());
        if (!l.isLoaded(pos) || !(l.getBlockEntity(pos) instanceof MissionBoardBlockEntity board)) return null;
        return new Resolved(board, OfferSource.BOARD, null, 0, VpmServerConfig.BOARD_OFFER_COUNT.get(),
                pos.asLong() ^ board.salt()); // R14: placement salt, so a replaced board gets fresh offers
    }

    /** Uses the live villager (profession and level now), so a villager that lost its job has no offers. */
    private static @Nullable Resolved resolveVillager(ServerLevel l, Issuer issuer) {
        UUID uuid = issuer.villagerUuid();
        if (uuid == null || !(l.getEntityInAnyDimension(uuid) instanceof Villager v) || !v.isAlive()) return null;
        Optional<Issuer> live = IssuerResolver.villager(v);
        if (live.isEmpty()) return null;
        int level = v.getVillagerData().level();
        return Attachments.villager(v)
                .map(data -> new Resolved(data, OfferSource.VILLAGER, live.get().profession(), level, level >= 2 ? 2 : 1,
                        uuid.getMostSignificantBits() ^ uuid.getLeastSignificantBits()))
                .orElse(null);
    }
}
