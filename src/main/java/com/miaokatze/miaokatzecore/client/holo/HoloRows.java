// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.holo;

import java.time.Instant;
import java.time.ZoneId;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.util.StatCollector;

import org.lwjgl.opengl.GL11;

import com.miaokatze.miaokatzecore.holo.HoloPanel;
import com.miaokatze.miaokatzecore.holo.HoloView;

/** Measured text for one immutable server snapshot. Holds no reference to the snapshot or world. */
final class HoloRows {

    private static final int WHITE = 0xFFFFFF, GOLD = 0xFFDF78, CYAN = 0x95F6EF;
    private static final int PLATE = 0x820B121B;
    private static final int BAR = 116;
    private final Line[] lines;
    private Line dynamic, yes, no, hint;
    private int edge, fill;
    private long displayed = Long.MIN_VALUE;

    HoloRows(HoloView view, FontRenderer font) {
        lines = new Line[view.lines.size()];
        for (int i = 0; i < lines.length; i++) {
            lines[i] = new Line(font, view.lines.get(i));
        }
        if (view.actionHint != null) {
            yes = new Line(font, view.yes);
            no = new Line(font, view.no);
            hint = new Line(font, view.actionHint);
            edge = HoloPanel.ACTION_EDGE;
        } else if ("vote".equals(view.kind)) {
            yes = new Line(font, view.yes + "  " + view.value);
            no = new Line(font, view.no + "  " + view.max);
            hint = new Line(font, StatCollector.translateToLocal("miaokatzecore.holo.vote_hint"));
            edge = Math.min(HoloLayout.EDGE, Math.max(37, Math.max(yes.width, no.width) + HoloLayout.GAP + 10));
        } else if ("progress".equals(view.kind)) {
            fill = HoloLayout.progress(view.value, view.max, BAR);
            dynamic = new Line(font, view.value + " / " + view.max);
        }
    }

    int voteEdge() {
        return edge;
    }

    int height(HoloView view) {
        int extra = view.actionHint == null ? 0 : 2;
        switch (view.kind) {
            case "vote":
            case "progress":
                extra = 2;
                break;
            case "clock":
            case "gameclock":
            case "timer":
            case "countdown":
                extra = 1;
                break;
        }
        return (view.lines.size() + extra) * HoloLayout.STEP;
    }

    void draw(HoloView view, FontRenderer font, long now, long ticks, int hover) {
        int row = 0;
        if (yes != null) {
            option(font, yes, -edge, -HoloLayout.GAP, 0x9FF590, hover < 0);
            option(font, no, HoloLayout.GAP, edge, 0xFFAC99, hover > 0);
            hint.center(font, 1, CYAN);
            row = 2;
        } else if ("progress".equals(view.kind)) {
            Gui.drawRect(-BAR / 2 - 1, -4, BAR / 2 + 1, 4, PLATE);
            if (fill > 0) Gui.drawRect(-BAR / 2, -3, -BAR / 2 + fill, 3, 0xFF7AE8BD);
            dynamic.center(font, 1, CYAN);
            row = 2;
        } else {
            updateTime(view, font, now, ticks);
            if (dynamic != null) dynamic.center(font, row++, CYAN);
        }
        for (int i = lines.length - 1; i >= 0; i--) {
            lines[i].center(font, row++, i == 0 ? GOLD : WHITE);
        }
    }

    private void updateTime(HoloView view, FontRenderer font, long now, long ticks) {
        long time;
        switch (view.kind) {
            case "clock":
                time = now / 1000;
                break;
            case "gameclock":
                time = HoloLayout.minuteOfDay(ticks) * 60;
                break;
            case "countdown":
                time = HoloLayout.secondsLeft(view.value, now);
                break;
            case "timer":
                time = Math.max(0, now - view.value) / 1000;
                break;
            default:
                return;
        }
        if (displayed == time) return;
        displayed = time;
        if ("clock".equals(view.kind)) {
            time = Instant.ofEpochSecond(time)
                .atZone(ZoneId.systemDefault())
                .toLocalTime()
                .toSecondOfDay();
        }
        dynamic = new Line(font, HoloLayout.time(time, !"gameclock".equals(view.kind)));
    }

    private static void option(FontRenderer font, Line line, int left, int right, int color, boolean hovered) {
        Gui.drawRect(left, -6, right, 6, hovered ? 0xDB27504F : PLATE);
        if (hovered) Gui.drawRect(left, 5, right, 6, 0xFF000000 | color);
        line.draw(font, (left + right) / 2, 0, right - left - 6, color);
    }

    static final class Line {

        private final String text;
        private final int width;

        Line(FontRenderer font, String text) {
            this.text = text;
            width = font.getStringWidth(text);
        }

        void center(FontRenderer font, int row, int color) {
            if (width == 0) return;
            int y = -row * HoloLayout.STEP;
            int half = Math.min(HoloLayout.EDGE, (width + 1) / 2 + 3);
            Gui.drawRect(-half, y - 6, half, y + 5, PLATE);
            draw(font, 0, y, 2 * half - 6, color);
        }

        void draw(FontRenderer font, int x, int y, int maxWidth, int color) {
            // Vanilla's rectangle helper turns blending off after each draw.
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glColor4f(1, 1, 1, 1);
            if (width <= maxWidth) {
                font.drawStringWithShadow(text, x - width / 2, y - font.FONT_HEIGHT / 2, color);
                return;
            }
            GL11.glPushMatrix();
            try {
                GL11.glTranslated(x, y, 0);
                double scale = maxWidth / (double) width;
                GL11.glScaled(scale, scale, 1);
                font.drawStringWithShadow(text, -width / 2, -font.FONT_HEIGHT / 2, color);
            } finally {
                GL11.glPopMatrix();
            }
        }
    }
}
