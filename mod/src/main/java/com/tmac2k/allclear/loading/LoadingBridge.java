package com.tmac2k.allclear.loading;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLConstructModEvent;
import org.slf4j.Logger;

/**
 * The loading-screen bridge (loading-screen/README.md), client only; does nothing without FancyMenu.
 * Until 0.0.149 this was its own small mod, allclear_loading; it now ships inside All Clear.
 *
 * <p>Registers two FancyMenu placeholders used by the ALL CLEAR loading screen layout
 * ({@code pack/config/fancymenu/customization/allclear_loading_screen.txt}). If anything here fails,
 * the loading screen keeps working: the messages line stays empty and "signal confirmed" is not shown.
 * Startup is never stopped.
 */
public final class LoadingBridge {
    static final Logger LOGGER = LogUtils.getLogger();

    private LoadingBridge() {}

    public static void register(IEventBus modBus) {
        if (!ModList.get().isLoaded("fancymenu")) {
            LOGGER.info("[All Clear] FancyMenu is not installed; no loading-screen placeholders.");
            return;
        }
        // FancyMenu's placeholder registry is not thread-safe and mods are constructed in parallel,
        // so register on the main thread once every mod has been constructed (still before the
        // Minecraft loading screen opens).
        modBus.addListener(FMLConstructModEvent.class, event -> event.enqueueWork(() -> {
            try {
                LoadingPlaceholders.register();
                LOGGER.info("[All Clear] Registered loading-screen placeholders.");
            } catch (Throwable t) {
                LOGGER.error("[All Clear] Could not register loading-screen placeholders. "
                        + "The loading screen still works, without live loading messages.", t);
            }
        }));
    }
}
