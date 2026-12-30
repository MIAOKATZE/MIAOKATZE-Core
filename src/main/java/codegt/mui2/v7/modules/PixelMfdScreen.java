// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.skin.UiSkin;

/** Themed phosphor CRT with a compact readout and a full telemetry screen. */
public final class PixelMfdScreen extends Widget<PixelMfdScreen> implements Interactable {

    private static final float REFRESH_SWEEP_MS = 240f;
    private static final long NO_REFRESH = Long.MIN_VALUE;

    public enum MfdMode {

        TELEMETRY("DATA"),
        SPECTRUM("SPEC"),
        ALERT("WARN");

        public final String tag;

        MfdMode(String tag) {
            this.tag = tag;
        }

        public MfdMode next() {
            MfdMode[] all = values();
            return all[(ordinal() + 1) % all.length];
        }
    }

    private final UiSkin.Context skin;
    private Supplier<String> headerSupplier = () -> "MFD-01";
    private Supplier<String> primaryValueSupplier = () -> "";
    private Supplier<String> primaryUnitSupplier = () -> "";
    private Supplier<String> sub1LabelSupplier = () -> "";
    private Supplier<String> sub1ValueSupplier = () -> "";
    private Supplier<String> sub2LabelSupplier = () -> "";
    private Supplier<String> sub2ValueSupplier = () -> "";
    private Supplier<double[]> samplesSupplier;
    private DoubleSupplier sub1RatioSupplier;
    private DoubleSupplier sub2RatioSupplier;
    private IntSupplier phosphorColorSupplier;
    private MfdMode mode = MfdMode.TELEMETRY;
    private Runnable onModeToggle;
    private boolean readoutOnly;

    private String lastPrimary;
    private long refreshAtMs = NO_REFRESH;
    private int pressedKey = -1;
    private long keyPressedAt;

    public PixelMfdScreen(UiSkin.Context skin, String name) {
        this.skin = skin;
        name(name);
        size(180, 96);
    }

    public PixelMfdScreen header(Supplier<String> s) {
        this.headerSupplier = s == null ? () -> "" : s;
        return this;
    }

    public PixelMfdScreen primary(Supplier<String> value, Supplier<String> unit) {
        this.primaryValueSupplier = value == null ? () -> "" : value;
        this.primaryUnitSupplier = unit == null ? () -> "" : unit;
        return this;
    }

    public PixelMfdScreen subChannels(Supplier<String> l1, Supplier<String> v1, Supplier<String> l2,
        Supplier<String> v2) {
        this.sub1LabelSupplier = l1 == null ? () -> "" : l1;
        this.sub1ValueSupplier = v1 == null ? () -> "" : v1;
        this.sub2LabelSupplier = l2 == null ? () -> "" : l2;
        this.sub2ValueSupplier = v2 == null ? () -> "" : v2;
        return this;
    }

    public PixelMfdScreen samples(Supplier<double[]> supplier) {
        this.samplesSupplier = supplier;
        return this;
    }

    public PixelMfdScreen fillRatio(DoubleSupplier supplier) {
        this.sub2RatioSupplier = supplier;
        return this;
    }

    /** Supplies the fill of each channel independently. A missing or non-finite ratio omits its strip. */
    public PixelMfdScreen subChannelRatios(DoubleSupplier first, DoubleSupplier second) {
        this.sub1RatioSupplier = first;
        this.sub2RatioSupplier = second;
        return this;
    }

    public PixelMfdScreen phosphorColor(IntSupplier supplier) {
        this.phosphorColorSupplier = supplier;
        return this;
    }

    public PixelMfdScreen mode(MfdMode mode) {
        MfdMode next = mode == null ? MfdMode.TELEMETRY : mode;
        if (next != this.mode) {
            this.mode = next;
            this.refreshAtMs = V8MotionClock.nowMs();
        }
        return this;
    }

    public MfdMode mode() {
        return mode;
    }

    public PixelMfdScreen onModeToggle(Runnable r) {
        this.onModeToggle = r;
        return this;
    }

    /** Use the hardware display for a single value where the host has no graph or mode controls. */
    public PixelMfdScreen readoutOnly() {
        this.readoutOnly = true;
        return this;
    }

    /** Optional helper for workbench replays to preview a deterministic mid-sweep refresh frame. */
    public PixelMfdScreen previewRefreshSweep(long elapsedMs) {
        lastPrimary = safe(primaryValueSupplier.get());
        refreshAtMs = V8MotionClock.nowMs() - Math.max(0L, elapsedMs);
        return this;
    }

    @Override
    public Result onMousePressed(int mouseButton) {
        if (!readoutOnly && mouseButton == 0) {
            pressedKey = keyAtMouse();
            keyPressedAt = V8MotionClock.nowMs();
            MfdMode next = pressedKey < 0 ? mode.next() : MfdMode.values()[pressedKey];
            if (next != mode) {
                mode = next;
                refreshAtMs = keyPressedAt;
                if (onModeToggle != null) onModeToggle.run();
            }
            return Result.SUCCESS;
        }
        return Result.IGNORE;
    }

    private int keyAtMouse() {
        if (getArea().height < 94) return -1;
        int mx = getContext().getMouseX();
        int my = getContext().getMouseY();
        int ky = getArea().height - 17;
        if (my < ky || my >= ky + 12) return -1;
        int sw = getArea().width - 10;
        int kw = softKeyWidth(sw);
        int offset = mx - softKeyStart(5, sw, kw);
        if (offset < 0 || offset >= kw * 3 + 6 || offset % (kw + 3) >= kw) return -1;
        return offset / (kw + 3);
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 20 || h < 12) return;

        String pVal = safe(primaryValueSupplier.get());
        if (lastPrimary != null && !pVal.equals(lastPrimary)) {
            refreshAtMs = V8MotionClock.nowMs();
        }
        lastPrimary = pVal;
        float refreshProgress = refreshAtMs == NO_REFRESH ? 1f
            : V8MotionClock.clamp01(V8MotionClock.elapsedScaledMs(refreshAtMs) / REFRESH_SWEEP_MS);

        String skinId = V7ModuleSkinAssets.normalizeSkinId(skin);
        V7ModuleSkinAssets.Tokens night = PixelDigitRenderer.nightNeko(skin);
        int defaultPhosphor = "scifi".equals(skinId) ? 0xFF7BE3FF
            : ("industrial".equals(skinId) ? 0xFF56F09B
                : ("neko".equals(skinId) ? 0xFFFFD066 : ("kraft".equals(skinId) ? 0xFFEBC16E : 0xFF6EF0B8)));
        if (night != null) defaultPhosphor = night.accent;
        int phosphor = phosphorColorSupplier != null ? phosphorColorSupplier.getAsInt() : defaultPhosphor;
        if (!readoutOnly && mode == MfdMode.ALERT) {
            phosphor = 0xFFFF5A4E;
        }
        int dimPhosphor = PixelDigitRenderer.withAlpha(phosphor, 0x99);
        int screenBg = "scifi".equals(skinId) ? 0xFF07111A
            : ("industrial".equals(skinId) ? 0xFF07110D
                : ("neko".equals(skinId) ? 0xFF140E08 : ("kraft".equals(skinId) ? 0xFF14100A : 0xFF07130E)));
        if (night != null) screenBg = night.insetBg;

        PixelDigitRenderer.drawHardwareBezel(0, 0, w, h, skin, screenBg, phosphor, false);

        if (w < (readoutOnly ? 54 : 84) || h < (readoutOnly ? 40 : 54)) {
            CrtGlass.draw(2, 2, w - 4, h - 4, true, screenBg, phosphor, refreshProgress);
            String reading = ReadoutText.of(pVal, primaryUnitSupplier.get())
                .miniField()
                .onFace();
            CrtPanelText
                .drawReading(reading, "", 3, 2, w - 6, h - 4, 1, true, phosphor, dimPhosphor, 1f - refreshProgress);
            return;
        }

        int sx = 5;
        int sy = 5;
        int sw = w - 10;
        int pitch = DisplayPixelSurface.pitch(w, h);
        boolean compact = h < 80;
        boolean showSoftKeys = !readoutOnly && h >= 94;
        int sh = h - 10 - (showSoftKeys ? 14 : 0);
        CrtGlass.draw(sx, sy, sw, sh, compact, screenBg, phosphor, refreshProgress);
        drawHeader(sx, sy, sw, phosphor, dimPhosphor);

        int bodyY = sy + 16;
        int bodyBottom = sy + sh - 4;
        if (readoutOnly) {
            drawPrimary(
                sx + 6,
                bodyY,
                sw - 12,
                bodyBottom - bodyY,
                pitch,
                compact,
                pVal,
                phosphor,
                dimPhosphor,
                1f - refreshProgress);
            return;
        }
        drawTelemetry(
            sx + 4,
            bodyY,
            sw - 8,
            bodyBottom - bodyY,
            pitch,
            compact,
            pVal,
            phosphor,
            dimPhosphor,
            1f - refreshProgress);
        if (showSoftKeys) drawSoftKeys(sx, sy + sh + 2, sw, phosphor);
    }

    private void drawHeader(int x, int y, int w, int phosphor, int dim) {
        GuiDraw.drawRect(x + 5, y + 14, w - 10, 1, PixelDigitRenderer.withAlpha(phosphor, 0x2A));
        float lampPulse = V8MotionClock.breath(1500L, 0.7f, 1f, 0L);
        GuiDraw.drawRect(x + 6, y + 8, 2, 2, V8MotionClock.mixArgb(dim, phosphor, lampPulse));
        V8HardwareShaders.drawLampBloom(x + 4, y + 6, 6, 6, phosphor, 0.18f * lampPulse, 1f);
        int headerWidth = w - (readoutOnly ? 18 : 51);
        CrtPanelText.drawCaption(
            safe(headerSupplier.get()),
            x + 12,
            y + 4,
            headerWidth,
            10,
            PixelDigitRenderer.withAlpha(phosphor, 0xCC),
            Alignment.CenterLeft);
        if (!readoutOnly) {
            int tagX = x + w - 30;
            GuiDraw.drawRect(tagX - 4, y + 7, 2, 5, dim);
            CrtPanelText.drawLine(mode.tag, tagX, y + 5, 25, 8, phosphor, Alignment.CenterLeft);
        }
    }

    private void drawTelemetry(int x, int y, int w, int h, int pitch, boolean compact, String primary, int phosphor,
        int dim, float refreshPulse) {
        String label1 = safe(sub1LabelSupplier.get());
        String value1 = safe(sub1ValueSupplier.get());
        String label2 = safe(sub2LabelSupplier.get());
        String value2 = safe(sub2ValueSupplier.get());
        double ratio1 = sub1RatioSupplier == null ? Double.NaN : sub1RatioSupplier.getAsDouble();
        double ratio2 = sub2RatioSupplier == null ? Double.NaN : sub2RatioSupplier.getAsDouble();
        boolean channel1 = !label1.isEmpty() || !value1.isEmpty() || Double.isFinite(ratio1);
        boolean channel2 = !label2.isEmpty() || !value2.isEmpty() || Double.isFinite(ratio2);
        boolean hasChannels = channel1 || channel2;
        boolean bothChannels = channel1 && channel2;
        if (hasChannels && compact && h < 35 && w >= 112) {
            int leftW = w * 45 / 100;
            drawPrimary(x, y, leftW, h, pitch, compact, primary, phosphor, dim, refreshPulse);
            int blockH = bothChannels ? (h - 1) / 2 : h;
            int channelY = y;
            int channelX = x + leftW + 4;
            int channelW = w - leftW - 4;
            if (channel1) {
                drawSubChannel(channelX, channelY, channelW, blockH, pitch, label1, value1, ratio1, phosphor, dim);
                channelY += blockH + 1;
            }
            if (channel2)
                drawSubChannel(channelX, channelY, channelW, blockH, pitch, label2, value2, ratio2, phosphor, dim);
            return;
        }
        int channelsH = hasChannels ? (compact ? Math.min(21, Math.max(11, h / 2)) : Math.min(32, Math.max(23, h / 3)))
            : 0;
        int upperH = hasChannels ? h - channelsH - (compact ? 3 : 4) : h;
        boolean hasGraph = !compact && upperH >= 16;
        int graphW = hasGraph ? Math.max(21, w * 22 / 100) : 0;
        int primaryW = hasGraph ? w - graphW - 5 : w;
        drawPrimary(x, y, primaryW, upperH, pitch, compact, primary, phosphor, dim, refreshPulse);
        if (hasGraph) {
            int graphH = Math.min(40, upperH - 6);
            drawGraphLane(x + primaryW + 5, y + (upperH - graphH) / 2, graphW, graphH, phosphor);
        }
        if (hasChannels) {
            int cy = y + h - channelsH;
            int gutter = 10;
            int cw = bothChannels ? (w - gutter) / 2 : w;
            int rule = PixelDigitRenderer.withAlpha(phosphor, 0x32);
            GuiDraw.drawRect(x + 1, cy - 2, w - 2, 1, rule);
            if (bothChannels) GuiDraw.drawRect(x + cw + gutter / 2, cy + 1, 1, channelsH - 2, rule);
            if (channel1) drawSubChannel(x, cy, cw, channelsH, pitch, label1, value1, ratio1, phosphor, dim);
            if (channel2) drawSubChannel(
                x + (channel1 ? cw + gutter : 0),
                cy,
                cw,
                channelsH,
                pitch,
                label2,
                value2,
                ratio2,
                phosphor,
                dim);
        }
    }

    private void drawPrimary(int x, int y, int w, int h, int pitch, boolean compact, String value, int phosphor,
        int dim, float refreshPulse) {
        String unit = safe(primaryUnitSupplier.get());
        int faceH = Math.min(readoutOnly ? 48 : 66, h);
        int top = y + (h - faceH) / 2;
        CrtPanelText.drawReading(
            value,
            unit,
            x,
            top,
            w,
            faceH,
            pitch,
            compact,
            phosphor,
            PixelDigitRenderer.withAlpha(dim, 0xD8),
            refreshPulse);
    }

    private void drawSoftKeys(int sx, int ky, int sw, int phosphor) {
        MfdMode[] modes = MfdMode.values();
        int kw = softKeyWidth(sw);
        int startX = softKeyStart(sx, sw, kw);
        GuiDraw.drawRect(sx - 1, ky - 2, sw + 2, 14, 0xFF11161A);
        GuiDraw.drawRect(sx, ky - 2, sw, 1, 0xFF343D40);
        PixelDigitRenderer.drawDitherStrip(sx + 2, ky, sw - 4, 2, 0x18CBD5D6, 0x00000000, 2);
        for (int i = 0; i < modes.length; i++) {
            boolean active = modes[i] == mode;
            boolean pressed = i == pressedKey && V8MotionClock.elapsedScaledMs(keyPressedAt) < 155f;
            int kx = startX + i * (kw + 3);
            int faceY = ky + (pressed ? 1 : 0);
            int faceH = pressed ? 10 : 11;
            int kBg = active ? V8MotionClock.mixArgb(0xFF252D31, phosphor, 0.17f) : 0xFF252D31;
            GuiDraw.drawRect(kx, ky + 2, kw, 10, 0xFF06090B);
            PixelDigitRenderer
                .drawPixelKeycap(kx, faceY, kw, faceH, kBg, 0xFF687577, 0xFF0B0F13, 0xFF050709, pressed, true);
            GuiDraw.drawRect(kx + 1, faceY + faceH - 1, kw - 2, 1, 0xFF090C0E);
            GuiDraw.drawRect(kx + 2, ky + 11, kw - 4, 1, 0xC5000000);
            if (active) {
                GuiDraw.drawRect(kx + 3, faceY + 4, 2, 3, phosphor);
                GuiDraw.drawRect(kx + 3, faceY + 4, 1, 1, PixelDigitRenderer.brighten(phosphor, 0.5f));
            }
            String key = "F" + (i + 1);
            String caption = key + " " + modes[i].tag;
            int keyTextW = kw - 12;
            if (CrtPanelText.captionWidth(caption) <= keyTextW) key = caption;
            CrtPanelText.drawCaption(
                key,
                kx + 8,
                faceY + (pressed ? 2 : 3),
                keyTextW,
                7,
                active ? PixelDigitRenderer.brighten(phosphor, 0.35f) : 0xFFACB8B8,
                Alignment.CenterLeft);
        }
    }

    private static int softKeyWidth(int glassW) {
        return Math.min(54, (glassW - 10) / 3);
    }

    private static int softKeyStart(int glassX, int glassW, int keyW) {
        return glassX + (glassW - keyW * 3 - 6) / 2;
    }

    private static void drawSubChannel(int x, int y, int w, int h, int pitch, String label, String value, double ratio,
        int bright, int dim) {
        if (h < 8) return;
        int innerW = w - 4;
        int valueColor = PixelDigitRenderer.brighten(bright, 0.27f);
        boolean hasMatrix = Double.isFinite(ratio) && h >= 11;
        int dot = h >= 26 ? 4 : (h >= 16 ? 2 : 1);
        int gap = dot >= 4 ? 2 : 1;
        int matrixH = hasMatrix ? dot * 2 + gap : 0;
        int preferredLabel = CrtPanelText.captionWidth(label);
        int preferredValue = CrtPanelText.preferredWidth(value);
        boolean stacked = !label.isEmpty() && !value.isEmpty()
            && preferredLabel + preferredValue + 4 > innerW
            && h - matrixH >= 16;
        int textH = stacked ? 16 : 8;
        int textToMatrix = hasMatrix && h >= textH + matrixH + 2 ? 2 : 0;
        int top = y + Math.max(0, (h - textH - matrixH - textToMatrix) / 2);
        if (!stacked) {
            int labelW = value.isEmpty() ? innerW
                : Math.min(preferredLabel, Math.max(innerW / 3, innerW - preferredValue - 2));
            int textGap = labelW > 0 && !value.isEmpty() ? 2 : 0;
            CrtPanelText.drawCaption(label, x + 2, top, labelW, textH, dim, Alignment.CenterLeft);
            CrtPanelText.drawLine(
                value,
                x + 2 + labelW + textGap,
                top,
                innerW - labelW - textGap,
                textH,
                valueColor,
                Alignment.CenterRight);
        } else {
            CrtPanelText.drawCaption(label, x + 2, top, innerW, 8, dim, Alignment.CenterLeft);
            CrtPanelText.drawLine(value, x + 2, top + 8, innerW, 8, valueColor, Alignment.CenterRight);
        }
        if (hasMatrix) {
            drawRatioMatrix(x + 2, top + textH + textToMatrix, innerW, dot, gap, pitch, ratio, bright);
        }
    }

    private static void drawRatioMatrix(int x, int y, int w, int dot, int gap, int pitch, double ratio, int tint) {
        int step = dot + gap;
        int columns = (w + gap) / step;
        if (columns <= 0) return;
        int lit = (int) Math.round(normalize(ratio) * columns * 2);
        int matrixW = columns * step - gap;
        int matrixH = dot + step;
        int on = PixelDigitRenderer.brighten(tint, 0.08f);
        int core = PixelDigitRenderer.brighten(tint, 0.45f);
        int off = CrtPanelText.darkCell(tint, 0f);
        int reflected = CrtPanelText.darkCell(tint, CrtPanelText.reflectedLight());
        GuiDraw.drawRect(x - 1, y - 1, matrixW + 2, matrixH + 2, 0x4D020405);
        DisplayPixelSurface.draw(x, y, matrixW, matrixH, Math.min(pitch, gap), () -> {
            for (int col = 0; col < columns; col++) {
                for (int row = 0; row < 2; row++) {
                    int px = x + col * step;
                    int py = y + row * step;
                    boolean active = col * 2 + row < lit;
                    boolean nearLit = col * 2 + 1 - row < lit || (col > 0 && (col - 1) * 2 + row < lit);
                    GuiDraw.drawRect(px, py, dot, dot, active ? on : (nearLit ? reflected : off));
                    if (active && dot >= 2) GuiDraw.drawRect(px, py, dot - gap, dot - gap, core);
                }
            }
        });
    }

    private void drawGraphLane(int x, int y, int w, int h, int phosphor) {
        int axes = PixelDigitRenderer.withAlpha(phosphor, 0x53);
        int reticle = PixelDigitRenderer.withAlpha(phosphor, 0x28);
        GuiDraw.drawRect(x, y, 1, h, axes);
        GuiDraw.drawRect(x, y + h - 1, w, 1, axes);
        for (int gy = y + 2; gy < y + h - 2; gy += Math.max(4, (h - 5) / 3)) {
            GuiDraw.drawRect(x + 1, gy, 2, 1, axes);
            for (int gx = x + 5; gx < x + w - 1; gx += 5) GuiDraw.drawRect(gx, gy, 1, 1, reticle);
        }
        drawBottomGraph(x + 3, y + 2, w - 4, h - 4, PixelDigitRenderer.darken(phosphor, 0.78f));
    }

    private void drawBottomGraph(int x, int y, int w, int h, int phosphor) {
        GuiDraw.drawRect(x, y + h / 2, w, 1, PixelDigitRenderer.withAlpha(phosphor, 0x24));
        double[] data = samplesSupplier != null ? samplesSupplier.get() : null;
        if (data == null || data.length == 0) return;

        if (mode == MfdMode.SPECTRUM) {
            int n = Math.min(data.length, Math.max(1, w / 4));
            int fill = PixelDigitRenderer.withAlpha(phosphor, 0xA0);
            for (int i = 0; i < n; i++) {
                int index = n == 1 ? 0 : (int) ((long) i * (data.length - 1) / (n - 1));
                double value = data[index];
                if (!Double.isFinite(value)) continue;
                int bh = (int) Math.round(normalize(value) * (h - 1));
                if (bh == 0) continue;
                int bx = x + i * w / n;
                int bw = x + (i + 1) * w / n - bx - 2;
                GuiDraw.drawRect(bx, y + h - bh, bw, bh, fill);
                GuiDraw.drawRect(bx, y + h - bh, bw, 1, phosphor);
            }
            return;
        }

        int prevX = -1;
        int prevY = -1;
        for (int i = 0; i < data.length; i++) {
            double value = data[i];
            if (!Double.isFinite(value)) {
                prevX = -1;
                continue;
            }
            int px = x + 2 + (data.length == 1 ? (w - 4) / 2 : (int) ((long) i * (w - 5) / (data.length - 1)));
            int py = y + h - 3 - (int) Math.round(normalize(value) * (h - 5));
            if (prevX >= 0) V7ModuleSkinAssets.drawPixelLine(prevX, prevY, px, py, phosphor, 2);
            else GuiDraw.drawRect(px - 1, py - 1, 2, 2, phosphor);
            prevX = px;
            prevY = py;
        }
        if (prevX >= 0) {
            GuiDraw.drawRect(prevX - 2, prevY - 2, 5, 5, PixelDigitRenderer.withAlpha(phosphor, 0x42));
            GuiDraw.drawRect(prevX - 1, prevY - 1, 3, 3, PixelDigitRenderer.brighten(phosphor, 0.45f));
        }
    }

    private static double normalize(double ratio) {
        return Math.max(0.0, Math.min(1.0, ratio));
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
