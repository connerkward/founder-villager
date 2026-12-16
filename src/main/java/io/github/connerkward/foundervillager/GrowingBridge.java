package io.github.connerkward.foundervillager;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.Optional;

/**
 * Growing Villages is required (a camp that never grows has no point); it is called by reflection so this mod
 * compiles without its jar.
 */
final class GrowingBridge {
    private GrowingBridge() {}

    private static final String API = "io.github.connerkward.growingvillages.GrowingVillagesApi";

    static boolean present() { return ModList.get().isLoaded("tradewind_growing_villages"); }

    /** Founds the town through Growing Villages and gives it its first delivery. Returns the town id, or null on failure. */
    static String register(ServerLevel level, BlockPos pos, java.util.UUID founder) {
        if (!present()) return null;
        try {
            Class<?> api = Class.forName(API);
            String id = (String) api.getMethod("foundTown", ServerLevel.class, BlockPos.class, String.class, java.util.UUID.class).invoke(null, level, pos, null, founder);
            api.getMethod("deliver", net.minecraft.server.MinecraftServer.class, String.class).invoke(null, level.getServer(), id);
            return id;
        } catch (ReflectiveOperationException | RuntimeException e) {
            FounderVillagerMod.LOG.warn("Growing Villages foundTown failed: {}", e.toString());
            return null;
        }
    }

    /** Tells Growing Villages about settled people and the beds built for them (Growing Villages 0.1.1+). */
    static void addResidents(net.minecraft.server.MinecraftServer server, String townId, int villagers, int guards, int beds) {
        if (!present() || townId == null || townId.isEmpty()) return;
        try {
            Class.forName(API).getMethod("addResidents", net.minecraft.server.MinecraftServer.class, String.class, int.class, int.class, int.class)
                    .invoke(null, server, townId, villagers, guards, beds);
        } catch (ReflectiveOperationException | RuntimeException e) {
            FounderVillagerMod.LOG.warn("Growing Villages addResidents failed: {}", e.toString());
        }
    }

    /** Is a Growing Villages town within {@code radius} blocks? */
    static boolean townNear(ServerLevel level, BlockPos pos, int radius) {
        if (!present()) return false;
        try {
            Method m = Class.forName(API).getMethod("townAt", ServerLevel.class, BlockPos.class, int.class);
            return ((Optional<?>) m.invoke(null, level, pos, radius)).isPresent();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }
}
