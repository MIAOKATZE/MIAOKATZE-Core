// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.function.IntSupplier;
import java.util.function.IntUnaryOperator;
import java.util.function.LongSupplier;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.miaokatze.miaoui.core.UiClock;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * A non-directional, 4-edge synchronized paint-only backlight for optional actions (such as GTMB's
 * Blueprint Library and Confirm Build). Zero means its native illumination condition is off.
 *
 * <p>
 * Lifecycle phases:
 * 1. OFF: zero overlay when condition is inactive and extinguish tail has finished.
 * 2. IGNITE (0..360ms): smooth 4-edge synchronous luminous rise from outer edges inward.
 * 3. STEADY (>360ms): unmistakable even backlight with gentle breathing modulation and
 * center-lettering contrast protection so the key name stays razor-sharp on the brightest frame.
 * 4. EXTINGUISH (0..260ms after signal drops to 0): graceful afterglow fade-out back to normal keycap.
 *
 * <p>
 * Strictly zero arrows or directional pointers. Visually orthogonal to hover, keyboard focus,
 * pressed, latched-on, and fault states.
 */
public final class OptionalActionLight {

    public static final int IGNITE_MS = 360;
    public static final int EXTINGUISH_MS = 260;
    private static final int BREATH_PERIOD_MS = 2200;

    private final V7ModuleSkinAssets.Tokens colors;
    private final LongSupplier clock;
    private final boolean darkLettering;
    private int lastSignal;
    private int lastLitTint;
    private long litAt;
    private long offAt = -1L;

    public OptionalActionLight(UiSkin.Context skin) {
        this(skin, V7ModuleSkinAssets.tokens(skin).textPrimary, V8MotionClock::nowMs);
    }

    /** A supplied clock lets a preview compare fixed phases of the same native state. */
    public OptionalActionLight(UiSkin.Context skin, int lettering, LongSupplier clock) {
        colors = V7ModuleSkinAssets.tokens(skin);
        this.clock = clock == null ? V8MotionClock::nowMs : clock;
        int luma = ((lettering >> 16) & 255) * 54 + ((lettering >> 8) & 255) * 183 + (lettering & 255) * 19;
        darkLettering = luma < 128 * 256;
    }

    /** The signal is stable even when the host resolves its colour to a changing spectrum. */
    public IDrawable around(IDrawable lettering, IntSupplier signal, IntUnaryOperator resolveColor) {
        return (ctx, x, y, w, h, theme) -> {
            int current = signal.getAsInt();
            long now = clock.getAsLong();

            if (current != 0) {
                int resolved = resolveColor.applyAsInt(current);
                if (resolved != 0) lastLitTint = resolved;
                if (lastSignal == 0 || current != lastSignal || now < litAt) {
                    litAt = now;
                }
                offAt = -1L;
                lastSignal = current;
            } else {
                if (lastSignal != 0) {
                    offAt = now;
                    lastSignal = 0;
                }
            }

            float speed = Math.min(1.5f, Math.max(0.25f, UiClock.motionSpeed()));
            float strength = 0f;
            float ignitePeak = 0f;
            int tint = 0;

            if (current != 0) {
                tint = lastLitTint;
                float ageMs = Math.max(0f, (now - litAt) * speed);
                if (ageMs < IGNITE_MS) {
                    float t = V8MotionClock.easeOutCubic(ageMs / IGNITE_MS);
                    strength = 0.25f + 0.75f * t;
                    // Subtle synchronous arrival swell near the end of ignite
                    float arch = (float) Math.sin(t * Math.PI);
                    ignitePeak = arch * 0.35f;
                } else {
                    float steadyMs = ageMs - IGNITE_MS;
                    float wave = 0.5f + 0.5f * (float) Math.sin((steadyMs / BREATH_PERIOD_MS) * Math.PI * 2.0);
                    strength = 0.86f + 0.14f * wave;
                }
            } else if (offAt >= 0L && lastLitTint != 0) {
                float fadeMs = (now - offAt) * speed;
                if (fadeMs >= 0f && fadeMs < EXTINGUISH_MS) {
                    strength = 1f - V8MotionClock.easeOutCubic(fadeMs / EXTINGUISH_MS);
                    tint = lastLitTint;
                } else {
                    offAt = -1L;
                }
            }

            boolean visible = tint != 0 && strength > 0.01f && w >= 8 && h >= 8;
            if (visible) {
                drawBacklightFace(x, y, w, h, tint, strength, ignitePeak);
            }

            if (lettering != null) {
                lettering.draw(ctx, x, y, w, h, theme);
            }

            if (visible) {
                drawSynchronizedRim(x, y, w, h, tint, strength, ignitePeak);
            }
        };
    }

    private void drawBacklightFace(int x, int y, int w, int h, int tint, float strength, float ignitePeak) {
        // Contrast-safe base wash: keeps dark lettering on bright keys and bright lettering on dark keys crisp
        int faceTint = darkLettering ? V8MotionClock.mixArgb(tint, 0xFFFFFFFF, 0.56f)
            : V8MotionClock.mixArgb(colors.outline, tint, 0.30f);
        int baseAlpha = Math.round((darkLettering ? 156f : 210f) * strength);
        GuiDraw.drawRect(x + 1, y + 1, w - 2, h - 2, PixelDigitRenderer.withAlpha(faceTint, baseAlpha));

        // 4-edge synchronous inner glow frame (leaves center lettering zone high-contrast!)
        int edgeTint = darkLettering ? V8MotionClock.mixArgb(tint, 0xFFFFFFFF, 0.32f)
            : V8MotionClock.mixArgb(tint, 0xFFFFFFFF, 0.44f);
        float shaderLevel = Math.min(1.0f, (strength * 0.82f + ignitePeak));
        boolean usedShader = UiClock.shadersEnabled()
            && V8HardwareShaders.drawKeyBacklight(x + 1, y + 1, w - 2, h - 2, edgeTint, shaderLevel);

        if (!usedShader) {
            // Pure-pixel fallback (No-Shaders / No-GL20): 2x2 Bayer screened inner illumination band
            int screenCol = PixelDigitRenderer
                .withAlpha(edgeTint, Math.round((darkLettering ? 115f : 138f) * strength));
            PixelDigitRenderer.drawDitherStrip(x + 2, y + 2, Math.max(2, w - 4), 3, screenCol, 0x00000000, 2);
            PixelDigitRenderer.drawDitherStrip(x + 2, y + h - 5, Math.max(2, w - 4), 3, screenCol, 0x00000000, 2);
            PixelDigitRenderer.drawDitherStrip(x + 2, y + 5, 3, Math.max(1, h - 10), screenCol, 0x00000000, 2);
            PixelDigitRenderer.drawDitherStrip(x + w - 5, y + 5, 3, Math.max(1, h - 10), screenCol, 0x00000000, 2);
        }

        // Subtle outer halo spill along all 4 edges simultaneously (zero directionality)
        if (strength > 0.25f) {
            V8HardwareShaders.drawLampBloom(x - 3, y - 3, w + 6, h + 6, tint, 0.22f * strength, 2.0f);
        }
    }

    private void drawSynchronizedRim(int x, int y, int w, int h, int tint, float strength, float ignitePeak) {
        int band = Math.min(w, h) >= 20 ? 2 : 1;
        float glowBoost = Math.min(0.68f, (strength * 0.35f + ignitePeak) * UiClock.glowIntensity());
        int rimColor = V8MotionClock.mixArgb(tint, 0xFFFFFFFF, glowBoost);
        int rimAlpha = Math.round(255f * Math.min(1f, strength * 1.15f));
        int outerAlpha = Math.round(235f * Math.min(1f, strength * 1.25f));

        outline(x, y, w, h, 1, PixelDigitRenderer.withAlpha(colors.outline, outerAlpha));
        outline(x + 1, y + 1, w - 2, h - 2, band, PixelDigitRenderer.withAlpha(rimColor, rimAlpha));
        if (Math.min(w, h) >= 20) {
            outline(
                x + band + 1,
                y + band + 1,
                w - band * 2 - 2,
                h - band * 2 - 2,
                1,
                PixelDigitRenderer.withAlpha(colors.outline, Math.round(180f * strength)));
        }

        // Four symmetric equal corner studs anchor the light equally on all 4 corners (zero direction!)
        int stud = band + 1;
        int studCol = PixelDigitRenderer
            .withAlpha(V8MotionClock.mixArgb(colors.bevelLight, 0xFFFFFFFF, 0.45f), rimAlpha);
        int left = x + 1;
        int right = x + w - stud - 1;
        int top = y + 1;
        int bottom = y + h - stud - 1;
        GuiDraw.drawRect(left, top, stud, stud, studCol);
        GuiDraw.drawRect(right, top, stud, stud, studCol);
        GuiDraw.drawRect(left, bottom, stud, stud, studCol);
        GuiDraw.drawRect(right, bottom, stud, stud, studCol);
    }

    private static void outline(int x, int y, int w, int h, int band, int color) {
        if ((color >>> 24) == 0 || w <= 0 || h <= 0) return;
        GuiDraw.drawRect(x, y, w, band, color);
        GuiDraw.drawRect(x, y + h - band, w, band, color);
        GuiDraw.drawRect(x, y + band, band, Math.max(0, h - band * 2), color);
        GuiDraw.drawRect(x + w - band, y + band, band, Math.max(0, h - band * 2), color);
    }
}
