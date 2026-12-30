// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * V8 Deluxe Shared Module: {@code InspectorPropertyGrid} ("属性检查器键值对网格").
 *
 * <p>
 * Direct cure for sparse inspector sidebars (e.g. {@code effect-review}'s 70% empty right panel
 * with bare hex code {@code 69d8ff} and no live color swatch, and {@code reincarnation}'s raw
 * floating property lines). Renders alternating subtle bands, aligned key/value columns, optional
 * live color swatch previews, and optional inline micro-progress bars.
 */
public final class InspectorPropertyGrid extends Widget<InspectorPropertyGrid> {

    public static final class PropertyRow {

        public final Supplier<String> key;
        public final Supplier<String> value;
        public final IntSupplier swatchColor; // optional live color preview square
        public final DoubleSupplier miniRatio; // optional inline micro bar [0..1]
        public final IntSupplier valueColor;

        public PropertyRow(Supplier<String> key, Supplier<String> value, IntSupplier swatchColor,
            DoubleSupplier miniRatio, IntSupplier valueColor) {
            this.key = key == null ? () -> "" : key;
            this.value = value == null ? () -> "" : value;
            this.swatchColor = swatchColor;
            this.miniRatio = miniRatio;
            this.valueColor = valueColor;
        }
    }

    private final UiSkin.Context skin;
    private final List<PropertyRow> rows = new ArrayList<PropertyRow>();
    private Supplier<String> titleSupplier = () -> "";
    private Supplier<String> badgeSupplier = () -> "";

    public InspectorPropertyGrid(UiSkin.Context skin, String name) {
        this.skin = skin;
        name(name);
        size(180, 96);
    }

    public InspectorPropertyGrid title(Supplier<String> s) {
        this.titleSupplier = s == null ? () -> "" : s;
        return this;
    }

    public InspectorPropertyGrid badge(Supplier<String> s) {
        this.badgeSupplier = s == null ? () -> "" : s;
        return this;
    }

    public InspectorPropertyGrid addRow(Supplier<String> key, Supplier<String> value) {
        rows.add(new PropertyRow(key, value, null, null, null));
        return this;
    }

    public InspectorPropertyGrid addColorRow(Supplier<String> key, Supplier<String> hexText, IntSupplier swatchColor) {
        rows.add(new PropertyRow(key, hexText, swatchColor, null, null));
        return this;
    }

    public InspectorPropertyGrid addMeterRow(Supplier<String> key, Supplier<String> value, DoubleSupplier ratio,
        IntSupplier barColor) {
        rows.add(new PropertyRow(key, value, null, ratio, barColor));
        return this;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 70 || h < 36) return;

        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        V7ModuleSkinAssets.drawChunkyFrame(0, 0, w, h, tk.outline, tk.bevelDark, tk.surfaceBg);

        int topY = 4;
        String title = titleSupplier.get();
        String badge = badgeSupplier.get();
        if (title != null && !title.isEmpty()) {
            GuiDraw.drawRect(2, 2, w - 4, 14, tk.insetBg);
            GuiDraw.drawRect(2, 2, 2, 14, tk.accentBright);
            int badgeW = (badge != null && !badge.isEmpty()) ? Math.min(52, Math.max(26, badge.length() * 6 + 6)) : 0;
            UiBehaviors.drawFittedSingleLine(
                title,
                7,
                4,
                Math.max(24, w - 14 - badgeW),
                10,
                tk.light ? tk.accent : tk.accentBright,
                !tk.light,
                Alignment.CenterLeft);
            if (badgeW > 0) {
                UiBehaviors.drawFittedSingleLine(
                    badge,
                    w - badgeW - 5,
                    4,
                    badgeW,
                    10,
                    tk.textMuted,
                    !tk.light,
                    Alignment.CenterRight);
            }
            GuiDraw.drawRect(2, 16, w - 4, 1, tk.divider);
            topY = 18;
        }

        int n = rows.size();
        if (n == 0) return;
        int availH = Math.max(14, h - topY - 4);
        int rowH = Math.max(13, Math.min(18, availH / n));
        int keyW = Math.max(36, (w - 12) * 44 / 100);
        int valX = 6 + keyW + 4;
        int valW = Math.max(24, w - valX - 6);

        for (int i = 0; i < n; i++) {
            int ry = topY + i * rowH;
            if (ry + 11 > h - 3) break;
            PropertyRow r = rows.get(i);
            if ((i & 1) == 1) {
                GuiDraw.drawRect(3, ry, w - 6, rowH, tk.light ? 0x16000000 : 0x1AFFFFFF);
            }
            UiBehaviors.drawFittedSingleLine(
                safe(r.key.get()),
                6,
                ry + (rowH - 9) / 2,
                keyW,
                9,
                tk.textMuted,
                !tk.light,
                Alignment.CenterLeft);

            int curValX = valX;
            int curValW = valW;
            if (r.swatchColor != null) {
                int sw = 9;
                int sy = ry + (rowH - sw) / 2;
                int sx = valX;
                GuiDraw.drawRect(sx, sy, sw, sw, r.swatchColor.getAsInt());
                GuiDraw.drawBorderInsideXYWH(sx, sy, sw, sw, tk.outline);
                curValX += sw + 4;
                curValW = Math.max(14, curValW - sw - 4);
            }

            if (r.miniRatio != null && curValW >= 46) {
                int barW = Math.max(20, curValW / 2 - 4);
                int by = ry + (rowH - 5) / 2;
                double ratio = Math.max(0.0, Math.min(1.0, r.miniRatio.getAsDouble()));
                int barCol = r.valueColor != null ? r.valueColor.getAsInt() : tk.accentBright;
                GuiDraw.drawRect(curValX, by, barW, 5, tk.chartBg);
                GuiDraw.drawBorderInsideXYWH(curValX, by, barW, 5, tk.outline);
                int fill = (int) Math.round(ratio * (barW - 2));
                if (fill > 0) GuiDraw.drawRect(curValX + 1, by + 1, fill, 3, barCol);
                curValX += barW + 4;
                curValW = Math.max(14, curValW - barW - 4);
            }

            int vCol = r.valueColor != null ? r.valueColor.getAsInt() : tk.textPrimary;
            if (tk.light && r.valueColor != null) vCol = tk.textPrimary;
            UiBehaviors.drawFittedSingleLine(
                safe(r.value.get()),
                curValX,
                ry + (rowH - 9) / 2,
                curValW,
                9,
                vCol,
                !tk.light,
                Alignment.CenterRight);
        }
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
