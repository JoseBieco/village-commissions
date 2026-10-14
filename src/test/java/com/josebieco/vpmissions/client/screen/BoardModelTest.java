package com.josebieco.vpmissions.client.screen;

import static org.junit.jupiter.api.Assertions.*;

import com.josebieco.vpmissions.client.screen.BoardModel.HeaderRow;
import com.josebieco.vpmissions.client.screen.BoardModel.OfferRow;
import com.josebieco.vpmissions.client.screen.BoardModel.Row;
import com.josebieco.vpmissions.client.screen.BoardModel.TurnInRow;
import com.josebieco.vpmissions.core.model.*;
import com.josebieco.vpmissions.core.state.AcceptResult;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BoardModelTest {
    private static final Issuer BOARD = new Issuer(IssuerType.BOARD, "minecraft:overworld", 1L, null, null, null);

    private static MissionOffer offer(Rank required) {
        return new MissionOffer(UUID.randomUUID(), "vpmissions:t", new ObjectiveSpec(ObjectiveKind.KILL_ENTITY, "minecraft:zombie", 5),
                Tier.COMMON, new RewardSpec(60, "vpmissions:rewards/x"), 0, required);
    }

    private static MissionInstance mission() {
        return mission("vpmissions:m_" + UUID.randomUUID());
    }

    private static MissionInstance mission(String templateId) {
        return new MissionInstance(UUID.randomUUID(), templateId, new ObjectiveSpec(ObjectiveKind.MINE_BLOCK, "minecraft:stone", 3),
                Tier.COMMON, new RewardSpec(60, "vpmissions:rewards/x"), BOARD, 0L, null);
    }

    @Test void acceptStateMatchesServerRules() {
        MissionOffer novice = offer(Rank.NOVICE);
        assertEquals(AcceptResult.OK, BoardModel.acceptState(novice, List.of(), 0));
        assertEquals(AcceptResult.NO_SLOT, BoardModel.acceptState(novice, List.of(mission(), mission()), 0));
        assertEquals(AcceptResult.OK, BoardModel.acceptState(novice, List.of(mission(), mission()), Rank.APPRENTICE.minPoints()));
        assertEquals(AcceptResult.RANK_TOO_LOW, BoardModel.acceptState(offer(Rank.VETERAN), List.of(), Rank.ADVENTURER.minPoints()));
    }

    @Test void acceptStateMirrorsAlreadyActive() {
        MissionOffer novice = offer(Rank.NOVICE); // template vpmissions:t
        assertEquals(AcceptResult.ALREADY_ACTIVE, BoardModel.acceptState(novice, List.of(mission("vpmissions:t")), 0));
        assertEquals(AcceptResult.OK, BoardModel.acceptState(novice, List.of(mission()), 0));
    }

    @Test void acceptStateDoesNotTouchTheGivenList() {
        List<MissionInstance> active = new ArrayList<>(List.of(mission()));
        BoardModel.acceptState(offer(Rank.NOVICE), active, 0);
        assertEquals(1, active.size());
    }

    @Test void rowsListOffersThenTurnInSectionInPayloadOrder() {
        MissionOffer a = offer(Rank.NOVICE), b = offer(Rank.NOVICE);
        MissionInstance m1 = mission(), m2 = mission(), notHere = mission();
        List<Row> rows = BoardModel.rows(List.of(a, b), List.of(List.of("minecraft:apple"), List.of()),
                List.of(m2.getId(), m1.getId()), List.of(m1, notHere, m2));
        assertEquals(5, rows.size());
        assertEquals(a, ((OfferRow) rows.get(0)).offer());
        assertEquals(List.of("minecraft:apple"), ((OfferRow) rows.get(0)).loot());
        assertEquals(List.of(), ((OfferRow) rows.get(1)).loot());
        assertInstanceOf(HeaderRow.class, rows.get(2));
        assertEquals(m2, ((TurnInRow) rows.get(3)).mission());
        assertEquals(m1, ((TurnInRow) rows.get(4)).mission());
    }

    @Test void noTurnInSectionWhenNothingToTurnIn() {
        MissionInstance unknownToCache = mission();
        List<Row> rows = BoardModel.rows(List.of(offer(Rank.NOVICE)), List.of(), List.of(unknownToCache.getId()), List.of());
        assertEquals(1, rows.size());
        assertEquals(List.of(), ((OfferRow) rows.get(0)).loot(), "missing loot list → empty");
    }

    @Test void reselectKeepsTheSameEntryAfterARefresh() {
        MissionOffer a = offer(Rank.NOVICE), b = offer(Rank.NOVICE), c = offer(Rank.NOVICE);
        List<Row> before = BoardModel.rows(List.of(a, b, c), List.of(), List.of(), List.of());
        List<Row> after = BoardModel.rows(List.of(c, b), List.of(), List.of(), List.of());
        assertEquals(1, BoardModel.reselect(after, BoardModel.key(before.get(1)), 1));
        assertEquals(0, BoardModel.reselect(after, BoardModel.key(before.get(2)), 2));
    }

    @Test void reselectFallsBackToTheNearestSelectableRow() {
        MissionOffer a = offer(Rank.NOVICE), b = offer(Rank.NOVICE);
        MissionInstance m = mission();
        // a was accepted: it left the list; the row at the same index is selected.
        List<Row> after = BoardModel.rows(List.of(b), List.of(), List.of(m.getId()), List.of(m));
        assertEquals(0, BoardModel.reselect(after, a.offerId(), 0));
        // Index 1 is the header: skip to the next selectable row.
        assertEquals(2, BoardModel.reselect(after, UUID.randomUUID(), 1));
        // Past the end: last selectable row.
        assertEquals(2, BoardModel.reselect(after, UUID.randomUUID(), 9));
        assertEquals(-1, BoardModel.reselect(List.of(), a.offerId(), 0));
        assertEquals(0, BoardModel.reselect(after, null, -1), "nothing selected yet → first row");
    }

    @Test void sameIssuerComparesBoardsByPlaceAndVillagersByUuid() {
        UUID v = UUID.randomUUID();
        Issuer villager = new Issuer(IssuerType.VILLAGER, "minecraft:overworld", 5L, v, null, "minecraft:farmer");
        Issuer moved = new Issuer(IssuerType.VILLAGER, "minecraft:overworld", 9L, v, "Bob", "minecraft:farmer");
        assertTrue(BoardModel.sameIssuer(villager, moved));
        assertFalse(BoardModel.sameIssuer(villager, new Issuer(IssuerType.VILLAGER, "minecraft:overworld", 5L, UUID.randomUUID(), null, "minecraft:farmer")));
        assertTrue(BoardModel.sameIssuer(BOARD, new Issuer(IssuerType.BOARD, "minecraft:overworld", 1L, null, null, null)));
        assertFalse(BoardModel.sameIssuer(BOARD, new Issuer(IssuerType.BOARD, "minecraft:the_nether", 1L, null, null, null)));
        assertFalse(BoardModel.sameIssuer(BOARD, new Issuer(IssuerType.BOARD, "minecraft:overworld", 2L, null, null, null)));
        assertFalse(BoardModel.sameIssuer(BOARD, villager));
    }

    @Test void clampScroll() {
        assertEquals(0, BoardModel.clampScroll(3, 5, 7));
        assertEquals(3, BoardModel.clampScroll(5, 10, 7));
        assertEquals(0, BoardModel.clampScroll(-2, 10, 7));
        assertEquals(2, BoardModel.clampScroll(2, 10, 7));
    }

    @Test void scrollToShowKeepsTheSelectionVisible() {
        assertEquals(0, BoardModel.scrollToShow(0, 3, 10, 7));
        assertEquals(2, BoardModel.scrollToShow(0, 8, 10, 7));
        assertEquals(1, BoardModel.scrollToShow(3, 1, 10, 7));
        assertEquals(3, BoardModel.scrollToShow(3, -1, 10, 7));
    }

    @Test void deadlineDays() {
        assertEquals(0, BoardModel.days(0));
        assertEquals(2, BoardModel.days(48000));
        assertEquals(1, BoardModel.days(100), "partial day rounds up");
    }
}
