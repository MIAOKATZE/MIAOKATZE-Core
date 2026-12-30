// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaoui.core;

import java.util.function.Consumer;

import com.cleanroommc.modularui.drawable.BufferBuilder;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.utils.Platform;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Solid UI geometry only. Keep layout, type and sprites on the vanilla grid. A line wider than
 * half a unit covers a pixel centre at 1x and leaves room for a second tone at 2x and above.
 * All segments share the widget's own transform. No framebuffer queries or GL line smoothing.
 */
@SideOnly(Side.CLIENT)
public final class PixelFrame {

    public static final float LINE = .625f;

    private PixelFrame() {}

    /** Only append solid spans inside this batch. Text, textures and other widgets draw separately. */
    public static void pixels(Consumer<BufferBuilder> draw) {
        Platform.setupDrawColor();
        try {
            Platform.startDrawing(Platform.DrawMode.QUADS, Platform.VertexFormat.POS_COLOR, draw);
        } finally {
            Platform.endDrawColor();
        }
    }

    public static void box(BufferBuilder b, float x, float y, float w, float h, int color) {
        if (w > 0 && h > 0) GuiDraw.drawRectRaw(b, x, y, x + w, y + h, color);
    }

    public static void cut(BufferBuilder b, float x, float y, float w, float h, int color) {
        cut(b, x, y, w, h, color, 3);
    }

    /** Mirrored, non-overlapping spans keep translucent surfaces uniform at the corners. */
    public static void cut(BufferBuilder b, float x, float y, float w, float h, int color, int steps) {
        int count = Math.max(0, Math.min(steps, (int) ((Math.min(w, h) - 1) / (2 * LINE))));
        for (int i = 0; i < count; i++) {
            float pad = LINE * (count - i);
            box(b, x + pad, y + LINE * i, w - 2 * pad, LINE, color);
            box(b, x + pad, y + h - LINE * (i + 1), w - 2 * pad, LINE, color);
        }
        box(b, x, y + LINE * count, w, h - 2 * LINE * count, color);
    }

    /** The inner face shares the outer stair steps, offset by one stroke along both axes. */
    public static void plate(BufferBuilder b, float x, float y, float w, float h, int edge, int face, int top,
        int bottom) {
        int corners = w >= 20 && h >= 14 ? 3 : w >= 8 && h >= 8 ? 2 : 0;
        cut(b, x, y, w, h, edge, corners);
        cut(b, x + LINE, y + LINE, w - 2 * LINE, h - 2 * LINE, face, Math.max(0, corners - 1));
        if (w < 6 || h < 6) return;
        float pad = (corners + 1) * LINE;
        box(b, x + pad, y + LINE, w - 2 * pad, LINE, top);
        box(b, x + pad, y + h - 2 * LINE, w - 2 * pad, LINE, bottom);
        box(b, x + LINE, y + pad, LINE, h - 2 * pad, Motion.lerpColor(face, top, .58f));
        box(b, x + w - 2 * LINE, y + pad, LINE, h - 2 * pad, Motion.lerpColor(face, bottom, .58f));
    }

    /** Separate inner and outer halves of a shared slot boundary. Leave every pixel of the item free. */
    public static void well(BufferBuilder b, float x, float y, float w, float h, int face, int dark, int light) {
        box(b, x, y, w, h, face);
        if (w < 3 || h < 3) return;
        box(b, x, y, w, LINE, dark);
        box(b, x, y + LINE, LINE, h - 2 * LINE, dark);
        box(b, x, y + h - LINE, w, LINE, light);
        box(b, x + w - LINE, y + LINE, LINE, h - 2 * LINE, light);
        int shade = Motion.lerpColor(face, dark, .42f);
        box(b, x + LINE, y + LINE, w - 2 * LINE, 1 - LINE, shade);
        box(b, x + LINE, y + 1, 1 - LINE, h - 1 - LINE, shade);
    }
}
