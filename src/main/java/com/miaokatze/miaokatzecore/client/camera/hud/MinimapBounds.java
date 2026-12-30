// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.hud;

import java.lang.reflect.Method;

import net.minecraft.client.Minecraft;

import com.miaokatze.miaokatzecore.api.camera.ViewportCoordinates;

/** Client-thread adapter for JourneyMap's optional public HUD API. Keep one instance per overlay. */
public final class MinimapBounds {

    private static final long INTERVAL_NANOS = 500_000_000L;
    private final Method enabled, bounds;
    private int width, height, displayWidth, displayHeight;
    private long lastSample;
    private ViewportCoordinates cached;

    public MinimapBounds() {
        Method active = null, area = null;
        try {
            Class<?> hud = Class
                .forName("journeymap.api.minimap.MiniMapHud", false, MinimapBounds.class.getClassLoader());
            active = hud.getMethod("isEnabled");
            area = hud.getMethod("getBounds");
        } catch (ReflectiveOperationException | LinkageError | SecurityException unavailable) {
            // Older packs and clients without JourneyMap have no reserved area.
        }
        enabled = active;
        bounds = area;
    }

    /** Returns the minimap including labels in top-left GUI coordinates, or null when unavailable. */
    public ViewportCoordinates sample(int guiWidth, int guiHeight) {
        if (bounds == null || guiWidth <= 0 || guiHeight <= 0) return null;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.displayWidth <= 0 || mc.displayHeight <= 0) return null;
        long now = System.nanoTime();
        if (width == guiWidth && height == guiHeight
            && displayWidth == mc.displayWidth
            && displayHeight == mc.displayHeight
            && now - lastSample < INTERVAL_NANOS) return cached;
        width = guiWidth;
        height = guiHeight;
        displayWidth = mc.displayWidth;
        displayHeight = mc.displayHeight;
        lastSample = now;
        try {
            cached = Boolean.TRUE.equals(enabled.invoke(null)) ? scaled((int[]) bounds.invoke(null)) : null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unavailable) {
            // A temporarily unavailable HUD must not retain stale bounds or break the camera.
            cached = null;
        }
        return cached;
    }

    private ViewportCoordinates scaled(int[] edges) {
        if (edges == null || edges.length != 4 || edges[2] <= edges[0] || edges[3] <= edges[1]) return null;
        // The API gives physical edges, including compass and label margins. Round outwards.
        double sx = (double) width / displayWidth, sy = (double) height / displayHeight;
        double x = Math.max(0, Math.floor(edges[0] * sx));
        double y = Math.max(0, Math.floor(edges[1] * sy));
        double right = Math.min(width, Math.ceil(edges[2] * sx));
        double bottom = Math.min(height, Math.ceil(edges[3] * sy));
        if (right <= x || bottom <= y) return null;
        if (cached != null && cached.x() == x
            && cached.y() == y
            && cached.width() == right - x
            && cached.height() == bottom - y) return cached;
        return new ViewportCoordinates(x, y, right - x, bottom - y);
    }
}
