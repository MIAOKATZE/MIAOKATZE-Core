// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * Checklist Module 12: {@code RuntimeDiagramLegend}.
 *
 * <p>
 * Read-only runtime schematic legend & status key bar designed to accompany host-rendered
 * runtime diagrams (e.g. GTSR Critical Controller):
 * 1. Displays color-coded pixel legend swatches (online/route/heat/warning/offline) in 1 or 2
 * auto-wrapped rows so narrow {@code 380x240} windows never clip.
 * 2. Includes safe fallback sanitization for missing localization keys (prevents raw {@code gtsr.critical.ui.*.-}
 * keys from leaking into player-visible legend chips).
 */
public final class RuntimeDiagramLegend extends Widget<RuntimeDiagramLegend> {

    public static final class LegendEntry {

        public final String label;
        public final int color;
        public final boolean dashed;

        public LegendEntry(String label, int color, boolean dashed) {
            this.label = sanitizeLabel(label);
            this.color = color;
            this.dashed = dashed;
        }
    }

    private final UiSkin.Context skin;
    private Supplier<String> headerTitle = () -> "";
    private Supplier<String> routeSummary = () -> "";
    private final List<LegendEntry> entries = new ArrayList<LegendEntry>();

    public RuntimeDiagramLegend(UiSkin.Context skin, String name) {
        this.skin = skin;
        name(name);
        size(220, 28);
    }

    public RuntimeDiagramLegend header(Supplier<String> headerTitle) {
        this.headerTitle = headerTitle == null ? () -> "" : headerTitle;
        return this;
    }

    public RuntimeDiagramLegend routeSummary(Supplier<String> routeSummary) {
        this.routeSummary = routeSummary == null ? () -> "" : routeSummary;
        return this;
    }

    public RuntimeDiagramLegend addEntry(String label, int color, boolean dashed) {
        entries.add(new LegendEntry(label, color, dashed));
        return this;
    }

    public RuntimeDiagramLegend clearEntries() {
        entries.clear();
        return this;
    }

    /** Guards against raw untranslated key leakage such as {@code gtsr.critical.ui.solar.route.-}. */
    public static String sanitizeLabel(String raw) {
        if (raw == null || raw.trim()
            .isEmpty()) return "--";
        if (raw.endsWith(".-") && raw.indexOf('.') > 0) {
            return "--";
        }
        return raw;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 60 || h < 16) return;

        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        V7ModuleSkinAssets.drawChunkyFrame(0, 0, w, h, tk.outline, tk.bevelDark, tk.surfaceBg);

        int y = 3;
        String hdr = sanitizeLabel(headerTitle.get());
        String route = sanitizeLabel(routeSummary.get());
        boolean hasTop = (!hdr.equals("--") || !route.equals("--")) && h >= 26;
        if (hasTop) {
            int split = w / 2;
            if (!hdr.equals("--")) {
                UiBehaviors
                    .drawFittedSingleLine(hdr, 5, y, split - 6, 9, tk.textPrimary, !tk.light, Alignment.CenterLeft);
            }
            if (!route.equals("--")) {
                UiBehaviors.drawFittedSingleLine(
                    route,
                    split,
                    y,
                    w - split - 5,
                    9,
                    tk.accent,
                    !tk.light,
                    Alignment.CenterRight);
            }
            GuiDraw.drawRect(4, y + 10, Math.max(4, w - 8), 1, tk.divider);
            y += 12;
        }

        if (entries.isEmpty()) return;
        int availH = Math.max(10, h - y - 3);
        int perRow = w < 220 ? Math.min(entries.size(), 2) : Math.min(entries.size(), 4);
        int rows = (entries.size() + perRow - 1) / perRow;
        int rowH = Math.max(10, availH / Math.max(1, rows));
        int cellW = Math.max(36, (w - 8) / Math.max(1, perRow));

        for (int i = 0; i < entries.size(); i++) {
            LegendEntry e = entries.get(i);
            int r = i / perRow;
            int c = i % perRow;
            int ex = 4 + c * cellW;
            int ey = y + r * rowH;
            if (ey + 9 > h - 1) break;

            // Pixel swatch (solid block or dashed 2px flow indicator)
            if (e.dashed) {
                GuiDraw.drawRect(ex, ey + 3, 4, 2, e.color);
                GuiDraw.drawRect(ex + 5, ey + 3, 4, 2, e.color);
            } else {
                GuiDraw.drawRect(ex, ey + 1, 7, 7, tk.outline);
                GuiDraw.drawRect(ex + 1, ey + 2, 5, 5, e.color);
            }
            UiBehaviors.drawFittedSingleLine(
                e.label,
                ex + 10,
                ey,
                Math.max(12, cellW - 12),
                9,
                tk.textPrimary,
                !tk.light,
                Alignment.CenterLeft);
        }
    }
}
