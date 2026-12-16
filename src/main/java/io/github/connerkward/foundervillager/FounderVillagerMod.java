package io.github.connerkward.foundervillager;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/** Recruits: Founder Villager. A Villager Recruits add-on: send a recruit to found a camp. */
@Mod(FounderVillagerMod.MOD_ID)
public final class FounderVillagerMod {
    public static final String MOD_ID = "tradewind_founder_villager";
    public static final Logger LOG = LogUtils.getLogger();
    static final FounderService SERVICE = new FounderService();

    public FounderVillagerMod(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, FounderConfig.SPEC);
        FounderRegistry.register(modBus);
        NeoForge.EVENT_BUS.register(SERVICE);
        NeoForge.EVENT_BUS.register(new FounderCommands());
        LOG.info("Founder Villager loaded");
    }
}
