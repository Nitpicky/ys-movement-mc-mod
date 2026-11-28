package com.nitpicky.swiftstride;

import com.mojang.logging.LogUtils;
import com.nitpicky.swiftstride.network.ModNetwork;
import com.nitpicky.swiftstride.server.ComboServer;
import com.nitpicky.swiftstride.server.DodgeServer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Common entry point. Registers the synced gameplay config, the network payloads
 * and the server-side dodge / perfect-dodge logic.
 */
@Mod(SwiftStride.MODID)
public class SwiftStride {
    public static final String MODID = "swiftstride";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SwiftStride(IEventBus modEventBus, ModContainer modContainer) {
        // SERVER configs are synced to clients on login, so both sides read the same tuning.
        modContainer.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        modEventBus.addListener(ModNetwork::register);
        com.nitpicky.swiftstride.item.ModItems.register(modEventBus);
        DodgeServer.register(NeoForge.EVENT_BUS);
        ComboServer.register(NeoForge.EVENT_BUS);
        com.nitpicky.swiftstride.server.SpearServer.register(NeoForge.EVENT_BUS);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
