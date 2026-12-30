// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.render;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** Shared render-thread observation across views. Wall time advances even when simulation is paused. */
public final class RenderFrameClock {

    private static boolean registered;
    private static long frame;
    private static double seconds = System.nanoTime() / 1_000_000_000D;

    private RenderFrameClock() {}

    /** Call during client initialization on the game thread. */
    public static void register() {
        if (registered) return;
        FMLCommonHandler.instance()
            .bus()
            .register(new RenderFrameClock());
        registered = true;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void begin(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        frame++;
        seconds = System.nanoTime() / 1_000_000_000D;
    }

    public static long id() {
        return frame;
    }

    public static double seconds() {
        return seconds;
    }
}
