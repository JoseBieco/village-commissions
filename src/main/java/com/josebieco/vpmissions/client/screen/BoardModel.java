package com.josebieco.vpmissions.client.screen;

import com.josebieco.vpmissions.core.model.Issuer;
import com.josebieco.vpmissions.core.model.MissionInstance;
import com.josebieco.vpmissions.core.model.MissionOffer;
import com.josebieco.vpmissions.core.state.AcceptResult;
import com.josebieco.vpmissions.core.state.MissionService;
import com.josebieco.vpmissions.core.state.PlayerMissionState;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Pure logic of {@link MissionBoardScreen} (no Minecraft classes, unit-tested): the list rows, the selection kept
 * across refreshes (R17), scrolling and the client-side copy of the server's accept check.
 */
final class BoardModel {
    /** The game's day length in ticks (global constraint). */
    static final long DAY_TICKS = 24000L;

    sealed interface Row permits OfferRow, HeaderRow, TurnInRow {}

    /** An offer of the issuer with the item ids its loot table can give. */
    record OfferRow(MissionOffer offer, List<String> loot) implements Row {}

    /** The "Turn in" section title (not selectable). */
    record HeaderRow() implements Row {}

    /** An active mission of the player that can be turned in at this issuer (live object from the client cache). */
    record TurnInRow(MissionInstance mission) implements Row {}

    private BoardModel() {}

    /**
     * Offers first, then, if any, a header and the turn-in missions in payload order. Turn-in ids the cache does not
     * know (yet) are skipped; a missing loot list is empty.
     */
    static List<Row> rows(List<MissionOffer> offers, List<List<String>> loot, List<UUID> turnInIds,
                          List<MissionInstance> active) {
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < offers.size(); i++) {
            rows.add(new OfferRow(offers.get(i), i < loot.size() ? loot.get(i) : List.of()));
        }
        List<Row> turnIns = new ArrayList<>();
        for (UUID id : turnInIds) {
            for (MissionInstance m : active) {
                if (m.getId().equals(id)) turnIns.add(new TurnInRow(m));
            }
        }
        if (!turnIns.isEmpty()) {
            rows.add(new HeaderRow());
            rows.addAll(turnIns);
        }
        return rows;
    }

    /** The id that identifies a row across refreshes (offer id / mission id); null for the header. */
    static @Nullable UUID key(Row row) {
        return switch (row) {
            case OfferRow o -> o.offer().offerId();
            case TurnInRow t -> t.mission().getId();
            case HeaderRow h -> null;
        };
    }

    static boolean selectable(Row row) {
        return !(row instanceof HeaderRow);
    }

    /**
     * The row to select after the rows changed: the one with the previous key if still there; otherwise the first
     * selectable row at or after the previous index, else the last selectable row before it; -1 if none.
     */
    static int reselect(List<Row> rows, @Nullable UUID previousKey, int previousIndex) {
        if (previousKey != null) {
            for (int i = 0; i < rows.size(); i++) {
                if (previousKey.equals(key(rows.get(i)))) return i;
            }
        }
        int start = Math.max(0, previousIndex);
        for (int i = start; i < rows.size(); i++) if (selectable(rows.get(i))) return i;
        for (int i = Math.min(start, rows.size()) - 1; i >= 0; i--) if (selectable(rows.get(i))) return i;
        return -1;
    }

    /** The same check the server runs on Accept ({@link MissionService#canAccept}), on the cached state. */
    static AcceptResult acceptState(MissionOffer offer, List<MissionInstance> active, int rankPoints) {
        PlayerMissionState state = new PlayerMissionState(new ArrayList<>(active), new ArrayList<>(), rankPoints);
        return new MissionService(0).canAccept(state, offer);
    }

    /** Same board (dimension + position) or same villager (UUID; villagers move). */
    static boolean sameIssuer(Issuer a, Issuer b) {
        if (a.type() != b.type()) return false;
        return switch (a.type()) {
            case BOARD -> a.dimension().equals(b.dimension()) && a.packedPos() == b.packedPos();
            case VILLAGER -> Objects.equals(a.villagerUuid(), b.villagerUuid());
        };
    }

    static int clampScroll(int scroll, int rowCount, int visible) {
        return Math.max(0, Math.min(scroll, rowCount - visible));
    }

    /** The scroll offset that keeps {@code selected} visible (unchanged if it already is or nothing is selected). */
    static int scrollToShow(int scroll, int selected, int rowCount, int visible) {
        if (selected >= 0) {
            if (selected < scroll) scroll = selected;
            else if (selected >= scroll + visible) scroll = selected - visible + 1;
        }
        return clampScroll(scroll, rowCount, visible);
    }

    /** Whole game days for a duration in ticks, rounded up; 0 for none. */
    static long days(long ticks) {
        return ticks <= 0 ? 0 : (ticks + DAY_TICKS - 1) / DAY_TICKS;
    }
}
