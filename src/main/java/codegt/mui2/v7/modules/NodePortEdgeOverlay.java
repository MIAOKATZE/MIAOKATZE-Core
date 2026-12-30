// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.text.TextRenderer;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * Checklist Module 11: {@code NodePortEdgeOverlay}.
 *
 * <p>
 * Skin-aware overlay for host-owned node graphs (e.g. GTSR Ore Center):
 * 1. Renders typed node port sockets ({@code ITEM}, {@code FLUID}, {@code STEAM}, {@code ENERGY}, {@code SIGNAL})
 * with 2px pixel borders and optional direction pips.
 * 2. Renders chunky 2px orthogonal/stepped connectors with directional pixel flow chevrons.
 * 3. Renders high-contrast mid-edge throughput / channel pill annotations.
 * 4. Click-through ({@code canClickThrough() == true}) so all host node dragging, zoom, and selection
 * math remains owned by the underlying graph canvas.
 */
public final class NodePortEdgeOverlay extends Widget<NodePortEdgeOverlay> {

    public enum PortKind {
        ITEM,
        FLUID,
        STEAM,
        ENERGY,
        SIGNAL
    }

    public static final class NodeBox {

        public final String id;
        public final String title;
        public final int x;
        public final int y;
        public final int w;
        public final int h;
        public final boolean selected;
        public final boolean active;

        public NodeBox(String id, String title, int x, int y, int w, int h, boolean selected, boolean active) {
            this.id = id;
            this.title = title;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.selected = selected;
            this.active = active;
        }
    }

    public static final class PortSpec {

        public final String id;
        public final int x;
        public final int y;
        public final PortKind kind;
        public final boolean output;
        public final String label;

        public PortSpec(String id, int x, int y, PortKind kind, boolean output, String label) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.kind = kind == null ? PortKind.ITEM : kind;
            this.output = output;
            this.label = label == null ? "" : label;
        }
    }

    public static final class EdgeSpec {

        public final int x1;
        public final int y1;
        public final int x2;
        public final int y2;
        public final PortKind kind;
        public final String annotation;
        public final boolean highlighted;

        public EdgeSpec(int x1, int y1, int x2, int y2, PortKind kind, String annotation, boolean highlighted) {
            this.x1 = x1;
            this.y1 = y1;
            this.x2 = x2;
            this.y2 = y2;
            this.kind = kind == null ? PortKind.ITEM : kind;
            this.annotation = annotation == null ? "" : annotation;
            this.highlighted = highlighted;
        }
    }

    private final UiSkin.Context skin;
    private Supplier<List<NodeBox>> nodesSupplier = () -> new ArrayList<NodeBox>();
    private Supplier<List<PortSpec>> portsSupplier = () -> new ArrayList<PortSpec>();
    private Supplier<List<EdgeSpec>> edgesSupplier = () -> new ArrayList<EdgeSpec>();
    private boolean drawNodeFrames = false;

    public NodePortEdgeOverlay(UiSkin.Context skin, String name) {
        this.skin = skin;
        name(name);
    }

    public NodePortEdgeOverlay nodes(Supplier<List<NodeBox>> nodesSupplier, boolean drawNodeFrames) {
        this.nodesSupplier = nodesSupplier == null ? () -> new ArrayList<NodeBox>() : nodesSupplier;
        this.drawNodeFrames = drawNodeFrames;
        return this;
    }

    public NodePortEdgeOverlay ports(Supplier<List<PortSpec>> portsSupplier) {
        this.portsSupplier = portsSupplier == null ? () -> new ArrayList<PortSpec>() : portsSupplier;
        return this;
    }

    public NodePortEdgeOverlay edges(Supplier<List<EdgeSpec>> edgesSupplier) {
        this.edgesSupplier = edgesSupplier == null ? () -> new ArrayList<EdgeSpec>() : edgesSupplier;
        return this;
    }

    @Override
    public boolean canClickThrough() {
        return true;
    }

    @Override
    public boolean canHoverThrough() {
        return true;
    }

    public static int colorForKind(PortKind kind, V7ModuleSkinAssets.Tokens tk) {
        if (kind == PortKind.ITEM) return tk.accentBright;
        if (kind == PortKind.FLUID) return tk.seriesSecondary;
        if (kind == PortKind.STEAM) return 0xFFD9E6F2;
        if (kind == PortKind.ENERGY) return 0xFFFF7A45;
        return tk.aeTint;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 30 || h < 24) return;

        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);

        // 1. Optional sample node frames (production host draws its own nodes when drawNodeFrames == false)
        if (drawNodeFrames) {
            List<NodeBox> nodes = nodesSupplier.get();
            if (nodes != null) {
                for (int i = 0; i < nodes.size(); i++) {
                    NodeBox n = nodes.get(i);
                    int border = n.selected ? tk.accentBright : (n.active ? tk.seriesSecondary : tk.bevelDark);
                    V7ModuleSkinAssets.drawChunkyFrame(n.x, n.y, n.w, n.h, tk.outline, border, tk.surfaceBg);
                    GuiDraw.drawRect(n.x + 2, n.y + 2, Math.max(2, n.w - 4), 10, tk.insetBg);
                    UiBehaviors.drawFittedSingleLine(
                        n.title,
                        n.x + 4,
                        n.y + 2,
                        Math.max(8, n.w - 8),
                        10,
                        tk.textPrimary,
                        !tk.light,
                        Alignment.CenterLeft);
                }
            }
        }

        // 2. Stepped 2px pixel edges + directional chevrons + mid-edge pill annotations
        List<EdgeSpec> edges = edgesSupplier.get();
        if (edges != null) {
            for (int i = 0; i < edges.size(); i++) {
                EdgeSpec e = edges.get(i);
                int col = e.highlighted ? tk.accentBright : colorForKind(e.kind, tk);
                int midX = (e.x1 + e.x2) / 2;
                // Dark pixel casing behind line for crisp legibility
                V7ModuleSkinAssets.drawPixelLine(e.x1, e.y1, midX, e.y1, tk.outline, 4);
                V7ModuleSkinAssets.drawPixelLine(midX, e.y1, midX, e.y2, tk.outline, 4);
                V7ModuleSkinAssets.drawPixelLine(midX, e.y2, e.x2, e.y2, tk.outline, 4);

                V7ModuleSkinAssets.drawPixelLine(e.x1, e.y1, midX, e.y1, col, 2);
                V7ModuleSkinAssets.drawPixelLine(midX, e.y1, midX, e.y2, col, 2);
                V7ModuleSkinAssets.drawPixelLine(midX, e.y2, e.x2, e.y2, col, 2);

                // Flow arrow near destination port
                int dir = e.x2 >= midX ? 1 : -1;
                int ax = e.x2 - dir * 5;
                GuiDraw.drawRect(ax - 1, e.y2 - 2, 3, 5, tk.outline);
                GuiDraw.drawRect(ax, e.y2 - 1, 2, 3, col);

                // Mid-edge throughput / tag annotation pill
                if (!e.annotation.isEmpty()) {
                    int tw = TextRenderer.getFontRenderer()
                        .getStringWidth(e.annotation);
                    int pw = Math.min(w - 8, Math.max(24, tw + 8));
                    int ph = 11;
                    int px = Math.max(2, Math.min(w - pw - 2, midX - pw / 2));
                    int py = Math.max(2, Math.min(h - ph - 2, (e.y1 + e.y2) / 2 - ph / 2));
                    V7ModuleSkinAssets.drawBadgePill(context, skin, px, py, pw, ph, col, widgetTheme.getTheme());
                    UiBehaviors.drawFittedSingleLine(
                        e.annotation,
                        px + 2,
                        py + 1,
                        pw - 4,
                        9,
                        tk.badgeText,
                        false,
                        Alignment.Center);
                }
            }
        }

        // 3. Typed node port sockets (8x8 pixel sockets with dark rim + center color core)
        List<PortSpec> ports = portsSupplier.get();
        if (ports != null) {
            for (int i = 0; i < ports.size(); i++) {
                PortSpec p = ports.get(i);
                int col = colorForKind(p.kind, tk);
                GuiDraw.drawRect(p.x - 4, p.y - 4, 8, 8, tk.outline);
                GuiDraw.drawRect(p.x - 3, p.y - 3, 6, 6, col);
                GuiDraw.drawRect(p.x - 1, p.y - 1, 2, 2, p.output ? tk.badgeText : tk.outline);
                if (!p.label.isEmpty()) {
                    int lx = p.output ? p.x + 6 : p.x - 38;
                    int lw = 32;
                    UiBehaviors.drawFittedSingleLine(
                        p.label,
                        Math.max(2, Math.min(w - lw - 2, lx)),
                        p.y - 4,
                        lw,
                        9,
                        tk.textPrimary,
                        !tk.light,
                        p.output ? Alignment.CenterLeft : Alignment.CenterRight);
                }
            }
        }
    }
}
