package io.github.connerkward.foundervillager;

import net.neoforged.neoforge.common.ModConfigSpec;

/** {@code config/tradewind_founder_villager-common.toml}. */
public final class FounderConfig {
    private FounderConfig() {}

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue MIN_SPACING;
    public static final ModConfigSpec.IntValue TIMEOUT_SECONDS;
    public static final ModConfigSpec.BooleanValue OWNER_ONLY;

    public static final ModConfigSpec.IntValue MAX_SETTLERS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        MIN_SPACING = b.comment("Blocks a new camp keeps from any other camp (and, with Growing Villages, from any village it knows).")
                .defineInRange("minSpacing", 96, 16, 2000);
        TIMEOUT_SECONDS = b.comment("Seconds a founder walks before giving up (they stay where they stopped).")
                .defineInRange("timeoutSeconds", 600, 30, 7200);
        OWNER_ONLY = b.comment("Only a recruit's owner may send it to found a camp.").define("ownerOnly", true);
        MAX_SETTLERS = b.comment("How many recruits one charter can sign on as settlers.").defineInRange("maxSettlers", 4, 0, 16);
        SPEC = b.build();
    }

    public static int maxSettlers() { try { return MAX_SETTLERS.get(); } catch (IllegalStateException e) { return 4; } }
    public static int minSpacing() { try { return MIN_SPACING.get(); } catch (IllegalStateException e) { return 96; } }
    public static int timeoutSeconds() { try { return TIMEOUT_SECONDS.get(); } catch (IllegalStateException e) { return 600; } }
    public static boolean ownerOnly() { try { return OWNER_ONLY.get(); } catch (IllegalStateException e) { return true; } }
}
