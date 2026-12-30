// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaoui.widget;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.text.TextRenderer;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetTheme;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.Motion;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.core.UiClock;
import com.miaokatze.miaoui.fx.UiShaders;
import com.miaokatze.miaoui.skin.UiSkin;

import codegt.mui2.v7.modules.V7ModuleSkinAssets;
import codegt.mui2.v7.modules.V7ModuleSkinAssets.Tokens;
import codegt.mui2.v7.modules.V8ControlSurfaces;

/**
 * V4 Display & container widgets with dramatic per-skin craft differentiation:
 * - MiaoSlot (18x18 MC beveled slot)
 * - MiaoProgressBar (7 distinct styles including SKIN_NATIVE which transforms completely per skin!)
 * - MiaoCard (skin-specific header chrome: golden ribbon / hazard stripes / dog-ear paper / brass reticle / rune line)
 * - MiaoCalloutBanner, MiaoBadge, MiaoDivider, MiaoNumberRoll, MiaoCollapsibleSection, MiaoToastStack, MiaoLedStrip.
 */
public final class MiaoDisplay {

    private MiaoDisplay() {}

    public enum StatusTone {
        ONLINE,
        WARN,
        ERROR,
        INFO,
        ACCENT
    }

    /** 7 distinct visual representations for progress bars. */
    public enum ProgressStyle {
        SKIN_NATIVE,
        FLOW_SHADER,
        STEPPED_CELLS,
        DUAL_SPLIT,
        BUBBLE_WAVE,
        THERMAL_SEGMENT,
        ARROW_RECIPE
    }

    /** Authentic 18x18 Minecraft beveled item/module slot with pixel hover highlight and glowing selection border. */
    public static final class MiaoSlot extends Widget<MiaoSlot> implements Interactable {

        private final UiSkin.Context skinCtx;
        private final String icon;
        private final Supplier<String> stackBadge;
        private final BooleanSupplier selected;
        private final Runnable onClick;

        public MiaoSlot(UiSkin.Context skinCtx, String icon, Supplier<String> stackBadge, BooleanSupplier selected,
            Runnable onClick) {
            this.skinCtx = skinCtx;
            this.icon = icon;
            this.stackBadge = stackBadge;
            this.selected = selected == null ? () -> false : selected;
            this.onClick = onClick;
            size(18, 18);
        }

        @Override
        public Result onMousePressed(int mouseButton) {
            if (mouseButton != 0) return Result.IGNORE;
            if (onClick != null) {
                onClick.run();
                return Result.SUCCESS;
            }
            return Result.IGNORE;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            WidgetTheme theme = widgetThemeEntry.getTheme();
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            boolean sel = selected.getAsBoolean();
            boolean hov = isHovering();

            skin.surfaces()
                .inset()
                .draw(context, 0, 0, w, h, theme);
            if (icon != null && !icon.isEmpty()) {
                int iconSize = Math.min(12, Math.max(8, Math.min(w, h) - 6));
                int ix = (w - iconSize) / 2;
                int iy = (h - iconSize) / 2;
                MiaoDraw.drawTintedIcon(
                    skin,
                    context,
                    icon,
                    ix,
                    iy,
                    iconSize,
                    sel ? pal.iconTintAccent() : pal.iconTint(),
                    theme);
            }
            if (hov) {
                GuiDraw.drawRect(2, 2, Math.max(1, w - 4), Math.max(1, h - 4), 0x48FFFFFF);
            }
            if (sel) {
                UiShaders.drawGlowBorder(0, 0, w, h, 1.0f, 0.92f, skin);
            }
            if (stackBadge != null) {
                String count = stackBadge.get();
                if (count != null && !count.isEmpty()) {
                    UiBehaviors.drawOutlinedSingleLine(
                        count,
                        2,
                        h - 9,
                        w - 3,
                        8,
                        0xFFFFFFFF,
                        0xD8140E0A,
                        Alignment.CenterRight);
                }
            }
        }
    }

    /** Multi-style animated progress bar with SKIN_NATIVE mode transforming completely across the 5 skins. */
    public static final class MiaoProgressBar extends Widget<MiaoProgressBar> {

        private final UiSkin.Context skinCtx;
        private final Supplier<String> label;
        private final DoubleSupplier progressSupplier;
        private final Motion.AnimatedFloat anim;
        private StatusTone tone = StatusTone.ACCENT;
        private ProgressStyle style = ProgressStyle.SKIN_NATIVE;

        public MiaoProgressBar(UiSkin.Context skinCtx, Supplier<String> label, DoubleSupplier progressSupplier) {
            this.skinCtx = skinCtx;
            this.label = label;
            this.progressSupplier = progressSupplier;
            this.anim = new Motion.AnimatedFloat((float) progressSupplier.getAsDouble(), 90f);
            height(14);
        }

        public MiaoProgressBar tone(StatusTone tone) {
            this.tone = tone;
            return this;
        }

        public MiaoProgressBar style(ProgressStyle style) {
            this.style = style == null ? ProgressStyle.SKIN_NATIVE : style;
            return this;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            WidgetTheme widgetTheme = widgetThemeEntry.getTheme();
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            double target = Math.max(0.0, Math.min(1.0, progressSupplier.getAsDouble()));
            anim.setTarget((float) target);
            float p = anim.sample();

            int cA;
            switch (tone) {
                case ONLINE:
                    cA = pal.statusOnline();
                    break;
                case WARN:
                    cA = pal.statusWarn();
                    break;
                case ERROR:
                    cA = pal.statusError();
                    break;
                case INFO:
                    cA = pal.statusInfo();
                    break;
                case ACCENT:
                    cA = pal.progressA();
                    break;
                default:
                    throw new AssertionError();
            }
            int cB = tone == StatusTone.ACCENT ? pal.progressB() : Motion.lerpColor(cA, 0xFF101418, 0.38f);
            if (skin.isV8() && (style == ProgressStyle.SKIN_NATIVE || style == ProgressStyle.FLOW_SHADER
                || style == ProgressStyle.STEPPED_CELLS)) {
                drawV8Progress(w, h, p, cA, cB);
                return;
            }

            switch (style) {
                case SKIN_NATIVE:
                    drawSkinNativeProgress(context, skin, 0, 0, w, h, p, cA, cB, widgetTheme);
                    break;
                case FLOW_SHADER: {
                    skin.surfaces()
                        .progressTrack()
                        .draw(context, 0, 0, w, h, widgetTheme);
                    UiShaders.drawFlowBar(
                        2,
                        2,
                        Math.max(2, w - 4),
                        Math.max(2, h - 4),
                        p,
                        cA,
                        cB,
                        pal.progressHighlight(),
                        skin);
                    break;
                }
                case STEPPED_CELLS:
                    drawSteppedCells(context, skin, 0, 0, w, h, p, cA, cB, widgetTheme);
                    break;
                case DUAL_SPLIT:
                    drawDualSplit(context, skin, 0, 0, w, h, p, cA, pal.statusInfo(), widgetTheme);
                    break;
                case BUBBLE_WAVE:
                    drawBubbleWave(context, skin, 0, 0, w, h, p, cA, cB, widgetTheme);
                    break;
                case THERMAL_SEGMENT:
                    drawThermalZones(context, skin, 0, 0, w, h, p, widgetTheme);
                    break;
                case ARROW_RECIPE:
                    drawRecipeArrow(skin, 0, 0, w, h, p, cA);
                    break;
            }

            String text = label == null ? null : label.get();
            if (text != null && !text.isEmpty() && style != ProgressStyle.ARROW_RECIPE) {
                UiBehaviors.drawOutlinedSingleLine(
                    text,
                    5,
                    0,
                    Math.max(8, w - 10),
                    h,
                    0xFFFFFFFF,
                    0xDD140C08,
                    Alignment.Center);
            }
        }

        private void drawV8Progress(int w, int h, float value, int fill, int shade) {
            String caption = label == null ? null : label.get();
            if (caption == null || caption.isEmpty()) {
                V8ControlSurfaces.progressBar(skinCtx, 0, 0, w, h, value, fill, shade);
                return;
            }
            UiSkin.UiPalette palette = skinCtx.skin()
                .palette();
            int textWidth = Math.min(
                w,
                TextRenderer.getFontRenderer()
                    .getStringWidth(caption) + 6);
            if (h >= 17 && textWidth > w - 24) {
                V8ControlSurfaces.progressBar(skinCtx, 0, 10, w, h - 10, value, fill, shade);
                UiBehaviors.drawFittedSingleLine(
                    caption,
                    1,
                    0,
                    w - 2,
                    10,
                    palette.textBody(),
                    palette.textShadowOnSurface(),
                    Alignment.Center);
            } else {
                int captionWidth = Math.min(textWidth, Math.max(0, w - 12));
                V8ControlSurfaces.progressBar(skinCtx, 0, 0, w - captionWidth, h, value, fill, shade);
                if (captionWidth >= 8) {
                    UiBehaviors.drawFittedSingleLine(
                        caption,
                        w - captionWidth + 2,
                        0,
                        captionWidth - 2,
                        h,
                        palette.textBody(),
                        palette.textShadowOnSurface(),
                        Alignment.Center);
                }
            }
        }

        /** Draws a native progress bar for the given skin. */
        public static void drawSkinNativeProgress(ModularGuiContext context, UiSkin skin, int x, int y, int w, int h,
            float p, int cA, int cB, WidgetTheme theme) {
            if (skin.isV8()) {
                V8ControlSurfaces.progressBarForSkin(skin, x, y, w, h, p, cA, cB);
                return;
            }
            UiSkin.UiPalette pal = skin.palette();
            float t = UiClock.seconds();
            int innerW = Math.max(2, w - 4);
            int innerH = Math.max(2, h - 4);
            switch (skin.style()) {
                case NEKO: {
                    // Golden sunlit honey-wave capsule with sparkle beads & bright gold crest!
                    skin.surfaces()
                        .progressTrack()
                        .draw(context, x, y, w, h, theme);
                    UiShaders.drawFlowBar(x + 2, y + 2, innerW, innerH, p, cA, cB, pal.progressHighlight(), skin);
                    int fillW = Math.max(0, Math.round(innerW * p));
                    // Embossed golden honeycomb dividers + twinkling pixel stars on active bar
                    for (int gx = 8; gx < fillW - 2; gx += 10) {
                        GuiDraw.drawRect(x + 2 + gx, y + 2, 1, innerH, 0x488B440C);
                    }
                    if (fillW >= 4) {
                        int tipX = x + 2 + fillW - 2;
                        GuiDraw.drawRect(tipX, y + 2, 2, innerH, 0xFFFFFBE0);
                        GuiDraw.drawRect(tipX - 1, y + 1, 3, 1, 0xFFFDD842);
                        GuiDraw.drawRect(tipX - 1, y + h - 2, 3, 1, 0xFFFDD842);
                    }
                    break;
                }
                case INDUSTRIAL: {
                    // Armored steel segmented furnace/EU chambers with heavy dark steel dividers & warning ticks!
                    GuiDraw.drawRect(x, y, w, h, 0xFF101318);
                    GuiDraw.drawBorderInsideXYWH(x, y, w, h, 0xFF565F6B);
                    int cells = Math.max(6, innerW / 9);
                    int gap = 2;
                    int cellW = Math.max(3, (innerW - gap * (cells - 1)) / cells);
                    int litCells = Math.round(cells * p);
                    int pulseIdx = (int) Math.floor(t * 7.0f) % Math.max(1, litCells);
                    for (int i = 0; i < cells; i++) {
                        int cx = x + 2 + i * (cellW + gap);
                        if (cx + cellW > x + w - 2) break;
                        if (i < litCells) {
                            int col = (i == pulseIdx) ? pal.progressHighlight()
                                : ((i >= cells * 4 / 5) ? 0xFFFF6830 : cA);
                            GuiDraw.drawRect(cx, y + 2, cellW, innerH, col);
                            GuiDraw.drawRect(cx, y + 2, cellW, 1, 0x66FFFFFF);
                            GuiDraw.drawRect(cx, y + 2 + innerH - 1, cellW, 1, 0x55000000);
                        } else {
                            GuiDraw.drawRect(cx, y + 2, cellW, innerH, 0xFF1E232B);
                            GuiDraw.drawRect(cx, y + 2, cellW, 1, 0xFF14181E);
                        }
                    }
                    break;
                }
                case KRAFT: {
                    // Hand-inked parchment drafting ruler with vertical graduation marks & chestnut crosshatch ink!
                    GuiDraw.drawRect(x, y, w, h, 0xFFE6D1A6);
                    GuiDraw.drawBorderInsideXYWH(x, y, w, h, 0xFF5A3B1E);
                    int fillW = Math.max(0, Math.round(innerW * p));
                    if (fillW > 0) {
                        GuiDraw.drawRect(x + 2, y + 3, fillW, Math.max(2, innerH - 2), cA);
                        // Hand-sketched diagonal ink hatch lines
                        for (int hx = 0; hx < fillW; hx += 4) {
                            GuiDraw
                                .drawRect(x + 2 + hx, y + 3, 1, Math.max(2, innerH - 2), Motion.withAlpha(cB, 0.72f));
                        }
                    }
                    // Calibrated ink ruler tick marks along top edge
                    for (int tx = 0; tx <= innerW; tx += 8) {
                        int tickH = (tx % 24 == 0) ? 4 : 2;
                        GuiDraw.drawRect(x + 2 + tx, y + 1, 1, tickH, 0xFF4A2B12);
                    }
                    // Moving dark-walnut pointer arrow at fill head
                    int headX = x + 2 + Math.min(innerW - 2, fillW);
                    GuiDraw.drawRect(headX - 1, y, 3, 2, 0xFF4A2B12);
                    GuiDraw.drawRect(headX, y + 2, 1, Math.max(2, h - 4), 0xFF4A2B12);
                    break;
                }
                case ENAMEL: {
                    // Military phosphor LED bargraph (individual glowing LEDs transitioning green -> gold -> red!)
                    GuiDraw.drawRect(x, y, w, h, 0xFF161E19);
                    GuiDraw.drawBorderInsideXYWH(x, y, w, h, 0xFF7B8C68);
                    // Brass corner rivets
                    GuiDraw.drawRect(x, y, 2, 2, 0xFFD6AE4E);
                    GuiDraw.drawRect(x + w - 2, y, 2, 2, 0xFFD6AE4E);
                    GuiDraw.drawRect(x, y + h - 2, 2, 2, 0xFFD6AE4E);
                    GuiDraw.drawRect(x + w - 2, y + h - 2, 2, 2, 0xFFD6AE4E);
                    int leds = Math.max(8, innerW / 6);
                    int ledW = Math.max(2, (innerW - (leds - 1)) / leds);
                    int lit = Math.round(leds * p);
                    for (int i = 0; i < leds; i++) {
                        int lx = x + 2 + i * (ledW + 1);
                        if (lx + ledW > x + w - 2) break;
                        float ratio = i / (float) Math.max(1, leds - 1);
                        int ledCol = ratio < 0.62f ? 0xFF5EE882 : (ratio < 0.85f ? 0xFFF2C84B : 0xFFFF5E52);
                        if (i < lit) {
                            GuiDraw.drawRect(lx, y + 2, ledW, innerH, ledCol);
                            GuiDraw.drawRect(lx, y + 2, ledW, 1, 0x88FFFFFF);
                        } else {
                            GuiDraw.drawRect(lx, y + 2, ledW, innerH, Motion.withAlpha(ledCol, 0.16f));
                        }
                    }
                    break;
                }
                case SCIFI: {
                    // Frosted misty pale-blue holographic conduit bar (soft, gentle, zero eye-strain!)
                    GuiDraw.drawRect(x, y, w, h, 0xFF162330);
                    GuiDraw.drawBorderInsideXYWH(x, y, w, h, 0xFF6B94B0);
                    GuiDraw.drawRect(x + 1, y + 1, w - 2, 1, 0x38B8D8EB);
                    int fillW = Math.max(0, Math.round(innerW * p));
                    if (fillW > 0) {
                        GuiDraw.drawRect(x + 2, y + 2, fillW, innerH, 0xFF477292);
                        int seg = 7;
                        for (int sx = 0; sx < fillW; sx += seg) {
                            int sw = Math.min(seg - 2, fillW - sx);
                            if (sw > 0) {
                                GuiDraw.drawRect(x + 2 + sx, y + 2, sw, innerH, 0xFF9AC4DC);
                                GuiDraw.drawRect(x + 2 + sx, y + 2, sw, 2, 0xFFD5E9F5);
                            }
                        }
                        // Soft gliding frosted-white energy packet
                        int pkt = (int) Math.floor(((t * 0.60f) % 1.0f) * Math.max(1, fillW - 6));
                        GuiDraw.drawRect(x + 2 + pkt, y + 2, Math.min(6, fillW), innerH, 0x99E8F4FB);
                        GuiDraw.drawRect(x + 2 + fillW - 2, y + 2, 2, innerH, 0xDDE8F4FB);
                    }
                    break;
                }
            }
        }

        private static void drawSteppedCells(ModularGuiContext context, UiSkin skin, int x, int y, int w, int h,
            float p, int cA, int cB, WidgetTheme theme) {
            skin.surfaces()
                .progressTrack()
                .draw(context, x, y, w, h, theme);
            int iw = Math.max(4, w - 4);
            int ih = Math.max(2, h - 4);
            int count = Math.max(5, iw / 8);
            int cellW = Math.max(3, (iw - (count - 1) * 2) / count);
            int lit = Math.round(count * p);
            for (int i = 0; i < count; i++) {
                int cx = x + 2 + i * (cellW + 2);
                if (cx + cellW > x + w - 2) break;
                if (i < lit) {
                    int col = (i == lit - 1) ? skin.palette()
                        .progressHighlight() : Motion.lerpColor(cB, cA, i / (float) Math.max(1, count - 1));
                    GuiDraw.drawRect(cx, y + 2, cellW, ih, col);
                    GuiDraw.drawRect(cx, y + 2, cellW, 1, 0x55FFFFFF);
                } else {
                    GuiDraw.drawRect(cx, y + 2, cellW, ih, 0x26000000);
                }
            }
        }

        private static void drawDualSplit(ModularGuiContext context, UiSkin skin, int x, int y, int w, int h, float p,
            int leftCol, int rightCol, WidgetTheme theme) {
            skin.surfaces()
                .progressTrack()
                .draw(context, x, y, w, h, theme);
            int iw = Math.max(4, w - 4);
            int ih = Math.max(2, h - 4);
            int split = Math.max(1, Math.min(iw - 1, Math.round(iw * p)));
            GuiDraw.drawRect(x + 2, y + 2, split, ih, leftCol);
            GuiDraw.drawRect(x + 2 + split, y + 2, iw - split, ih, rightCol);
            GuiDraw.drawRect(x + 2, y + 2, iw, 1, 0x44FFFFFF);
            GuiDraw.drawRect(x + 1 + split, y + 1, 2, h - 2, 0xFFFFFFFF);
        }

        private static void drawBubbleWave(ModularGuiContext context, UiSkin skin, int x, int y, int w, int h, float p,
            int cA, int cB, WidgetTheme theme) {
            skin.surfaces()
                .progressTrack()
                .draw(context, x, y, w, h, theme);
            int iw = Math.max(4, w - 4);
            int ih = Math.max(2, h - 4);
            int fillW = Math.max(0, Math.round(iw * p));
            if (fillW <= 0) return;
            GuiDraw.drawRect(x + 2, y + 2, fillW, ih, cB);
            GuiDraw.drawRect(x + 2, y + 2, fillW, Math.max(1, ih / 2), cA);
            float t = UiClock.seconds();
            int bubbles = Math.max(4, fillW / 12);
            for (int i = 0; i < bubbles; i++) {
                int bx = x + 3 + Math.floorMod(i * 13 + (int) Math.floor(t * 14f), Math.max(2, fillW - 3));
                int by = y + 2 + Math.floorMod(ih - 1 - (int) Math.floor(t * 8f + i * 3), Math.max(1, ih - 1));
                GuiDraw.drawRect(bx, by, 2, 2, 0xCCFFFFFF);
            }
            GuiDraw.drawRect(x + 2 + fillW - 1, y + 2, 1, ih, 0xFFFFFFFF);
        }

        /**
         * Clean Minecraft thermal-zone segmented furnace bar (cold ice-blue -> emerald -> amber -> crimson + caret).
         */
        private static void drawThermalZones(ModularGuiContext context, UiSkin skin, int x, int y, int w, int h,
            float p, WidgetTheme theme) {
            skin.surfaces()
                .progressTrack()
                .draw(context, x, y, w, h, theme);
            int iw = Math.max(4, w - 4);
            int ih = Math.max(2, h - 4);
            int zones = Math.max(8, iw / 7);
            int cellW = Math.max(3, (iw - (zones - 1)) / zones);
            int lit = Math.round(zones * p);
            for (int i = 0; i < zones; i++) {
                int cx = x + 2 + i * (cellW + 1);
                if (cx + cellW > x + w - 2) break;
                float r = i / (float) Math.max(1, zones - 1);
                int col = r < 0.30f ? 0xFF68CCF8 : (r < 0.62f ? 0xFF56D47E : (r < 0.84f ? 0xFFF2A832 : 0xFFE64E3E));
                if (i < lit) {
                    GuiDraw.drawRect(cx, y + 2, cellW, ih, col);
                    GuiDraw.drawRect(cx, y + 2, cellW, 1, 0x66FFFFFF);
                } else {
                    GuiDraw.drawRect(cx, y + 2, cellW, ih, Motion.withAlpha(col, 0.16f));
                }
            }
            int caretX = x + 2 + Math.min(iw - 2, Math.max(0, Math.round(iw * p)));
            GuiDraw.drawRect(caretX - 1, y, 3, 2, 0xFFFFFFFF);
            GuiDraw.drawRect(caretX, y + 2, 1, ih, 0xEEFFFFFF);
        }

        /** Iconic GTNH pixel-stepped crafting progress arrow ===> */
        public static void drawRecipeArrow(UiSkin skin, int x, int y, int w, int h, float p, int fillColor) {
            int shaftH = Math.max(4, h / 3);
            int midY = y + h / 2;
            int headW = Math.min(10, Math.max(6, h / 2 + 2));
            int shaftW = Math.max(6, w - headW);
            Tokens colors = skin.isV8() ? V7ModuleSkinAssets.forSkin(skin) : null;
            UiSkin.UiPalette pal = skin.palette();
            int track = colors == null ? 0x55121418 : colors.insetBg;
            int border = colors == null ? pal.scrollBorder() : colors.textMuted;
            // A two-pixel strip of gold disappears on parchment. Keep explicit status fills intact.
            boolean paper = colors != null && colors.light;
            int fill = paper && fillColor == pal.progressA() ? colors.accent : fillColor;
            int glint = paper ? 0x1AFFFFFF : 0x66FFFFFF;
            // Track silhouette
            GuiDraw.drawRect(x, midY - shaftH / 2, shaftW, shaftH, track);
            GuiDraw.drawBorderInsideXYWH(x, midY - shaftH / 2, shaftW + 1, shaftH, border);
            // Active pixel fill
            int fillPx = Math.round(w * p);
            int shaftFill = Math.min(shaftW, fillPx);
            if (shaftFill > 1) {
                GuiDraw.drawRect(x + 1, midY - shaftH / 2 + 1, shaftFill - 1, Math.max(2, shaftH - 2), fill);
                GuiDraw.drawRect(x + 1, midY - shaftH / 2 + 1, shaftFill - 1, 1, glint);
            }
            // Keep the V8 arrowhead outlined even when the recipe has no progress.
            for (int dx = 0; dx < headW; dx++) {
                int half = Math.max(1, ((headW - dx) * (h / 2)) / headW);
                int column = x + shaftW + dx;
                boolean filled = shaftW + dx < fillPx;
                if (colors == null) {
                    GuiDraw.drawRect(column, midY - half, 1, half * 2, track);
                    if (filled) GuiDraw.drawRect(column, midY - half, 1, half * 2, fill);
                } else {
                    GuiDraw.drawRect(column, midY - half, 1, half * 2, border);
                    if (dx > 0 && half > 1) {
                        GuiDraw.drawRect(column, midY - half + 1, 1, half * 2 - 2, filled ? fill : track);
                    }
                }
            }
        }
    }

    /** Chunky beveled status badge with breathing pixel LED dot. */
    public static final class MiaoBadge extends Widget<MiaoBadge> {

        private final UiSkin.Context skinCtx;
        private final Supplier<String> text;
        private final Supplier<StatusTone> tone;

        public MiaoBadge(UiSkin.Context skinCtx, Supplier<String> text, Supplier<StatusTone> tone) {
            this.skinCtx = skinCtx;
            this.text = text;
            this.tone = tone;
            height(14);
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            WidgetTheme widgetTheme = widgetThemeEntry.getTheme();
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            skin.surfaces()
                .badge()
                .draw(context, 0, 0, w, h, widgetTheme);

            StatusTone t = tone.get();
            int dot;
            switch (t) {
                case ONLINE:
                    dot = pal.statusOnline();
                    break;
                case WARN:
                    dot = pal.statusWarn();
                    break;
                case ERROR:
                    dot = pal.statusError();
                    break;
                case INFO:
                    dot = pal.statusInfo();
                    break;
                case ACCENT:
                    dot = pal.textAccent();
                    break;
                default:
                    throw new AssertionError();
            }
            float pulse = 0.65f + 0.35f * (float) Math.sin(UiClock.seconds() * 3.2);
            int dy = (h - 5) / 2;
            GuiDraw.drawRect(4, dy, 5, 5, Motion.withAlpha(dot, 0.30f * pulse));
            GuiDraw.drawRect(5, dy + 1, 3, 3, dot);
            UiBehaviors.drawFittedSingleLine(
                text.get(),
                11,
                0,
                Math.max(6, w - 14),
                h,
                pal.textBody(),
                pal.textShadowOnSurface(),
                Alignment.CenterLeft);
        }
    }

    /** Skin-differentiated section card: each of the 5 skins renders unique header & corner craft! */
    public static class MiaoCard extends ParentWidget<MiaoCard> {

        private final UiSkin.Context skinCtx;
        private Supplier<String> title;
        private String icon;
        private BooleanSupplier selected = () -> false;
        private final Motion.AnimatedFloat hoverAnim = new Motion.AnimatedFloat(0f, 80f);

        public MiaoCard(UiSkin.Context skinCtx) {
            this.skinCtx = skinCtx;
        }

        public MiaoCard title(String title) {
            this.title = () -> title;
            return this;
        }

        public MiaoCard title(Supplier<String> supplier) {
            this.title = supplier;
            return this;
        }

        public MiaoCard icon(String icon) {
            this.icon = icon;
            return this;
        }

        public MiaoCard selectedIf(BooleanSupplier predicate) {
            this.selected = predicate == null ? () -> false : predicate;
            return this;
        }

        @Override
        public void drawBackground(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            WidgetTheme widgetTheme = widgetThemeEntry.getTheme();
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            boolean sel = selected.getAsBoolean();
            hoverAnim.setTarget(isHovering() ? 1f : 0f);
            float hv = hoverAnim.sample();

            skin.surfaces()
                .card()
                .draw(context, 0, 0, w, h, widgetTheme);

            // Skin-specific animated header ribbon & corner hardware!
            if (title != null && w > 40) {
                MiaoDecorFx.drawCardHeaderSkinFx(skin, w, h);
            }

            if (hv > 0.02f) {
                UiShaders.drawButtonSheen(0, 0, w, h, hv * 0.30f, 0f, false, skin);
            }
            if (sel) {
                UiShaders.drawGlowBorder(0, 0, w, h, 1.0f, 0.88f, skin);
            }
            if (title != null) {
                int tx = 6;
                if (icon != null && !icon.isEmpty()) {
                    MiaoDraw.drawTintedIcon(skin, context, icon, tx, 4, 10, pal.iconTintAccent(), widgetTheme);
                    tx += 13;
                }
                int rightReserve = (skin.style() == UiSkin.SkinStyle.INDUSTRIAL) ? 38 : 16;
                UiBehaviors.drawFittedSingleLine(
                    title.get(),
                    tx,
                    3,
                    Math.max(10, w - tx - rightReserve),
                    12,
                    pal.textTitle(),
                    pal.textShadowOnSurface(),
                    Alignment.CenterLeft);
            }
        }
    }

    /** Exotic callout / notice banner with skin-specific left bar & corner fold. */
    public static final class MiaoCalloutBanner extends Widget<MiaoCalloutBanner> {

        private final UiSkin.Context skinCtx;
        private final String icon;
        private final Supplier<String> text;
        private final StatusTone tone;

        public MiaoCalloutBanner(UiSkin.Context skinCtx, String icon, Supplier<String> text, StatusTone tone) {
            this.skinCtx = skinCtx;
            this.icon = icon;
            this.text = text;
            this.tone = tone;
            height(18);
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            int accent;
            switch (tone) {
                case ONLINE:
                    accent = pal.statusOnline();
                    break;
                case WARN:
                    accent = pal.statusWarn();
                    break;
                case ERROR:
                    accent = pal.statusError();
                    break;
                case INFO:
                    accent = pal.statusInfo();
                    break;
                case ACCENT:
                    accent = pal.textAccent();
                    break;
                default:
                    throw new AssertionError();
            }
            skin.surfaces()
                .inset()
                .draw(context, 0, 0, w, h, widgetThemeEntry.getTheme());
            GuiDraw.drawRect(2, 2, Math.max(2, w - 4), Math.max(2, h - 4), Motion.withAlpha(accent, 0.14f));
            // Distinct left accent pillar per skin
            if (skin.style() == UiSkin.SkinStyle.INDUSTRIAL) {
                for (int sy = 2; sy < h - 2; sy += 4) {
                    GuiDraw.drawRect(2, sy, 4, 2, accent);
                }
            } else {
                GuiDraw.drawRect(2, 2, 3, Math.max(2, h - 4), accent);
            }
            MiaoDraw.drawTintedIcon(skin, context, icon, 8, (h - 10) / 2, 10, accent, widgetThemeEntry.getTheme());
            UiBehaviors.drawFittedSingleLine(
                text.get(),
                21,
                0,
                Math.max(10, w - 26),
                h,
                pal.textTitle(),
                pal.textShadowOnSurface(),
                Alignment.CenterLeft);
        }
    }

    /** Horizontal themed divider with optional title or pure-material pixel emblem. */
    public static final class MiaoDivider extends Widget<MiaoDivider> {

        private final UiSkin.Context skinCtx;
        private final String label;
        private final boolean showEmblem;

        public MiaoDivider(UiSkin.Context skinCtx, String label, boolean showEmblem) {
            this.skinCtx = skinCtx;
            this.label = label;
            this.showEmblem = showEmblem;
            height(11);
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            WidgetTheme widgetTheme = widgetThemeEntry.getTheme();
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            int midY = h / 2;

            if (label != null && !label.isEmpty()) {
                int labelW = Math.min(w - 28, Math.max(36, label.length() * 9 + 8));
                UiBehaviors.drawFittedSingleLine(
                    label,
                    0,
                    0,
                    labelW,
                    h,
                    pal.textLabel(),
                    pal.textShadowOnSurface(),
                    Alignment.CenterLeft);
                int lineStart = labelW + 4;
                int lineEnd = showEmblem ? w - 26 : w;
                if (lineEnd > lineStart + 6) {
                    GuiDraw.drawRect(lineStart, midY, lineEnd - lineStart, 1, pal.divider());
                }
                if (showEmblem && w > 40) {
                    skin.decor()
                        .dividerEmblem()
                        .draw(context, w - 24, (h - 10) / 2, 24, 10, widgetTheme);
                }
            } else if (showEmblem && w > 52) {
                int cx = w / 2;
                GuiDraw.drawRect(0, midY, Math.max(2, cx - 15), 1, pal.divider());
                skin.decor()
                    .dividerEmblem()
                    .draw(context, cx - 12, (h - 10) / 2, 24, 10, widgetTheme);
                GuiDraw.drawRect(cx + 15, midY, Math.max(2, w - cx - 15), 1, pal.divider());
            } else {
                GuiDraw.drawRect(0, midY, w, 1, pal.divider());
            }
        }
    }

    /** Animated rolling readout number. */
    public static final class MiaoNumberRoll extends Widget<MiaoNumberRoll> {

        private final UiSkin.Context skinCtx;
        private final DoubleSupplier valueSupplier;
        private final String prefix;
        private final String suffix;
        private final Motion.AnimatedFloat anim;

        public MiaoNumberRoll(UiSkin.Context skinCtx, String prefix, String suffix, DoubleSupplier valueSupplier) {
            this.skinCtx = skinCtx;
            this.prefix = prefix == null ? "" : prefix;
            this.suffix = suffix == null ? "" : suffix;
            this.valueSupplier = valueSupplier;
            this.anim = new Motion.AnimatedFloat((float) valueSupplier.getAsDouble(), 110f);
            height(13);
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            UiSkin skin = skinCtx.skin();
            anim.setTarget((float) valueSupplier.getAsDouble());
            float v = anim.sample();
            String formatted = prefix + String.format("%,d", Math.round(v)) + suffix;
            UiBehaviors.drawFittedSingleLine(
                formatted,
                0,
                0,
                getArea().width,
                getArea().height,
                skin.palette()
                    .textAccent(),
                skin.palette()
                    .textShadowOnSurface(),
                Alignment.CenterLeft);
        }
    }

    /** Collapsible accordion section using deterministic top-down width clamping so it never overflows its card. */
    public static final class MiaoCollapsibleSection extends ParentWidget<MiaoCollapsibleSection>
        implements UiBehaviors.TopDownLayout {

        private final MiaoButton header;
        private final ParentWidget<?> body;
        private final IWidget content;
        private final int bodyHeight;
        private boolean expanded = true;

        public MiaoCollapsibleSection(UiSkin.Context skinCtx, String name, String title, IWidget content) {
            this.content = content;
            this.bodyHeight = Math.max(30, content.getArea().height > 0 ? content.getArea().height : 34);
            this.body = new ParentWidget<>().child(content);
            this.header = new MiaoButton(skinCtx).variant(MiaoButton.Variant.ROW)
                .label(() -> title + (expanded ? " −" : " +"))
                .icon("chevron_down")
                .selectedIf(() -> expanded)
                .action(() -> {
                    expanded = !expanded;
                    this.body.setEnabled(expanded);
                    applyTopDownLayout(getArea().width, getArea().height);
                });
            if (name != null) header.name(name);
            child(header).child(body);
        }

        @Override
        public void applyTopDownLayout(int width, int height) {
            if (width <= 10) return;
            UiBehaviors.place(header, 0, 0, width, 16);
            if (expanded) {
                int bh = Math.min(bodyHeight, Math.max(22, height - 19));
                UiBehaviors.place(body, 0, 18, width, bh);
                UiBehaviors.place(content, 0, 0, width, bh);
            } else {
                UiBehaviors.place(body, 0, 18, width, 0);
            }
        }
    }

    /** Animated floating toast notification stack (auto-fades without ever blocking clicks underneath). */
    public static final class MiaoToastStack extends Widget<MiaoToastStack> {

        private static final class Toast {

            private final String text;
            private final StatusTone tone;
            private final long createdMs;
            private final long durationMs;

            private Toast(String text, StatusTone tone, long createdMs, long durationMs) {
                this.text = text;
                this.tone = tone;
                this.createdMs = createdMs;
                this.durationMs = durationMs;
            }

            String text() {
                return text;
            }

            StatusTone tone() {
                return tone;
            }

            long createdMs() {
                return createdMs;
            }

            long durationMs() {
                return durationMs;
            }
        }

        private final UiSkin.Context skinCtx;
        private final List<Toast> toasts = new ArrayList<>();

        public MiaoToastStack(UiSkin.Context skinCtx) {
            this.skinCtx = skinCtx;
        }

        public void push(String message, StatusTone tone) {
            toasts.add(0, new Toast(message, tone, UiClock.nowMs(), 3200L));
            while (toasts.size() > 2) toasts.remove(toasts.size() - 1);
        }

        public void clear() {
            toasts.clear();
        }

        @Override
        public boolean canClickThrough() {
            return true;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            if (toasts.isEmpty()) return;
            long now = UiClock.nowMs();
            Iterator<Toast> it = toasts.iterator();
            while (it.hasNext()) {
                Toast t = it.next();
                if (now - t.createdMs() > t.durationMs()) it.remove();
            }
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int y = 0;
            for (Toast toast : toasts) {
                long age = Math.max(0L, now - toast.createdMs());
                float enter = Motion.easeOutCubic(Math.min(1f, age / 220f));
                float exit = age > toast.durationMs() - 450L
                    ? 1f - Motion.clamp01((age - (toast.durationMs() - 450L)) / 450f)
                    : 1f;
                float alpha = enter * exit;
                int dx = Math.round((1f - enter) * 12f);
                int th = 16;
                int accent;
                switch (toast.tone()) {
                    case ONLINE:
                        accent = pal.statusOnline();
                        break;
                    case WARN:
                        accent = pal.statusWarn();
                        break;
                    case ERROR:
                        accent = pal.statusError();
                        break;
                    case INFO:
                        accent = pal.statusInfo();
                        break;
                    case ACCENT:
                        accent = pal.textAccent();
                        break;
                    default:
                        throw new AssertionError();
                }
                skin.surfaces()
                    .card()
                    .draw(context, dx, y, w, th, widgetThemeEntry.getTheme());
                GuiDraw.drawRect(dx + 2, y + 2, 3, th - 4, Motion.withAlpha(accent, alpha));
                GuiDraw.drawBorderInsideXYWH(dx, y, w, th, Motion.withAlpha(accent, 0.85f * alpha));
                UiBehaviors.drawFittedSingleLine(
                    toast.text(),
                    dx + 8,
                    y,
                    Math.max(10, w - 14),
                    th,
                    Motion.withAlpha(pal.textTitle(), alpha),
                    pal.textShadowOnSurface(),
                    Alignment.CenterLeft);
                y += th + 3;
            }
        }
    }

    /** Multi-channel pixel LED telemetry strip with crisp breathing lamps. */
    public static final class MiaoLedStrip extends Widget<MiaoLedStrip> {

        public static final class Channel {

            private final String label;
            private final Supplier<StatusTone> tone;

            public Channel(String label, Supplier<StatusTone> tone) {
                this.label = label;
                this.tone = tone;
            }

            public String label() {
                return label;
            }

            public Supplier<StatusTone> tone() {
                return tone;
            }
        }

        private final UiSkin.Context skinCtx;
        private final List<Channel> channels = new ArrayList<>();

        public MiaoLedStrip(UiSkin.Context skinCtx) {
            this.skinCtx = skinCtx;
            height(16);
        }

        public MiaoLedStrip addChannel(String label, Supplier<StatusTone> tone) {
            channels.add(new Channel(label, tone));
            return this;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            if (channels.isEmpty()) return;
            WidgetTheme theme = widgetThemeEntry.getTheme();
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            skin.surfaces()
                .inset()
                .draw(context, 0, 0, w, h, theme);
            int each = Math.max(24, (w - 6) / channels.size());
            float pulse = 0.72f + 0.28f * (float) Math.sin(UiClock.seconds() * 3.6);
            for (int i = 0; i < channels.size(); i++) {
                Channel ch = channels.get(i);
                int cx = 4 + i * each;
                int led;
                switch (ch.tone()
                    .get()) {
                    case ONLINE:
                        led = pal.statusOnline();
                        break;
                    case WARN:
                        led = pal.statusWarn();
                        break;
                    case ERROR:
                        led = pal.statusError();
                        break;
                    case INFO:
                        led = pal.statusInfo();
                        break;
                    case ACCENT:
                        led = pal.textAccent();
                        break;
                    default:
                        throw new AssertionError();
                }
                int ly = (h - 6) / 2;
                GuiDraw.drawRect(cx, ly, 6, 6, Motion.withAlpha(led, 0.35f * pulse));
                GuiDraw.drawRect(cx + 1, ly + 1, 4, 4, led);
                GuiDraw.drawRect(cx + 2, ly + 1, 1, 1, 0xD0FFFFFF);
                UiBehaviors.drawFittedSingleLine(
                    ch.label(),
                    cx + 9,
                    0,
                    Math.max(8, each - 11),
                    h,
                    pal.textBody(),
                    pal.textShadowOnSurface(),
                    Alignment.CenterLeft);
            }
        }
    }
}
