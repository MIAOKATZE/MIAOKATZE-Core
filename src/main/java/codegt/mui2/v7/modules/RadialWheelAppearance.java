// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetTheme;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * Checklist Module 13: {@code RadialWheelAppearance}.
 *
 * <p>
 * 5-skin editable radial action wheel painter and key-guide chrome (e.g. GTSWN Terminal Wheel):
 * 1. Host retains sector count, radial geometry, and hit-testing (or can use the provided
 * {@link RadialWheelWidget} preview wrapper).
 * 2. Replaces dim, muddy gray sectors with high-contrast 5-skin sector fills, crisp 2px pixel
 * dividers, editable {@code wheel_ring.png} outer bezel, {@code wheel_center.png} center medallion,
 * and luminous hover/selected outer arcs.
 */
public final class RadialWheelAppearance {

    public static final class Sector {

        public final String id;
        public final String label;
        public final String hotkey;
        public final IDrawable icon;
        public final boolean enabled;

        public Sector(String id, String label, String hotkey, IDrawable icon, boolean enabled) {
            this.id = id;
            this.label = label == null ? "" : label;
            this.hotkey = hotkey == null ? "" : hotkey;
            this.icon = icon;
            this.enabled = enabled;
        }
    }

    private RadialWheelAppearance() {}

    /** Paints a high-contrast 5-skin radial wheel centered at {@code (cx, cy)} with inner/outer radii. */
    public static void paintWheel(ModularGuiContext context, UiSkin.Context skin, int cx, int cy, int innerR,
        int outerR, List<Sector> sectors, int hoveredIndex, int selectedIndex, String centerTitle, WidgetTheme theme) {
        if (sectors == null || sectors.isEmpty() || outerR <= innerR + 6) return;

        V7ModuleSkinAssets.SkinSet assets = V7ModuleSkinAssets.of(skin);
        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        int n = sectors.size();
        double step = (Math.PI * 2.0) / n;
        double startOffset = -Math.PI / 2.0 - step / 2.0;

        // 1. Sector wedges (GL quad strip per wedge for crisp, zero-gap annular rings)
        for (int i = 0; i < n; i++) {
            Sector s = sectors.get(i);
            double a0 = startOffset + i * step + 0.03;
            double a1 = startOffset + (i + 1) * step - 0.03;
            boolean sel = i == selectedIndex;
            boolean hov = i == hoveredIndex;
            int fill = !s.enabled ? (tk.light ? 0xBB8B775B : 0xBB19232E)
                : (sel ? tk.wheelSectorActive : (hov ? tk.wheelSectorHover : tk.wheelSectorFill));
            drawAnnularWedge(cx, cy, innerR, outerR - 3, a0, a1, fill);
            if (sel || hov) {
                drawAnnularWedge(cx, cy, outerR - 5, outerR - 1, a0, a1, tk.accentBright);
            }
        }

        // 2. Chunky 2px radial spoke lines between sectors
        for (int i = 0; i < n; i++) {
            double ang = startOffset + i * step;
            int x0 = cx + (int) Math.round(Math.cos(ang) * innerR);
            int y0 = cy + (int) Math.round(Math.sin(ang) * innerR);
            int x1 = cx + (int) Math.round(Math.cos(ang) * (outerR - 2));
            int y1 = cy + (int) Math.round(Math.sin(ang) * (outerR - 2));
            V7ModuleSkinAssets.drawPixelLine(x0, y0, x1, y1, tk.outline, 2);
        }

        // 3. Editable 5-skin pixel outer bezel ring & center medallion
        int ringSize = outerR * 2 + 4;
        assets.wheelRing.draw(context, cx - ringSize / 2, cy - ringSize / 2, ringSize, ringSize, theme);
        int hubSize = Math.max(24, innerR * 2 + 2);
        assets.wheelCenter.draw(context, cx - hubSize / 2, cy - hubSize / 2, hubSize, hubSize, theme);

        // 4. Sector icons, hotkey pills, and legible labels
        double midR = (innerR + outerR) * 0.52;
        for (int i = 0; i < n; i++) {
            Sector s = sectors.get(i);
            double midAng = startOffset + (i + 0.5) * step;
            int sx = cx + (int) Math.round(Math.cos(midAng) * midR);
            int sy = cy + (int) Math.round(Math.sin(midAng) * midR);
            boolean highlight = i == selectedIndex || i == hoveredIndex;

            if (s.icon != null) {
                s.icon.draw(context, sx - 6, sy - 9, 12, 12, theme);
            }
            String caption = s.hotkey.isEmpty() ? s.label : ("[" + s.hotkey + "] " + s.label);
            int lblW = Math.max(32, outerR - innerR + 14);
            int ly = s.icon != null ? sy + 4 : sy - 4;
            int txtCol = !s.enabled ? tk.textDisabled : (highlight ? 0xFFFFFFFF : 0xFFEAF6FF);
            UiBehaviors.drawFittedSingleLine(caption, sx - lblW / 2, ly, lblW, 9, txtCol, true, Alignment.Center);
        }

        // 5. Center title / hovered sector name inside hub
        String hubText = centerTitle;
        if (hoveredIndex >= 0 && hoveredIndex < n) {
            hubText = sectors.get(hoveredIndex).label;
        } else if (selectedIndex >= 0 && selectedIndex < n) {
            hubText = sectors.get(selectedIndex).label;
        }
        if (hubText != null && !hubText.isEmpty()) {
            UiBehaviors.drawFittedSingleLine(
                hubText,
                cx - innerR + 2,
                cy - 5,
                Math.max(16, innerR * 2 - 4),
                10,
                0xFFF5FAFF,
                true,
                Alignment.Center);
        }
    }

    /** Paints the key-guide bar below/beside a radial wheel using matching 5-skin frame craft. */
    public static void paintKeyGuideFrame(ModularGuiContext context, UiSkin.Context skin, int x, int y, int w, int h,
        String guideLine, WidgetTheme theme) {
        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        V7ModuleSkinAssets.drawChunkyFrame(x, y, w, h, tk.outline, tk.accent, tk.surfaceBg);
        if (guideLine != null && !guideLine.isEmpty()) {
            UiBehaviors.drawFittedSingleLine(
                guideLine,
                x + 6,
                y + (h - 10) / 2,
                Math.max(16, w - 12),
                10,
                tk.textPrimary,
                !tk.light,
                Alignment.Center);
        }
    }

    private static void drawAnnularWedge(int cx, int cy, int r0, int r1, double a0, double a1, int argb) {
        drawAnnularWedge(cx, cy, r0, r1, a0, a1, argb, 12);
    }

    static void drawBezelRing(int x, int y, int w, int h, V7ModuleSkinAssets.Tokens colors) {
        int radius = Math.min(w, h) / 2;
        if (radius < 6) return;
        int cx = x + w / 2;
        int cy = y + h / 2;
        drawAnnularWedge(cx, cy, radius - 4, radius, 0, Math.PI * 2, colors.outline, 64);
        drawAnnularWedge(cx, cy, radius - 3, radius - 1, Math.PI, Math.PI * 2, colors.bevelLight, 32);
        drawAnnularWedge(cx, cy, radius - 3, radius - 1, 0, Math.PI, colors.bevelDark, 32);
    }

    static void drawBezelCenter(int x, int y, int w, int h, V7ModuleSkinAssets.Tokens colors) {
        int radius = Math.min(w, h) / 2;
        if (radius < 4) return;
        int cx = x + w / 2;
        int cy = y + h / 2;
        drawAnnularWedge(cx, cy, radius - 1, radius, 0, Math.PI * 2, colors.outline, 48);
        drawAnnularWedge(cx, cy, radius - 3, radius - 1, 0, Math.PI * 2, colors.bevelLight, 48);
        drawAnnularWedge(cx, cy, 0, radius - 3, 0, Math.PI * 2, PixelDigitRenderer.darken(colors.bevelDark, .50f), 48);
    }

    private static void drawAnnularWedge(int cx, int cy, int r0, int r1, double a0, double a1, int argb, int segs) {
        float a = ((argb >>> 24) & 0xFF) / 255f;
        float r = ((argb >>> 16) & 0xFF) / 255f;
        float g = ((argb >>> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;
        GL11.glPushAttrib(GL11.GL_CURRENT_BIT | GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glColor4f(r, g, b, a);
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int i = 0; i <= segs; i++) {
                double ang = a0 + (a1 - a0) * (i / (double) segs);
                double cos = Math.cos(ang);
                double sin = Math.sin(ang);
                GL11.glVertex2d(cx + cos * r0, cy + sin * r0);
                GL11.glVertex2d(cx + cos * r1, cy + sin * r1);
            }
            GL11.glEnd();
        } finally {
            GL11.glColor4f(1f, 1f, 1f, 1f);
            GL11.glPopAttrib();
        }
    }

    /** Interactive widget wrapper for previewing/testing radial sector selection in the workbench. */
    public static final class RadialWheelWidget extends Widget<RadialWheelWidget> implements Interactable {

        private final UiSkin.Context skin;
        private final Supplier<List<Sector>> sectorsSupplier;
        private final IntSupplier selectedSupplier;
        private final IntConsumer onSelect;
        private final Supplier<String> guideSupplier;
        private int hoveredIndex = -1;

        public RadialWheelWidget(UiSkin.Context skin, String name, Supplier<List<Sector>> sectorsSupplier,
            IntSupplier selectedSupplier, IntConsumer onSelect, Supplier<String> guideSupplier) {
            this.skin = skin;
            this.sectorsSupplier = sectorsSupplier;
            this.selectedSupplier = selectedSupplier == null ? () -> -1 : selectedSupplier;
            this.onSelect = onSelect;
            this.guideSupplier = guideSupplier == null ? () -> "" : guideSupplier;
            name(name);
        }

        public int hoveredIndex() {
            return hoveredIndex;
        }

        private int hitSector(int localX, int localY) {
            List<Sector> list = sectorsSupplier.get();
            if (list == null || list.isEmpty()) return -1;
            int w = getArea().width;
            int h = getArea().height - 20;
            int outerR = Math.max(24, Math.min(w, h) / 2 - 4);
            int innerR = Math.max(12, outerR / 3);
            int cx = w / 2;
            int cy = h / 2 + 2;
            double dx = localX - cx;
            double dy = localY - cy;
            double dist = Math.hypot(dx, dy);
            if (dist < innerR || dist > outerR) return -1;
            int n = list.size();
            double step = (Math.PI * 2.0) / n;
            double ang = Math.atan2(dy, dx) + Math.PI / 2.0 + step / 2.0;
            while (ang < 0) ang += Math.PI * 2.0;
            while (ang >= Math.PI * 2.0) ang -= Math.PI * 2.0;
            return Math.min(n - 1, (int) Math.floor(ang / step));
        }

        @Override
        public Result onMousePressed(int mouseButton) {
            if (mouseButton != 0) return Result.IGNORE;
            int idx = hitSector(getContext().getMouseX() - getArea().x, getContext().getMouseY() - getArea().y);
            List<Sector> list = sectorsSupplier.get();
            if (idx >= 0 && list != null && idx < list.size() && list.get(idx).enabled) {
                Interactable.playButtonClickSound();
                if (onSelect != null) onSelect.accept(idx);
                return Result.SUCCESS;
            }
            return Result.IGNORE;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
            int w = getArea().width;
            int h = getArea().height;
            if (w < 64 || h < 72) return;
            if (isHovering()) {
                hoveredIndex = hitSector(context.getMouseX() - getArea().x, context.getMouseY() - getArea().y);
            } else {
                hoveredIndex = -1;
            }
            int wheelH = h - 20;
            int outerR = Math.max(24, Math.min(w, wheelH) / 2 - 4);
            int innerR = Math.max(12, outerR / 3);
            int cx = w / 2;
            int cy = wheelH / 2 + 2;
            paintWheel(
                context,
                skin,
                cx,
                cy,
                innerR,
                outerR,
                sectorsSupplier.get(),
                hoveredIndex,
                selectedSupplier.getAsInt(),
                "WHEEL",
                widgetTheme.getTheme());
            paintKeyGuideFrame(context, skin, 4, h - 18, w - 8, 16, guideSupplier.get(), widgetTheme.getTheme());
        }
    }
}
