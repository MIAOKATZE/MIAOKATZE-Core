// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.api.ui.hud;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToIntFunction;

import com.miaokatze.miaokatzecore.api.tooltip.component.TooltipInput;
import com.miaokatze.miaokatzecore.api.ui.component.UiRect;

/** Pure layout in the host's GUI coordinates. Only bounds include the final scale. */
public final class TopHudLayout {

    private static final int GAP = 4;
    private static final double[] SCALES = { 1, .9, .8 };

    public final UiRect bounds;
    public final double scale;
    public final String[] rows;
    public final int[] widths;
    public final int width, height;

    private TopHudLayout(UiRect bounds, double scale, List<String> lines, ToIntFunction<String> font, int width,
        int height) {
        this.bounds = bounds;
        this.scale = scale;
        this.rows = lines.toArray(new String[0]);
        this.widths = lines.stream()
            .mapToInt(font)
            .toArray();
        this.width = width;
        this.height = height;
    }

    /** Keep the top center when possible. Never shrink below 80% or draw over a reserved surface. */
    public static TopHudLayout place(MiaoTopHUD.Card card, ToIntFunction<String> font, UiRect viewport,
        List<UiRect> reserved) {
        if (viewport.empty() || card.rows()
            .isEmpty()) return null;
        List<UiRect> blocks = new ArrayList<>();
        if (reserved != null) for (UiRect box : reserved) {
            if (box != null && !box.empty()
                && box.x < viewport.right() + GAP
                && box.right() + GAP > viewport.x
                && box.y < viewport.bottom() + GAP
                && box.bottom() + GAP > viewport.y) blocks.add(box);
        }
        blocks.sort(
            Comparator.comparingDouble(UiRect::bottom)
                .thenComparingDouble(b -> b.x)
                .thenComparingDouble(UiRect::right));
        List<String> required = new ArrayList<>();
        for (int i = 0; i < card.rows()
            .size(); i++) {
            if (!card.optional(i)) required.add(
                card.rows()
                    .get(i));
        }
        List<List<String>> variants = new ArrayList<>();
        variants.add(card.rows());
        if (!required.isEmpty() && required.size() != card.rows()
            .size()) variants.add(required);
        double center = viewport.x + viewport.width / 2;
        // Each free horizontal interval ends at the viewport or a padded edge of an obstacle.
        for (double scale : SCALES) {
            TopHudLayout best = null;
            for (List<String> lines : variants) {
                for (int i = -1; i < blocks.size(); i++) {
                    double left = i < 0 ? viewport.x
                        : Math.max(
                            viewport.x,
                            blocks.get(i)
                                .right() + GAP);
                    for (int j = -1; j < blocks.size(); j++) {
                        double right = j < 0 ? viewport.right() : Math.min(viewport.right(), blocks.get(j).x - GAP);
                        int limit = (int) Math.floor((right - left) / scale) - 16;
                        if (limit <= 0) continue;
                        List<String> rows = wrap(lines, limit, font);
                        int w = rows.stream()
                            .mapToInt(font)
                            .max()
                            .orElse(0) + 16;
                        int h = rows.size() * 11 + 6 + (card.progress() >= 0 ? 4 : 0);
                        if (w * scale > right - left || h * scale > viewport.height) continue;
                        double x = Math.max(left, Math.min(center - w * scale / 2, right - w * scale));
                        double y = viewport.y;
                        // A displaced card cannot intersect an earlier block after passing its bottom.
                        for (UiRect box : blocks) {
                            if (x < box.right() + GAP && x + w * scale + GAP > box.x
                                && y < box.bottom() + GAP
                                && y + h * scale + GAP > box.y) y = box.bottom() + GAP;
                        }
                        if (y + h * scale > viewport.bottom()) continue;
                        double offset = Math.abs(x + w * scale / 2 - center);
                        if (best != null && (y > best.bounds.y || y == best.bounds.y
                            && offset >= Math.abs(best.bounds.x + best.bounds.width / 2 - center))) continue;
                        best = new TopHudLayout(new UiRect(x, y, w * scale, h * scale), scale, rows, font, w, h);
                        if (y == viewport.y && offset == 0) return best;
                    }
                }
            }
            if (best != null) return best;
        }
        return null;
    }

    /** Share Core's word, surrogate pair and Minecraft format continuation rules. */
    private static List<String> wrap(List<String> lines, int limit, ToIntFunction<String> font) {
        List<String> rows = new ArrayList<>();
        for (String line : lines) {
            if (font.applyAsInt(line) <= limit || TooltipInput.hasMaterial(line)) rows.add(line);
            else for (List<TooltipInput.Run> row : TooltipInput.materials(line)
                .wrap(limit, font)) {
                    for (TooltipInput.Run run : row) rows.add(run.text);
                }
        }
        return rows;
    }
}
