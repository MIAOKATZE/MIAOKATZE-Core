// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaoui.template;

import static com.miaokatze.miaoui.core.PixelFrame.*;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.miaokatze.miaoui.core.Motion;
import com.miaokatze.miaoui.skin.UiSkin;

import codegt.mui2.v7.modules.V7ModuleSkinAssets;
import codegt.mui2.v7.modules.V7ModuleSkinAssets.Tokens;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Slim pixel panels for large, illustrated screens. Resolve once at construction and once per skin
 * change. No screen, content, inventory policy or callback is retained by the style.
 */
@SideOnly(Side.CLIENT)
public final class MiaoPageStyle {

    public enum Tone {
        NORMAL,
        PRIMARY,
        DANGER
    }

    public final boolean light;
    public final int ink, muted, disabled, accent, positive, negative;
    public final int panel, well, raised, hover, selected, recorded;
    public final int border, line, recess, gleam, shade, track;
    private final int primary, primaryHot, danger, dangerHot;

    public MiaoPageStyle(UiSkin.Context skin) {
        Tokens t = V7ModuleSkinAssets.tokens(skin);
        light = t.light;
        ink = t.textPrimary;
        muted = t.textMuted;
        disabled = t.textDisabled;
        accent = t.accent;
        positive = t.statusOnline;
        negative = t.statusError;
        panel = Motion.lerpColor(t.surfaceBg, light ? t.bevelLight : t.insetBg, light ? .42f : .31f);
        well = Motion.lerpColor(panel, t.insetBg, .60f);
        raised = Motion.lerpColor(panel, light ? t.insetBg : t.bevelLight, light ? .38f : .21f);
        hover = Motion.lerpColor(raised, light ? t.accentBright : t.bevelLight, light ? .26f : .21f);
        selected = Motion.lerpColor(panel, light ? t.accentBright : accent, light ? .51f : .23f);
        recorded = Motion.lerpColor(panel, positive, light ? .12f : .17f);
        border = Motion.lerpColor(panel, light ? t.bevelDark : t.bevelLight, .76f);
        line = t.divider;
        recess = Motion.lerpColor(t.insetBg, t.outline, light ? .28f : .59f);
        shade = Motion.withAlpha(t.outline, .37f);
        gleam = light ? t.bevelLight : Motion.lerpColor(t.bevelLight, ink, .34f);
        track = Motion.lerpColor(panel, light ? t.bevelDark : t.bevelLight, light ? .33f : .27f);
        primary = light ? t.accentBright : accent;
        primaryHot = Motion.lerpColor(primary, 0xFFFFF3CE, .38f);
        danger = light ? Motion.lerpColor(negative, 0xFFF6B7A2, .84f) : negative;
        dangerHot = Motion.lerpColor(danger, 0xFFFFF2D2, .38f);
    }

    public void sheet(int x, int y, int w, int h) {
        pixels(b -> {
            cut(b, x - LINE, y + 1, w + 2 * LINE, h + 1, shade, 5);
            cut(b, x, y, w, h, border, 5);
            cut(b, x + LINE, y + LINE, w - 2 * LINE, h - 2 * LINE, panel, 4);
            if (w < 40 || h < 24) return;
            box(b, x + 4, y + LINE, w - 8, LINE, gleam);
            box(b, x + 4, y + h - 2 * LINE, w - 8, LINE, Motion.lerpColor(panel, border, .34f));
            for (int i = 0; i < 2; i++) {
                int edge = i == 0 ? x : x + w;
                box(b, i == 0 ? edge + 5 * LINE : edge - 5 * LINE - 14, y, 14, LINE, accent);
                box(b, i == 0 ? edge + 19 : edge - 21, y, 2, LINE, accent);
                for (int n = 1; n < 5; n++) {
                    box(b, edge + (i == 0 ? 5 - n : n - 7) * LINE, y + n * LINE, 2 * LINE, LINE, accent);
                }
                box(b, i == 0 ? edge : edge - LINE, y + 5 * LINE, LINE, 7, accent);
            }
        });
        if (w >= 40 && h >= 24) {
            GuiDraw.drawVerticalGradientRect(
                x + 3,
                y + 2,
                w - 6,
                Math.min(38, h - 4),
                Motion.withAlpha(gleam, light ? .44f : .11f),
                gleam & 0xFFFFFF);
        }
    }

    public void rule(int x, int y, int w) {
        GuiDraw.drawRect(x, y, w, LINE, line);
    }

    /** Draws a key face and returns the ink for the caller's native label. */
    public int button(int x, int y, int w, int h, Tone tone, boolean enabled, boolean hot) {
        int fill = !enabled ? well
            : tone == Tone.NORMAL ? (hot ? hover : raised)
                : tone == Tone.PRIMARY ? (hot ? primaryHot : primary) : (hot ? dangerHot : danger);
        int edge = !enabled ? track
            : hot ? (light ? accent : ink)
                : tone == Tone.NORMAL ? border : Motion.lerpColor(fill, light ? muted : ink, .52f);
        pixels(b -> {
            cut(b, x, y + 1, w, h - 1, shade);
            plate(
                b,
                x,
                y,
                w,
                h - 1,
                edge,
                fill,
                Motion.lerpColor(fill, gleam, enabled ? .55f : .2f),
                Motion.lerpColor(fill, recess, enabled ? .27f : .12f));
        });
        return !enabled ? disabled : tone == Tone.NORMAL ? ink : 0xFF271C20;
    }

    public void meter(int x, int y, int w, int value, int max, int color) {
        if (w < 3 || max <= 0) return;
        int length = (int) ((long) (w - 2) * Math.max(0, Math.min(max, value)) / max);
        pixels(b -> {
            well(b, x, y, w, 5, track, recess, Motion.lerpColor(track, gleam, .44f));
            box(b, x + 1, y + 1, length, 3, color);
            box(b, x + 1, y + 1, length, LINE, 0x62FFF4DD);
            box(b, x + 1, y + 4 - LINE, length, LINE, 0x36323155);
        });
    }
}
