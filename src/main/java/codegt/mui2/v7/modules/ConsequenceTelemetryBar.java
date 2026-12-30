// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.function.Supplier;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * V8 Shared Module: {@code ConsequenceTelemetryBar} ("编辑态后果小显示窗").
 *
 * <p>
 * Always-visible compact telemetry strip mounted right next to editing inputs so players immediately
 * see what their draft change causes (active fallback stream, invalid-row fallback basis, current ->
 * next-second value, and delta vs saved) in BOTH wide ({@code 640x360}) and narrow ({@code 380x240})
 * viewports without hiding critical predictions inside hover tooltips.
 */
public final class ConsequenceTelemetryBar extends Widget<ConsequenceTelemetryBar> {

    public enum Tone {
        NORMAL,
        DRAFT_CHANGE,
        FALLBACK,
        INVALID,
        DANGER
    }

    private final UiSkin.Context skin;
    private Supplier<Tone> toneSupplier = () -> Tone.NORMAL;
    private Supplier<String> primaryTagSupplier = () -> "";
    private Supplier<String> consequenceSupplier = () -> "";
    private Supplier<String> detailTooltipSupplier = () -> "";
    private String lastConsequence = "";
    private long changedAtMs;

    public ConsequenceTelemetryBar(UiSkin.Context skin, String name) {
        this.skin = skin;
        name(name);
        size(280, 24);
        tooltipBuilder(t -> {
            String p = primaryTagSupplier.get();
            String c = consequenceSupplier.get();
            String d = detailTooltipSupplier.get();
            if (p != null && !p.isEmpty()) t.addLine(IKey.str(p));
            if (c != null && !c.isEmpty()) t.addLine(IKey.str(c));
            if (d != null && !d.isEmpty()) t.addLine(IKey.str(d));
        }).tooltipAutoUpdate(true);
    }

    public ConsequenceTelemetryBar tone(Supplier<Tone> toneSupplier) {
        this.toneSupplier = toneSupplier == null ? () -> Tone.NORMAL : toneSupplier;
        return this;
    }

    public ConsequenceTelemetryBar primaryTag(Supplier<String> primaryTagSupplier) {
        this.primaryTagSupplier = primaryTagSupplier == null ? () -> "" : primaryTagSupplier;
        return this;
    }

    public ConsequenceTelemetryBar consequence(Supplier<String> consequenceSupplier) {
        this.consequenceSupplier = consequenceSupplier == null ? () -> "" : consequenceSupplier;
        return this;
    }

    public ConsequenceTelemetryBar detailTooltip(Supplier<String> detailTooltipSupplier) {
        this.detailTooltipSupplier = detailTooltipSupplier == null ? () -> "" : detailTooltipSupplier;
        return this;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 60 || h < 14) return;

        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        Tone tone = toneSupplier.get();
        if (tone == null) tone = Tone.NORMAL;

        int caption = resolveToneCaption(tone, tk);
        int accent = tone == Tone.FALLBACK ? tk.accentBright : caption;
        int bg = tone == Tone.INVALID || tone == Tone.DANGER ? (tk.light ? 0xFFFBE6E2 : 0xFF28161A)
            : (tone == Tone.FALLBACK || tone == Tone.DRAFT_CHANGE ? (tk.light ? 0xFFFFF2D4 : 0xFF231F16) : tk.chartBg);

        String primary = safe(primaryTagSupplier.get());
        String consequence = safe(consequenceSupplier.get());
        long now = V8MotionClock.nowMs();
        if (lastConsequence.isEmpty()) {
            lastConsequence = consequence;
        } else if (!consequence.equals(lastConsequence)) {
            lastConsequence = consequence;
            changedAtMs = now;
        }
        float pulse = 0f;
        if (changedAtMs > 0L) {
            float age = V8MotionClock.elapsedScaledMs(changedAtMs);
            if (age >= 0f && age < 240f) pulse = 1f - V8MotionClock.easeOutCubic(age / 240f);
        }
        float warnBreath = (tone == Tone.INVALID || tone == Tone.DANGER) ? V8MotionClock.breath(1300L, 0.78f, 1.0f, 0L)
            : 1.0f;
        int litAccent = PixelDigitRenderer.brighten(accent, pulse * 0.42f);

        // Chunky 2px pixel instrument casing + glowing left beacon bar + corner ticks
        V7ModuleSkinAssets.drawChunkyFrame(0, 0, w, h, tk.outline, litAccent, bg);
        GuiDraw.drawRect(2, 2, 3, Math.max(2, h - 4), litAccent);
        GuiDraw.drawRect(w - 5, 2, 3, 2, litAccent);
        GuiDraw.drawRect(w - 5, h - 4, 3, 2, litAccent);
        V8HardwareShaders.drawLampBloom(0, 0, 10, h, litAccent, (0.30f * warnBreath) + pulse * 0.45f, 1.0f);

        boolean stacked = (h >= 24 && w < 380) || h >= 28;
        if (stacked) {
            int rowH = Math.max(9, (h - 4) / 2);
            UiBehaviors.drawFittedSingleLine(
                primary,
                8,
                2,
                Math.max(20, w - 14),
                rowH,
                caption,
                !tk.light,
                Alignment.CenterLeft);
            UiBehaviors.drawFittedSingleLine(
                consequence,
                8,
                2 + rowH,
                Math.max(20, w - 14),
                rowH,
                tk.textPrimary,
                !tk.light,
                Alignment.CenterLeft);
        } else {
            int leftW = consequence.isEmpty() ? (w - 14) : Math.max(70, (w - 18) * 44 / 100);
            UiBehaviors.drawFittedSingleLine(primary, 8, 1, leftW, h - 2, caption, !tk.light, Alignment.CenterLeft);
            if (!consequence.isEmpty()) {
                int divX = 8 + leftW + 2;
                GuiDraw.drawRect(divX, 3, 1, Math.max(4, h - 6), tk.divider);
                int rightX = divX + 4;
                int rightW = Math.max(20, w - rightX - 6);
                UiBehaviors.drawFittedSingleLine(
                    consequence,
                    rightX,
                    1,
                    rightW,
                    h - 2,
                    tk.textPrimary,
                    !tk.light,
                    Alignment.CenterRight);
            }
        }
    }

    private static int resolveToneCaption(Tone tone, V7ModuleSkinAssets.Tokens tk) {
        if (tone == Tone.INVALID || tone == Tone.DANGER) return tk.statusError;
        if (tone == Tone.FALLBACK) return tk.accent;
        if (tone == Tone.DRAFT_CHANGE) return tk.statusWarn;
        return tk.statusOnline;
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
