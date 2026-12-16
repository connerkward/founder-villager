package io.github.connerkward.foundervillager;

import java.util.List;

/** Pure rules of founding a camp. No Minecraft types; see {@code FoundingRulesTest}. */
public final class FoundingRules {
    private FoundingRules() {}

    public enum Progress { WALKING, ARRIVED, TIMED_OUT }

    /** Where an order stands: arrived once within {@code arriveRadius} blocks (horizontal), timed out after {@code timeoutTicks}. */
    public static Progress progress(double dx, double dz, long elapsedTicks, double arriveRadius, long timeoutTicks) {
        if (dx * dx + dz * dz <= arriveRadius * arriveRadius) return Progress.ARRIVED;
        if (elapsedTicks >= timeoutTicks) return Progress.TIMED_OUT;
        return Progress.WALKING;
    }

    /** Is the site at least {@code minSpacing} blocks (horizontal) from every known camp or town, given as {x, z}? */
    public static boolean farEnough(int x, int z, List<int[]> known, int minSpacing) {
        long m2 = (long) minSpacing * minSpacing;
        for (int[] k : known) {
            long dx = k[0] - x, dz = k[1] - z;
            if (dx * dx + dz * dz < m2) return false;
        }
        return true;
    }

    /** Why a site cannot be marked, or null when it can. Heights are the blocks above the ground at the site. */
    public static String siteProblem(boolean liquidBelow, boolean solidAbove, int clearHeight, boolean farEnough) {
        if (liquidBelow) return "That is water. Pick dry ground.";
        if (solidAbove || clearHeight < 3) return "There is no room to camp here.";
        if (!farEnough) return "That is too close to another camp or village.";
        return null;
    }

    /** Camp name from the charter's own name, with a default. */
    public static String campName(String charterName) {
        if (charterName == null) return "Founder's Camp";
        String t = charterName.trim();
        return t.isEmpty() || t.equalsIgnoreCase("Founder's Charter") ? "Founder's Camp" : t;
    }

    /** What a settler becomes at the new camp: unarmed recruits turn into villagers, armed ones stay recruits and guard. */
    public enum Role { VILLAGER, GUARD }

    public static Role settlerRole(boolean armed) { return armed ? Role.GUARD : Role.VILLAGER; }

    /** Why a recruit cannot sign on as a settler, or null when it can. */
    public static String signOnProblem(int signed, int cap, boolean owned, boolean isFounder, boolean alreadySigned, boolean busy) {
        if (!owned) return "That recruit does not serve you.";
        if (isFounder) return "That recruit is the founder.";
        if (alreadySigned) return "That recruit is already signed on.";
        if (busy) return "That recruit is already on a mission.";
        if (signed >= cap) return "The charter has its " + cap + " settlers already.";
        return null;
    }

    /** Beds a new camp needs: one for the founder and one per settler who becomes a villager. */
    public static int bedsFor(int villagerSettlers) { return 1 + Math.max(0, villagerSettlers); }
}
