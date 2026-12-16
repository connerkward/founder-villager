package io.github.connerkward.foundervillager;

import io.github.connerkward.foundervillager.FoundingRules.Progress;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FoundingRulesTest {
    @Test
    void walkingThenArrivedThenTimedOut() {
        assertEquals(Progress.WALKING, FoundingRules.progress(30, 40, 100, 5, 6000));
        assertEquals(Progress.ARRIVED, FoundingRules.progress(3, 4, 100, 5, 6000));
        assertEquals(Progress.ARRIVED, FoundingRules.progress(3, 4, 99999, 5, 6000), "arriving wins over the clock");
        assertEquals(Progress.TIMED_OUT, FoundingRules.progress(30, 40, 6000, 5, 6000));
    }

    @Test
    void campsKeepTheirSpacing() {
        List<int[]> known = List.of(new int[] {0, 0}, new int[] {500, 500});
        assertFalse(FoundingRules.farEnough(30, 40, known, 64));
        assertTrue(FoundingRules.farEnough(64, 0, known, 64));
        assertTrue(FoundingRules.farEnough(10, 10, List.of(), 64));
    }

    @Test
    void siteProblemsInOrder() {
        assertNull(FoundingRules.siteProblem(false, false, 4, true));
        assertTrue(FoundingRules.siteProblem(true, false, 4, true).contains("water"));
        assertTrue(FoundingRules.siteProblem(false, true, 4, true).contains("room"));
        assertTrue(FoundingRules.siteProblem(false, false, 2, true).contains("room"));
        assertTrue(FoundingRules.siteProblem(false, false, 4, false).contains("close"));
    }

    @Test
    void campNameDefaultsAndKeepsAnvilNames() {
        assertEquals("Founder's Camp", FoundingRules.campName(null));
        assertEquals("Founder's Camp", FoundingRules.campName("  "));
        assertEquals("Founder's Camp", FoundingRules.campName("Founder's Charter"));
        assertEquals("Stonebrook", FoundingRules.campName(" Stonebrook "));
    }

    @Test
    void unarmedSettlersBecomeVillagersAndArmedOnesGuard() {
        assertEquals(FoundingRules.Role.VILLAGER, FoundingRules.settlerRole(false));
        assertEquals(FoundingRules.Role.GUARD, FoundingRules.settlerRole(true));
    }

    @Test
    void signOnRespectsOwnershipCapAndDuplicates() {
        assertNull(FoundingRules.signOnProblem(0, 4, true, false, false, false));
        assertNull(FoundingRules.signOnProblem(3, 4, true, false, false, false));
        assertTrue(FoundingRules.signOnProblem(4, 4, true, false, false, false).contains("4 settlers"), "cap");
        assertNotNull(FoundingRules.signOnProblem(0, 4, false, false, false, false), "not yours");
        assertNotNull(FoundingRules.signOnProblem(0, 4, true, true, false, false), "the founder cannot be a settler");
        assertNotNull(FoundingRules.signOnProblem(1, 4, true, false, true, false), "already signed");
        assertNotNull(FoundingRules.signOnProblem(0, 4, true, false, false, true), "busy");
        assertNotNull(FoundingRules.signOnProblem(0, 0, true, false, false, false), "cap 0 means no settlers");
    }

    @Test
    void campBedsCoverFounderAndVillagerSettlers() {
        assertEquals(1, FoundingRules.bedsFor(0));
        assertEquals(3, FoundingRules.bedsFor(2));
        assertEquals(1, FoundingRules.bedsFor(-5));
    }
}
