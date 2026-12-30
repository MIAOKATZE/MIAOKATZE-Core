// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.function.IntSupplier;
import java.util.function.Supplier;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/** Vacuum fluorescent readout with smoked glass, fine phosphor segments and a baseline unit. */
public final class VfdSegmentDisplay extends Widget<VfdSegmentDisplay> {

    private static final float SWEEP_MS = 200f;
    private static final int MINI_BEZEL = 2;
    private static final int MINI_GLASS_INSET = 1;

    private final UiSkin.Context skin;
    private Supplier<String> valueSupplier = () -> "148.2";
    private Supplier<String> unitSupplier = () -> "BAR";
    private Supplier<String> captionSupplier = () -> "";
    private IntSupplier phosphorColorSupplier;

    private String lastText;
    private long changedAtMs = Long.MIN_VALUE;

    public VfdSegmentDisplay(UiSkin.Context skin, String name) {
        this.skin = skin;
        name(name);
        size(144, 52);
    }

    public VfdSegmentDisplay value(Supplier<String> supplier) {
        this.valueSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public VfdSegmentDisplay unit(Supplier<String> supplier) {
        this.unitSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public VfdSegmentDisplay caption(Supplier<String> supplier) {
        this.captionSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public VfdSegmentDisplay phosphorColor(IntSupplier supplier) {
        this.phosphorColorSupplier = supplier;
        return this;
    }

    /** Checks a label and its unit with the same strokes, spacing and inner margins as the compact strip. */
    public static boolean fitsMiniValue(String value, String unit, int width, int height) {
        if (width < 20 || height < 12 || (height > 36 && width >= 52)) return false;
        int inset = MINI_BEZEL + MINI_GLASS_INSET;
        String text = ReadoutText.of(value, unit)
            .miniField()
            .onFace();
        return SegmentReadout.fitsMiniVfdAtFullHeight(
            text,
            width - 2 * inset,
            height - 2 * inset,
            DisplayPixelSurface.pitch(width, height));
    }

    /** Optional helper for workbench replays to preview a deterministic mid-sweep frame. */
    public VfdSegmentDisplay previewSweep(long elapsedMs) {
        lastText = currentValue();
        changedAtMs = V8MotionClock.nowMs() - Math.max(0L, elapsedMs);
        return this;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 20 || h < 12) return;
        boolean mini = h <= 36 || w < 52;

        String skinId = V7ModuleSkinAssets.normalizeSkinId(skin);
        int defaultPhosphor = "scifi".equals(skinId) ? 0xFF68F2FF : 0xFF63F5C8;
        int phosphor = phosphorColorSupplier != null ? phosphorColorSupplier.getAsInt() : defaultPhosphor;
        int screenBg = 0xFF061012;

        PixelDigitRenderer.drawHardwareBezel(0, 0, w, h, skin, screenBg, phosphor, false);

        int sx = mini ? MINI_BEZEL : 5;
        int sy = sx;
        int sw = w - 2 * sx;
        String caption = captionSupplier.get();
        boolean hasCaption = caption != null && !caption.isEmpty() && h >= 42;
        int sh = h - 2 * sy - (hasCaption ? 10 : 0);

        String value = currentValue();
        if (lastText != null && !value.equals(lastText)) {
            changedAtMs = V8MotionClock.nowMs();
        }
        lastText = value;
        float sweep = changedAtMs == Long.MIN_VALUE ? 1f
            : V8MotionClock.clamp01(V8MotionClock.elapsedScaledMs(changedAtMs) / SWEEP_MS);

        float breath = V8MotionClock.breath(2400L, 0.95f, 1f, 0L);
        int pitch = DisplayPixelSurface.pitch(w, h);
        int glassInset = mini ? MINI_GLASS_INSET : 2;
        int faceX = sx + glassInset;
        int faceY = sy + glassInset;
        int faceW = sw - 2 * glassInset;
        int faceH = sh - 2 * glassInset;
        ReadoutText reading = ReadoutText.of(value, unitSupplier.get());
        SegmentReadout.draw(
            SegmentReadout.Face.VFD,
            mini ? reading.miniField() : reading,
            faceX,
            faceY,
            faceW,
            faceH,
            PixelDigitRenderer.darken(phosphor, breath),
            sweep,
            pitch,
            null,
            paint -> DisplayPixelSurface.draw(faceX, faceY, faceW, faceH, pitch, () -> {
                drawGlass(sx, sy, sw, sh);
                paint.run();
            }));
        drawGlassRim(sx, sy, sw, sh, phosphor);

        if (hasCaption) {
            int cy = h - 13;
            GuiDraw.drawRect(sx, cy - 1, sw, 1, 0xFF142A2E);
            UiBehaviors.drawFittedSingleLine(
                caption,
                sx + 2,
                cy,
                sw - 4,
                9,
                PixelDigitRenderer.brighten(phosphor, 0.20f),
                false,
                Alignment.Center);
        }
    }

    private String currentValue() {
        String value = valueSupplier.get();
        return value == null || value.isEmpty() ? "0" : value;
    }

    private static void drawGlass(int x, int y, int w, int h) {
        int detailWidth = PixelDigitRenderer.bezelDetailWidth(w + 4, h + 4) - 4;
        int reflection = Math.min(25, (detailWidth - 8) / 4);
        GuiDraw.drawVerticalGradientRect(x, y, w, h, 0xFF143034, 0xFF050D10);
        GuiDraw.drawVerticalGradientRect(x + 3, y + 2, w - 6, Math.min(8, h - 4), 0x17D5FFEE, 0x00D5FFEE);
        GuiDraw.drawRect(x + (w - detailWidth) / 2 + 4, y + 2, reflection, 1, 0x35D5FFEE);
    }

    private static void drawGlassRim(int x, int y, int w, int h, int phosphor) {
        int rim = V8MotionClock.mixArgb(0xFF26393C, phosphor, 0.15f);
        GuiDraw.drawRect(x + 2, y + 1, w - 4, 1, rim);
        GuiDraw.drawRect(x + 1, y + 2, 1, h - 4, 0xFF183639);
        GuiDraw.drawRect(x + w - 2, y + 2, 1, h - 4, 0xFF0C1E23);
        GuiDraw.drawRect(x + 2, y + h - 2, w - 4, 1, 0xFF182C30);
    }
}
