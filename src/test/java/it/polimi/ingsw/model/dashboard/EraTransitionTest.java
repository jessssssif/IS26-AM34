package it.polimi.ingsw.model.dashboard;

import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.character.Hunter;
import it.polimi.ingsw.model.enums.*;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regolamento pag.7 — Inizio della Nuova Era:
 * 1. (Solo Era III) Scarta gli Edifici eventualmente presenti nella fila inferiore.
 * 2. Sposta gli Edifici dalla fila superiore → fila inferiore.
 * 3. Piazza gli Edifici dell'Era appena iniziata nella fila superiore.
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

        // Simulate an Era II character appearing in the upper row
        d.getUpperRow().add(new Hunter(Era.II, CardType.CHARACTER, CharacterType.HUNTER, 2, false));

        d.checkAndHandleNewEra();

        // Era I buildings → lower row
        assertTrue(d.getLowerRowTotal().contains(eraIBuilding),
                "Era I buildings must move to the lower building row at Era II start");
        // Era II buildings → upper row
        assertTrue(d.getUpperRowTotal().contains(eraIIBuilding),
                "Era II buildings must appear in the upper building row at Era II start");
    }

    @Test
    void eraIToIIDoesNotTriggerWhenNoNewEraCardAppears() {
        BuildingCard eraIBuilding = building(Era.I);

        Dashboard d = dashboardWithBuildings(
                List.of(eraIBuilding),
                List.of(),
                List.of(),
                Era.I
        );

        // Only Era I cards in upper row
        d.getUpperRow().add(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        d.checkAndHandleNewEra();

        // No transition: Era I building stays in upper
        assertTrue(d.getUpperRowTotal().contains(eraIBuilding));
        assertTrue(d.getLowerRowTotal().isEmpty() ||
                !d.getLowerRowTotal().stream().anyMatch(c -> c instanceof BuildingCard));
    }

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

        d.getUpperRow().add(new Hunter(Era.II, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        d.checkAndHandleNewEra(); // first call → transitions to Era II
        d.checkAndHandleNewEra(); // second call → must NOT re-run

        // Lower should still only have Era I buildings, not duplicated
        long eraIBuildingsInLower = d.getLowerRowTotal().stream()
                .filter(c -> c instanceof BuildingCard && c.getEra() == Era.I)
                .count();
        assertEquals(1, eraIBuildingsInLower, "Era transition must not fire twice for the same era");
    }

    // ── Era II → Era III ──────────────────────────────────────────────────────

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
    }
}