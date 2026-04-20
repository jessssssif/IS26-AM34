package it.polimi.ingsw.game.model.dashboard;

import it.polimi.ingsw.game.controller.listener.DashBoardListener;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;
import org.mockito.verification.VerificationMode;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Rulebook p.7 — Start of a New Era:
 * 1. (Era III only) Discard any Buildings currently in the bottom row.
 * 2. Move the Buildings from the top row → to the bottom row.
 * 3. Place the Buildings of the newly started Era in the top row.
 */
class EraTransitionTest {

    // ── Helpers ──────────────────────────────────────────────────────────────

    private BuildingCard building(Era era) {
        return new BuildingCard(era, CardType.BUILDING, BuildingName.HUNT_BOOST, 3);
    }

    private Dashboard dashboardWithBuildings(
            List<BuildingCard> upperBuildings,
            List<BuildingCard> lowerBuildings,
            List<BuildingCard> buildingDeque,
            Era lastKnownEra) {
        return new Dashboard(
                new ArrayList<>(), new ArrayList<>(),
                new OfferTrace(List.of()),
                new ArrayList<>(),
                new ArrayList<>(),
                new ArrayList<>(buildingDeque),
                null,
                new ArrayList<>(upperBuildings),
                new ArrayList<>(lowerBuildings),
                lastKnownEra
        );
    }

    // ── Era I → Era II ────────────────────────────────────────────────────────

    /**
     * Tests that when an Era II card appears, the Dashboard correctly:
     * - Moves Era I buildings from upper to lower row
     * - Places Era II buildings in the upper row
     */

    @Test
    void eraIToIIMovesUpperBuildingsToLowerAndPlacesEraIIBuildings() {
        BuildingCard eraIBuilding  = building(Era.I);
        BuildingCard eraIIBuilding = building(Era.II);

        // Start: Era I building in upper, Era II building queued in deque
        Dashboard d = dashboardWithBuildings(
                List.of(eraIBuilding),
                List.of(),
                List.of(eraIIBuilding),
                Era.I
        );

        DashBoardListener listener = mock(DashBoardListener.class);
        d.setListener(listener);

        // Simulate an Era II character appearing in the upper row
        d.getUpperRow().add(new Hunter(Era.II, CardType.CHARACTER, CharacterType.HUNTER, 2, false));

        d.checkAndHandleNewEra();

        // Era I buildings → lower row
        assertTrue(d.getLowerRowTotal().contains(eraIBuilding),
                "Era I buildings must move to the lower building row at Era II start");
        // Era II buildings → upper row
        assertTrue(d.getUpperRowTotal().contains(eraIIBuilding),
                "Era II buildings must appear in the upper building row at Era II start");

        verify(listener).onNewEraStarted(eq(Era.II), anyList());
    }

    /**
     * Ensures that no era transition occurs if no new Era card is present in the upper row.
     */
    @Test
    void eraIToIIDoesNotTriggerWhenNoNewEraCardAppears() {
        BuildingCard eraIBuilding = building(Era.I);

        Dashboard d = dashboardWithBuildings(
                List.of(eraIBuilding),
                List.of(),
                List.of(),
                Era.I
        );

        DashBoardListener listener = mock(DashBoardListener.class);
        d.setListener(listener);

        // Only Era I cards in upper row
        d.getUpperRow().add(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        d.checkAndHandleNewEra();

        // No transition: Era I building stays in upper
        assertTrue(d.getUpperRowTotal().contains(eraIBuilding));
        assertTrue(d.getLowerRowTotal().isEmpty() ||
                d.getLowerRowTotal().stream().noneMatch(c -> c instanceof BuildingCard));

        verify(listener, never()).onNewEraStarted(any(), anyList()); // not call
    }



    /**
     * Checks that an era transition does not fire twice for the same Era.
     */

    @Test
    void eraTransitionDoesNotFireTwiceForSameEra() {
        BuildingCard eraIBuilding  = building(Era.I);
        BuildingCard eraIIBuilding = building(Era.II);

        Dashboard d = dashboardWithBuildings(
                List.of(eraIBuilding),
                List.of(),
                List.of(eraIIBuilding),
                Era.I
        );


        DashBoardListener listener = mock(DashBoardListener.class);
        d.setListener(listener);

        d.getUpperRow().add(new Hunter(Era.II, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        d.checkAndHandleNewEra(); // first call → transitions to Era II
        d.checkAndHandleNewEra(); // second call → must NOT re-run

        // Lower should still only have Era I buildings, not duplicated
        long eraIBuildingsInLower = d.getLowerRowTotal().stream()
                .filter(c -> c instanceof BuildingCard && c.getEra() == Era.I)
                .count();
        assertEquals(1, eraIBuildingsInLower, "Era transition must not fire twice for the same era");

        verify(listener, times(1)).onNewEraStarted(eq(Era.II), anyList());
    }

    // ── Era II → Era III ──────────────────────────────────────────────────────


    /**
     * Tests that at the start of Era III:
     * - Previous lower-row buildings (unsold Era I) are discarded
     * - Upper-row Era II buildings are moved to the lower row
     * - Era III buildings from the deque are placed in the upper row
     */

    @Test
    void eraIIToIIIDiscardsPreviousLowerBuildingsAndPromodesEraIIThenPlacesEraIII() {
        BuildingCard eraIBuilding   = building(Era.I);  // Era I building left in lower (unsold)
        BuildingCard eraIIBuilding  = building(Era.II); // Era II building currently in upper
        BuildingCard eraIIIBuilding = building(Era.III);

        // State at Era II end: Era I in lower (unsold), Era II in upper, Era III queued
        Dashboard d = dashboardWithBuildings(
                List.of(eraIIBuilding),  // upper
                List.of(eraIBuilding),   // lower (unsold Era I)
                List.of(eraIIIBuilding), // deque
                Era.II
        );

        DashBoardListener listener = mock(DashBoardListener.class);
        d.setListener(listener);

        d.getUpperRow().add(new Hunter(Era.III, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        d.checkAndHandleNewEra();

        // Regolamento: "Scartate le carte Edificio eventualmente presenti nella fila inferiore"
        // → Era I building in lower is discarded at Era III start
        assertFalse(d.getLowerRowTotal().contains(eraIBuilding),
                "Unsold Era I buildings in lower row must be discarded at Era III start");

        // Era II building from upper → lower
        assertTrue(d.getLowerRowTotal().contains(eraIIBuilding),
                "Era II buildings must move to lower row at Era III start");

        // Era III buildings → upper
        assertTrue(d.getUpperRowTotal().contains(eraIIIBuilding),
                "Era III buildings must appear in upper row at Era III start");

        verify(listener).onNewEraStarted(eq(Era.III), anyList());
    }
}