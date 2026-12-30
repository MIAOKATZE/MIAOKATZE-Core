// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaoui.widget;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.Motion;
import com.miaokatze.miaoui.core.UiClock;
import com.miaokatze.miaoui.skin.UiSkin;

import codegt.mui2.v7.modules.V7ModuleSkinAssets;

/**
 * V5 Skin-Specific Animated Decorative FX & Fixed-Pairing UI Attachment Components:
 * - Neko : Twinkling golden pixel star sparkles (+), sunlit shimmer glints, bobbing golden chime lamp.
 * - Industrial : Rising pixel furnace steam/smoke puffs, rotating red-amber warning beacon, scrolling hazard belt.
 * - Kraft : Gentle sunlit parchment dust motes, warm glowing brass lantern, fluttering stitched ribbon.
 * - Enamel : Sequential chasing 4-LED military pilot lamps, green-phosphor radar strobe, signal bar.
 * - Sci-Fi : Luminous pale-blue holographic light-bars with racing energy packets, holo emitter orb & data stream.
 */
public final class MiaoDecorFx {

    private MiaoDecorFx() {}

    /** Renders subtle, lively skin-themed animated decorative accents directly onto buttons. */
    public static void drawButtonSkinFx(UiSkin skin, int w, int h, float hover, boolean selected, boolean primary) {
        if (w < 14 || h < 12) return;
        float t = UiClock.seconds();
        switch (skin.style()) {
            case NEKO: {
                if (primary || selected || hover > 0.25f) {
                    // Twinkling golden 4-point pixel star sparkles at button corners!
                    float p1 = 0.5f + 0.5f * (float) Math.sin(t * 4.5f);
                    float p2 = 0.5f + 0.5f * (float) Math.sin(t * 4.5f + 2.2f);
                    if (p1 > 0.45f) drawPixelStar(w - 5, 3, Motion.withAlpha(0xFFFFFCE0, p1));
                    if (p2 > 0.55f && w >= 28) drawPixelStar(4, h - 4, Motion.withAlpha(0xFFFDD842, p2));
                }
                break;
            }
            case INDUSTRIAL: {
                if (primary || selected || hover > 0.25f) {
                    // Calm, heavy mechanical amber-red status beacon pip (slow ~0.85s cycle)
                    boolean blink = ((int) Math.floor(t * 1.15f) & 1) == 0;
                    int led = blink ? 0xFFF0B43A : 0xFFD64B32;
                    GuiDraw.drawRect(w - 4, 3, 2, Math.max(2, h - 6), led);
                }
                break;
            }
            case KRAFT: {
                if (primary || selected || hover > 0.3f) {
                    // Subtle warm brass stud glint
                    float gleam = 0.55f + 0.45f * (float) Math.sin(t * 3.0f);
                    GuiDraw.drawRect(2, h / 2 - 1, 2, 2, Motion.withAlpha(0xFFFFF4C8, gleam));
                    GuiDraw.drawRect(w - 4, h / 2 - 1, 2, 2, Motion.withAlpha(0xFFFFF4C8, gleam));
                }
                break;
            }
            case ENAMEL: {
                if (primary || selected || hover > 0.25f) {
                    // Pulsing top-center phosphor/brass indicator diode
                    float pulse = 0.6f + 0.4f * (float) Math.sin(t * 3.2f);
                    int col = selected ? 0xFF74FF9C : 0xFFF2CC62;
                    GuiDraw.drawRect(w / 2 - 2, 1, 4, 2, Motion.withAlpha(col, pulse));
                }
                break;
            }
            case SCIFI: {
                // Soft misty pale-blue holographic light-bar (gentle low-glare sheen!)
                float strength = primary ? 0.65f : (selected ? 0.60f : (hover > 0.1f ? hover * 0.55f : 0.20f));
                GuiDraw.drawRect(3, 1, Math.max(2, w - 6), 1, Motion.withAlpha(0xFFBBD8EA, strength));
                if (primary || selected || hover > 0.15f) {
                    int span = Math.max(2, w - 10);
                    int rx = 3 + (int) Math.floor(((t * 0.55f) % 1.0f) * span);
                    GuiDraw.drawRect(rx, 1, Math.min(6, w - 6), 1, 0xCCE8F4FB);
                    GuiDraw.drawRect(3, h - 2, Math.max(2, w - 6), 1, Motion.withAlpha(0xFF7FAAC6, strength * 0.60f));
                }
                break;
            }
        }
    }

    /** Renders lively skin-themed animated header hardware directly onto MiaoCard headers! */
    public static void drawCardHeaderSkinFx(UiSkin skin, int w, int h) {
        if (w < 48) return;
        float t = UiClock.seconds();
        switch (skin.style()) {
            case NEKO: {
                // Warm golden ribbon + twin twinkling pixel star sparkles
                V7ModuleSkinAssets.Tokens colors = V7ModuleSkinAssets.forSkin(skin);
                GuiDraw.drawRect(3, 3, w - 6, 13, Motion.withAlpha(colors.accentBright, colors.light ? .27f : .08f));
                GuiDraw.drawRect(5, 16, w - 10, 1, Motion.withAlpha(colors.accent, .75f));
                GuiDraw.drawRect(5, 17, w - 10, 1, Motion.withAlpha(colors.bevelLight, .34f));
                float s1 = 0.45f + 0.55f * (float) Math.sin(t * 3.8f);
                float s2 = 0.45f + 0.55f * (float) Math.sin(t * 3.8f + 1.9f);
                drawPixelStar(w - 10, 9, Motion.withAlpha(0xFFFFFCE0, s1));
                drawPixelStar(w - 19, 8, Motion.withAlpha(0xFFF6A51E, s2 * 0.85f));
                break;
            }
            case INDUSTRIAL: {
                // Slow, weighty scrolling black-and-amber caution strip + calm slow blinking factory beacon!
                GuiDraw.drawRect(3, 3, w - 6, 13, 0x5512151B);
                int stripX = Math.max(28, w - 38);
                int stripW = Math.min(26, w - stripX - 10);
                int shift = (int) Math.floor(t * 4.5f) % 6;
                for (int dx = 0; dx < stripW; dx++) {
                    boolean yellow = ((dx + shift) % 6) < 3;
                    GuiDraw.drawRect(stripX + dx, 5, 1, 7, yellow ? 0xCCF0A028 : 0xCC181B20);
                }
                boolean warnOn = ((int) Math.floor(t * 1.10f) & 1) == 0;
                GuiDraw.drawRect(w - 9, 6, 4, 5, warnOn ? 0xFFE8523A : 0xFF5A2018);
                if (warnOn) GuiDraw.drawRect(w - 8, 7, 2, 2, 0xFFFFDFB2);
                GuiDraw.drawRect(4, 16, w - 8, 1, 0xFF7D5D24);
                break;
            }
            case KRAFT: {
                // Dashed hand-stitched divider + dog-ear folded paper corner + warm wax/brass shimmer
                for (int dx = 5; dx < w - 12; dx += 4) {
                    GuiDraw.drawRect(dx, 16, 2, 1, 0xFF8C6B41);
                }
                GuiDraw.drawRect(w - 10, 2, 8, 8, 0xFFC7AA78);
                GuiDraw.drawRect(w - 10, 2, 1, 8, 0xFF654627);
                GuiDraw.drawRect(w - 10, 9, 8, 1, 0xFF654627);
                float dust = 0.5f + 0.5f * (float) Math.sin(t * 2.4f);
                GuiDraw.drawRect(w - 16, 7, 2, 2, Motion.withAlpha(0xFFFFF4C8, dust * 0.7f));
                break;
            }
            case ENAMEL: {
                // Recessed dark military header + sequential chasing 4-LED pilot lamp rail + brass reticle
                GuiDraw.drawRect(3, 3, w - 6, 13, 0x58141E18);
                int activeLed = (int) Math.floor(t * 4.5f) % 4;
                for (int i = 0; i < 4; i++) {
                    int lx = w - 34 + i * 5;
                    boolean lit = i == activeLed;
                    GuiDraw.drawRect(lx, 7, 3, 4, lit ? 0xFF74FF9C : 0xFF284232);
                    if (lit) GuiDraw.drawRect(lx + 1, 7, 1, 2, 0xEEFFFFFF);
                }
                GuiDraw.drawRect(w - 12, 8, 7, 1, 0xFFD6AE4E);
                GuiDraw.drawRect(w - 9, 5, 1, 7, 0xFFD6AE4E);
                GuiDraw.drawRect(4, 16, w - 8, 1, 0xFF788A56);
                break;
            }
            case SCIFI: {
                // Frosted misty pale-blue holographic light-bar + gentle gliding pulse!
                GuiDraw.drawRect(3, 3, w - 6, 13, 0x46192836);
                int barW = Math.max(8, w - 12);
                GuiDraw.drawRect(6, 16, barW, 1, 0xFF6B94B0);
                int pulseX = 6 + (int) Math.floor(((t * 0.38f) % 1.0f) * Math.max(2, barW - 14));
                GuiDraw.drawRect(pulseX, 15, 14, 2, 0x7AB8D8EB);
                GuiDraw.drawRect(pulseX + 4, 15, 6, 2, 0xCCE8F4FB);
                // Soft pale-blue status telemetry pips on top-right
                for (int i = 0; i < 3; i++) {
                    float a = 0.35f + 0.45f * (float) Math.sin(t * 2.6f - i * 0.9f);
                    GuiDraw.drawRect(w - 20 + i * 5, 7, 3, 3, Motion.withAlpha(0xFFBBD8EA, a));
                }
                break;
            }
        }
    }

    /** Standalone animated beacon / warning light / holo emitter / golden bell ornament! */
    public static final class MiaoBeaconLamp extends Widget<MiaoBeaconLamp> {

        private final UiSkin.Context skinCtx;

        public MiaoBeaconLamp(UiSkin.Context skinCtx) {
            this.skinCtx = skinCtx;
            size(18, 18);
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            UiSkin skin = skinCtx.skin();
            int w = getArea().width;
            int h = getArea().height;
            int cx = w / 2;
            int cy = h / 2;
            float t = UiClock.seconds();

            skin.surfaces()
                .inset()
                .draw(context, 0, 0, w, h, widgetThemeEntry.getTheme());
            switch (skin.style()) {
                case INDUSTRIAL: {
                    // Slow heavy rotating factory warning siren beacon (~1.3s per sweep)
                    float phase = (t * 0.78f) % 1.0f;
                    boolean flash = phase < 0.5f;
                    int col = flash ? 0xFFE84C34 : 0xFFE69D2A;
                    GuiDraw.drawRect(cx - 4, cy + 3, 8, 3, 0xFF474D56); // iron base
                    GuiDraw.drawRect(cx - 3, cy - 3, 6, 6, col);
                    GuiDraw.drawRect(cx - 1, cy - 2, 2, 3, 0xFFFFEBC4);
                    // Slow sweeping light rays
                    int rayX = (int) Math.round(Math.cos(phase * Math.PI * 2.0) * 6.0);
                    GuiDraw.drawRect(cx + rayX - 1, cy - 2, 2, 4, Motion.withAlpha(col, 0.58f));
                    GuiDraw.drawRect(cx - rayX - 1, cy - 2, 2, 4, Motion.withAlpha(col, 0.34f));
                    break;
                }
                case NEKO: {
                    // Bobbing golden bell + twinkling pixel star sparkle!
                    int bob = (int) Math.round(Math.sin(t * 4.0) * 1.0);
                    GuiDraw.drawRect(cx - 3, cy - 3 + bob, 6, 5, 0xFFFDD842);
                    GuiDraw.drawRect(cx - 4, cy + 1 + bob, 8, 2, 0xFFE6A324);
                    GuiDraw.drawRect(cx - 1, cy + 3 + bob, 2, 2, 0xFF6F2502);
                    GuiDraw.drawRect(cx - 2, cy - 2 + bob, 2, 2, 0xFFFFFBE0);
                    if (((int) Math.floor(t * 4.0f) & 1) == 0) {
                        drawPixelStar(cx + 4, cy - 4, 0xFFFFFCE0);
                    }
                    break;
                }
                case KRAFT: {
                    // Warm flickering brass lantern glow
                    float glow = 0.68f + 0.32f * (float) Math.sin(t * 5.2f);
                    GuiDraw.drawRect(cx - 4, cy - 4, 8, 8, Motion.withAlpha(0xFFFFD878, glow * 0.42f));
                    GuiDraw.drawRect(cx - 3, cy - 3, 6, 6, 0xFF8C6B41);
                    GuiDraw.drawRect(cx - 2, cy - 2, 4, 4, Motion.withAlpha(0xFFFFE89C, glow));
                    break;
                }
                case ENAMEL: {
                    // Tactical green/amber instrument strobe
                    boolean green = ((int) Math.floor(t * 2.8f) & 1) == 0;
                    int led = green ? 0xFF66FF8C : 0xFFF2C84B;
                    GuiDraw.drawRect(cx - 4, cy - 4, 8, 8, Motion.withAlpha(led, 0.30f));
                    GuiDraw.drawRect(cx - 3, cy - 3, 6, 6, 0xFF28342C);
                    GuiDraw.drawRect(cx - 2, cy - 2, 4, 4, led);
                    GuiDraw.drawRect(cx - 1, cy - 1, 1, 1, 0xFFFFFFFF);
                    break;
                }
                case SCIFI: {
                    // Soft misty pale-blue holographic emitter orb + gentle orbiting pixel
                    float pulse = 0.62f + 0.38f * (float) Math.sin(t * 2.6f);
                    GuiDraw.drawRect(cx - 5, cy - 5, 10, 10, Motion.withAlpha(0xFFBBD8EA, pulse * 0.22f));
                    GuiDraw.drawRect(cx - 3, cy - 3, 6, 6, 0xFFA2C8DF);
                    GuiDraw.drawRect(cx - 1, cy - 1, 2, 2, 0xFFE8F4FB);
                    double ang = t * 2.4;
                    int ox = cx + (int) Math.round(Math.cos(ang) * 6.0);
                    int oy = cy + (int) Math.round(Math.sin(ang) * 5.0);
                    GuiDraw.drawRect(ox, oy, 2, 2, 0xCCE8F4FB);
                    break;
                }
            }
        }
    }

    /** Standalone animated pixel steam / smoke / sparkle / holo-mote exhaust emitter! */
    public static final class MiaoSteamVent extends Widget<MiaoSteamVent> {

        private final UiSkin.Context skinCtx;

        public MiaoSteamVent(UiSkin.Context skinCtx) {
            this.skinCtx = skinCtx;
            size(26, 18);
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            UiSkin skin = skinCtx.skin();
            int w = getArea().width;
            int h = getArea().height;
            float t = UiClock.seconds();
            skin.surfaces()
                .inset()
                .draw(context, 0, 0, w, h, widgetThemeEntry.getTheme());

            // Bottom vent grate / emitter base
            int baseCol;
            switch (skin.style()) {
                case INDUSTRIAL:
                    baseCol = 0xFF474D56;
                    break;
                case SCIFI:
                    baseCol = 0xFF3E8EC4;
                    break;
                case ENAMEL:
                    baseCol = 0xFF566B5E;
                    break;
                case KRAFT:
                    baseCol = 0xFF8C6B41;
                    break;
                case NEKO:
                    baseCol = 0xFFE6A324;
                    break;
                default:
                    throw new AssertionError();
            }
            GuiDraw.drawRect(3, h - 5, w - 6, 3, baseCol);
            for (int vx = 5; vx < w - 5; vx += 4) {
                GuiDraw.drawRect(vx, h - 4, 2, 1, 0x99000000);
            }

            // Rising animated pixel particles customized per skin!
            int count = 5;
            for (int i = 0; i < count; i++) {
                float life = (t * 0.75f + i * 0.21f) % 1.0f;
                int py = h - 6 - (int) Math.floor(life * Math.max(4, h - 8));
                int drift = (int) Math.round(Math.sin(life * 5.0 + i * 2.1) * 2.0);
                int px = 4 + ((i * 5) % Math.max(4, w - 10)) + drift;
                float fade = (1.0f - life) * 0.9f;
                switch (skin.style()) {
                    case INDUSTRIAL: {
                        // Expanding grey-white pixel furnace steam/smoke puffs!
                        int sz = life > 0.45f ? 4 : 3;
                        GuiDraw.drawRect(px, py, sz, sz, Motion.withAlpha(0xFFD8DFE8, fade * 0.72f));
                        GuiDraw
                            .drawRect(px + 1, py, Math.max(1, sz - 2), 1, Motion.withAlpha(0xFFFFFFFF, fade * 0.85f));
                        break;
                    }
                    case NEKO: {
                        // Rising twinkling golden pixel stars!
                        drawPixelStar(px + 1, py + 1, Motion.withAlpha(i % 2 == 0 ? 0xFFFDD842 : 0xFFFFFCE0, fade));
                        break;
                    }
                    case SCIFI: {
                        // Soft misty pale-blue holographic data bars
                        GuiDraw.drawRect(px, py, 2, 4, Motion.withAlpha(0xFFBBD8EA, fade * 0.80f));
                        GuiDraw.drawRect(px, py, 2, 1, Motion.withAlpha(0xFFE8F4FB, fade * 0.85f));
                        break;
                    }
                    case ENAMEL: {
                        // Green phosphor thermal shimmer ticks
                        GuiDraw.drawRect(px, py, 3, 2, Motion.withAlpha(0xFF68F092, fade * 0.85f));
                        break;
                    }
                    case KRAFT: {
                        // Gentle warm sunlit parchment dust flecks
                        GuiDraw.drawRect(px, py, 2, 2, Motion.withAlpha(0xFFFFF2C4, fade * 0.85f));
                        break;
                    }
                }
            }
        }
    }

    /** Standalone animated chasing light-bar / caution conveyor / military pilot rail! */
    public static final class MiaoLightBar extends Widget<MiaoLightBar> {

        private final UiSkin.Context skinCtx;

        public MiaoLightBar(UiSkin.Context skinCtx) {
            this.skinCtx = skinCtx;
            height(10);
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            UiSkin skin = skinCtx.skin();
            int w = getArea().width;
            int h = getArea().height;
            float t = UiClock.seconds();
            skin.surfaces()
                .inset()
                .draw(context, 0, 0, w, h, widgetThemeEntry.getTheme());
            int iw = Math.max(4, w - 4);
            int ih = Math.max(2, h - 4);

            switch (skin.style()) {
                case SCIFI: {
                    // Frosted misty pale-blue holographic dual-pulse light bar (gentle low-glare!)
                    GuiDraw.drawRect(2, 2, iw, ih, 0xFF1F3040);
                    GuiDraw.drawRect(2, 2 + ih / 2, iw, 1, 0xFF6B94B0);
                    int p1 = (int) Math.floor(((t * 0.50f) % 1.0f) * Math.max(1, iw - 14));
                    int p2 = (int) Math.floor((((t * 0.50f) + 0.5f) % 1.0f) * Math.max(1, iw - 10));
                    GuiDraw.drawRect(2 + p1, 2, Math.min(14, iw), ih, 0x99BBD8EA);
                    GuiDraw.drawRect(2 + p1 + 4, 2, Math.min(6, iw), ih, 0xCCE8F4FB);
                    GuiDraw.drawRect(2 + p2, 2, Math.min(10, iw), ih, 0x66BBD8EA);
                    break;
                }
                case INDUSTRIAL: {
                    // Slow weighty scrolling black-and-amber caution conveyor belt
                    int shift = (int) Math.floor(t * 6.0f) % 8;
                    for (int dx = 0; dx < iw; dx++) {
                        boolean amber = ((dx + shift) % 8) < 4;
                        GuiDraw.drawRect(2 + dx, 2, 1, ih, amber ? 0xFFF0A028 : 0xFF1A1E24);
                    }
                    break;
                }
                case ENAMEL: {
                    // Sequential chasing military pilot LEDs
                    int count = Math.max(6, iw / 8);
                    int active = (int) Math.floor(t * 7.0f) % count;
                    for (int i = 0; i < count; i++) {
                        int lx = 3 + i * 8;
                        if (lx + 4 > w - 2) break;
                        int dist = Math.floorMod(active - i, count);
                        int col = dist == 0 ? 0xFF74FF9C : (dist == 1 ? 0xFFF2C84B : 0xFF23382A);
                        GuiDraw.drawRect(lx, 2, 5, ih, col);
                    }
                    break;
                }
                case NEKO: {
                    // Golden twinkling fairy-light ribbon!
                    GuiDraw.drawRect(2, 2, iw, ih, 0xFFF2C44E);
                    int count = Math.max(5, iw / 10);
                    for (int i = 0; i < count; i++) {
                        int lx = 4 + i * 10;
                        if (lx + 3 > w - 2) break;
                        float tw = 0.45f + 0.55f * (float) Math.sin(t * 4.5f + i * 1.3f);
                        GuiDraw.drawRect(lx, 2, 3, ih, Motion.withAlpha(0xFFFFFCE0, tw));
                    }
                    break;
                }
                case KRAFT: {
                    // Hand-stitched brass-tack ribbon with traveling golden sheen
                    GuiDraw.drawRect(2, 2, iw, ih, 0xFF8C6B41);
                    for (int dx = 3; dx < iw - 2; dx += 6) {
                        GuiDraw.drawRect(2 + dx, 2 + ih / 2, 3, 1, 0xFFF3E5C4);
                    }
                    int sx = (int) Math.floor(((t * 0.45f) % 1.0f) * Math.max(1, iw - 6));
                    GuiDraw.drawRect(2 + sx, 2, 6, ih, 0x66FFE8A6);
                    break;
                }
            }
        }
    }

    /** Fixed-pairing composite skin accessory bar: [Steam/Sparkle Vent] + [Animated Light-Bar] + [Beacon Lamp]! */
    public static final class MiaoSkinAccessoryStrip
        extends com.cleanroommc.modularui.widget.ParentWidget<MiaoSkinAccessoryStrip> implements
        com.cleanroommc.modularui.api.layout.ILayoutWidget, com.miaokatze.miaoui.core.UiBehaviors.TopDownLayout {

        private final MiaoSteamVent vent;
        private final MiaoLightBar bar;
        private final MiaoBeaconLamp lamp;

        public MiaoSkinAccessoryStrip(UiSkin.Context skinCtx) {
            this.vent = new MiaoSteamVent(skinCtx);
            this.bar = new MiaoLightBar(skinCtx);
            this.lamp = new MiaoBeaconLamp(skinCtx);
            height(18);
            child(vent).child(bar)
                .child(lamp);
        }

        @Override
        public void applyTopDownLayout(int w, int h) {
            if (w < 48 || h < 12) return;
            int ventW = 28;
            int lampW = Math.min(18, h);
            com.miaokatze.miaoui.core.UiBehaviors.place(vent, 0, 0, ventW, h);
            com.miaokatze.miaoui.core.UiBehaviors.place(lamp, w - lampW, 0, lampW, h);
            int barX = ventW + 4;
            int barW = Math.max(16, w - ventW - lampW - 8);
            int barH = Math.min(10, Math.max(6, h - 6));
            com.miaokatze.miaoui.core.UiBehaviors.place(bar, barX, (h - barH) / 2, barW, barH);
        }

        @Override
        public boolean layoutWidgets() {
            if (!com.miaokatze.miaoui.core.UiBehaviors.isSized(this)) return false;
            applyTopDownLayout(getArea().width, getArea().height);
            return true;
        }

        @Override
        public boolean postLayoutWidgets() {
            applyTopDownLayout(getArea().width, getArea().height);
            return true;
        }
    }

    public static void drawPixelStar(int cx, int cy, int color) {
        GuiDraw.drawRect(cx, cy, 1, 1, color);
        int soft = Motion.withAlpha(color, 0.55f);
        GuiDraw.drawRect(cx - 1, cy, 1, 1, soft);
        GuiDraw.drawRect(cx + 1, cy, 1, 1, soft);
        GuiDraw.drawRect(cx, cy - 1, 1, 1, soft);
        GuiDraw.drawRect(cx, cy + 1, 1, 1, soft);
    }
}
