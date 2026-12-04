// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package codegt.mui2.v7.modules;

import java.util.function.IntSupplier;
import java.util.function.IntUnaryOperator;
import java.util.function.LongSupplier;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.miaokatze.miaoui.core.UiClock;
import com.miaokatze.miaoui.skin.UiSkin;

/** A paint-only backlight for one control. Zero means its native illumination is off. */
public final class OptionalActionLight {

    private static final int PERIOD_MS = 680;
    private static final int LIT_MS = 490;
    private final V7ModuleSkinAssets.Tokens colors;
    private final LongSupplier clock;
    private final boolean darkLettering;
    private int lastSignal;
    private long litAt;

    public OptionalActionLight(UiSkin.Context skin) {
        this(skin, V7ModuleSkinAssets.tokens(skin).textPrimary, UiClock::nowMs);
    }

    /** A supplied clock lets a preview compare fixed phases of the same native state. */
    public OptionalActionLight(UiSkin.Context skin, int lettering, LongSupplier clock) {
        colors = V7ModuleSkinAssets.tokens(skin);
        this.clock = clock;
        int luma = ((lettering >> 16) & 255) * 54 + ((lettering >> 8) & 255) * 183 + (lettering & 255) * 19;
        darkLettering = luma < 128 * 256;
    }

    /** The signal is stable even when the host resolves its colour to a changing spectrum. */
    public IDrawable around(IDrawable lettering, IntSupplier signal, IntUnaryOperator resolveColor) {
        return (ctx, x, y, w, h, theme) -> {
            int current = signal.getAsInt();
            long now = current == 0 ? 0L : clock.getAsLong();
            if (current != lastSignal || now < litAt) {
                lastSignal = current;
                litAt = now;
            }
            int tint = current == 0 ? 0 : resolveColor.applyAsInt(current);
            boolean visible = tint != 0 && w >= 8 && h >= 8;
            float lit = 0f;
            if (visible) {
                int surface = darkLettering ? tint : mix(colors.outline, tint, 0.17f);
                GuiDraw.drawRect(
                    x + 1,
                    y + 1,
                    w - 2,
                    h - 2,
                    PixelDigitRenderer.withAlpha(surface, darkLettering ? 168 : 228));
            }
            if (visible && UiClock.shadersEnabled()) {
                // A speed setting never turns these two broad changes into rapid flashes.
                float speed = Math.min(1f, UiClock.motionSpeed());
                float pulse = openingPulse((now - litAt) * speed);
                int litSurface = darkLettering ? mix(tint, 0xffffffff, 0.77f) : mix(colors.outline, tint, 0.39f);
                if (pulse > 0 && V8HardwareShaders.drawKeyBacklight(x, y, w, h, litSurface, pulse)) lit = pulse;
            }
            if (lettering != null) lettering.draw(ctx, x, y, w, h, theme);
            if (visible) rim(x, y, w, h, mix(tint, 0xffffffff, Math.min(0.86f, lit * UiClock.glowIntensity())));
        };
    }

    private static float openingPulse(float ageMs) {
        if (ageMs < 0 || ageMs >= PERIOD_MS + LIT_MS) return 0;
        float t = (ageMs % PERIOD_MS) / LIT_MS;
        if (t >= 1f) return 0;
        float triangle = 1f - Math.abs(2f * t - 1f);
        return triangle * triangle * (3f - 2f * triangle);
    }

    private static int mix(int a, int b, float amount) {
        int color = 0xff000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int left = a >> shift & 255, right = b >> shift & 255;
            color |= Math.round(left + (right - left) * amount) << shift;
        }
        return color;
    }

    private void rim(int x, int y, int w, int h, int tint) {
        int band = Math.min(w, h) >= 20 ? 2 : 1;
        outline(x, y, w, h, 1, colors.outline);
        outline(x + 1, y + 1, w - 2, h - 2, band, tint | 0xff000000);
        if (Math.min(w, h) >= 20)
            outline(x + band + 1, y + band + 1, w - band * 2 - 2, h - band * 2 - 2, 1, colors.outline);
        // Four equal corner studs tie the bright band to the skin without suggesting a direction.
        int stud = band + 1;
        int left = x + 1;
        int right = x + w - stud - 1;
        int top = y + 1;
        int bottom = y + h - stud - 1;
        GuiDraw.drawRect(left, top, stud, stud, colors.bevelLight);
        GuiDraw.drawRect(right, top, stud, stud, colors.bevelLight);
        GuiDraw.drawRect(left, bottom, stud, stud, colors.bevelLight);
        GuiDraw.drawRect(right, bottom, stud, stud, colors.bevelLight);
    }

    private static void outline(int x, int y, int w, int h, int band, int color) {
        GuiDraw.drawRect(x, y, w, band, color);
        GuiDraw.drawRect(x, y + h - band, w, band, color);
        GuiDraw.drawRect(x, y + band, band, h - band * 2, color);
        GuiDraw.drawRect(x + w - band, y + band, band, h - band * 2, color);
    }
}
