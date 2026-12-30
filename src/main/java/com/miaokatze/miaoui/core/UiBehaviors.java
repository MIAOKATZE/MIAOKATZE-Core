// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaoui.core;

import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;

import net.minecraft.client.gui.FontRenderer;

import com.cleanroommc.modularui.api.GuiAxis;
import com.cleanroommc.modularui.api.layout.ILayoutWidget;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.text.TextRenderer;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.ScrollWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;

/** Orthogonal MUI2 behaviors and 2.3.9x fixes consolidated from CodeGT mods and GTNLLib lessons. */
public final class UiBehaviors {

    private UiBehaviors() {}

    /** Visible disabled state: unlike MUI2 setEnabled(false), keeps the control visible and swallows clicks. */
    public static final class Availability {

        private BooleanSupplier predicate = () -> true;

        public void set(BooleanSupplier predicate) {
            this.predicate = predicate == null ? () -> true : predicate;
        }

        public boolean isAvailable() {
            return predicate.getAsBoolean();
        }
    }

    /** Scroll wheel guard: disabled by default, only fires when enabled AND cursor hovers this widget. */
    public static final class HoverWheelStep {

        private boolean enabled;

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public boolean shouldHandle(boolean hovering, boolean available) {
            return enabled && hovering && available;
        }
    }

    /** Long-press repeat helper (250ms initial delay, 110ms repeat interval). */
    public static final class PressRepeat {

        private long pressedAt = -1L;
        private long lastFire = -1L;

        public void begin() {
            long now = UiClock.nowMs();
            pressedAt = now;
            lastFire = now;
        }

        public void end() {
            pressedAt = -1L;
            lastFire = -1L;
        }

        public boolean pollRepeat() {
            if (pressedAt < 0L) return false;
            long now = UiClock.nowMs();
            if (now - pressedAt < 250L) return false;
            if (now - lastFire >= 110L) {
                lastFire = now;
                return true;
            }
            return false;
        }
    }

    /** Places a child deterministically inside a top-down layout pass and cascades layout into nested containers. */
    public static void place(IWidget child, int x, int y, int width, int height) {
        if (child == null) return;
        int cw = Math.max(0, width);
        int ch = Math.max(0, height);
        child.getArea().rx = x;
        child.getArea().ry = y;
        child.getArea().width = cw;
        child.getArea().height = ch;
        IWidget parent = child.getParent();
        if (parent != null) {
            child.getArea().x = parent.getArea().x + x;
            child.getArea().y = parent.getArea().y + y;
        }
        child.resizer()
            .setPosResized(true, true);
        child.resizer()
            .setSizeResized(true, true);
        child.resizer()
            .setMarginPaddingApplied(true);
        cascadeLayout(child);
    }

    /** Propagates newly assigned parent bounds down through nested ResponsivePanes, Cards, Pages and custom layouts. */
    public static void cascadeLayout(IWidget node) {
        if (node == null) return;
        if (node instanceof TopDownLayout) {
            TopDownLayout td = (TopDownLayout) node;
            td.applyTopDownLayout(node.getArea().width, node.getArea().height);
            return;
        }
        if (node instanceof ParentWidget<?>) {
            ParentWidget<?> pw = (ParentWidget<?>) node;
            int w = pw.getArea().width;
            int h = pw.getArea().height;
            for (IWidget child : pw.getChildren()) {
                if (child instanceof TopDownLayout
                    || child instanceof com.miaokatze.miaoui.widget.MiaoNavigation.MiaoAnimatedPages) {
                    place(child, 0, 0, w, h);
                } else {
                    child.getArea().x = pw.getArea().x + child.getArea().rx;
                    child.getArea().y = pw.getArea().y + child.getArea().ry;
                }
            }
        }
    }

    public interface TopDownLayout {

        void applyTopDownLayout(int width, int height);
    }

    public static boolean isSized(IWidget widget) {
        return widget.resizer()
            .isWidthCalculated()
            && widget.resizer()
                .isHeightCalculated();
    }

    /**
     * Native MUI2 container invoking a clean top-down (width, height) layout callback cleanly at every nesting depth.
     */
    public static final class ResponsivePane extends ParentWidget<ResponsivePane>
        implements ILayoutWidget, TopDownLayout {

        private BiConsumer<Integer, Integer> layouter = (w, h) -> {};

        public ResponsivePane layout(BiConsumer<Integer, Integer> layouter) {
            this.layouter = layouter == null ? (w, h) -> {} : layouter;
            return this;
        }

        @Override
        public void applyTopDownLayout(int width, int height) {
            if (width > 0 && height > 0) {
                layouter.accept(width, height);
            }
        }

        @Override
        public boolean layoutWidgets() {
            if (!isSized(this)) return false;
            applyTopDownLayout(getArea().width, getArea().height);
            return true;
        }

        @Override
        public boolean postLayoutWidgets() {
            applyTopDownLayout(getArea().width, getArea().height);
            return true;
        }
    }

    /** Collapsing Flow fix: resizes full subtree when a child toggles visibility. */
    public static Flow collapsingFlow(GuiAxis axis) {
        return new Flow(axis) {

            @Override
            public void onChildChangeEnabled(IWidget child, boolean enabled) {
                super.onChildChangeEnabled(child, enabled);
                scheduleResize();
            }
        }.collapseDisabledChild(true);
    }

    /**
     * Crisp single-line text drawer preserving native 1.0f Minecraft pixel scale whenever possible
     * (avoiding fractional downscaling that shreds 1px CJK strokes; gracefully ellipses if too wide).
     */
    public static void drawFittedSingleLine(String text, int x, int y, int width, int height, int color, boolean shadow,
        Alignment alignment) {
        drawFittedSingleLine(text, x, y, width, height, color, shadow, alignment, true);
    }

    public static void drawFittedSingleLine(String text, int x, int y, int width, int height, int color, boolean shadow,
        Alignment alignment, boolean allowEllipsis) {
        if (text == null || text.isEmpty() || width <= 2 || height <= 2) return;
        String clean = text.replace('\n', ' ')
            .replace('\r', ' ');
        FontRenderer fr = TextRenderer.getFontRenderer();
        int availW = Math.max(4, width - (shadow ? 2 : 1));
        int strW = Math.max(1, fr.getStringWidth(clean));
        float scale = 1.0f;
        String display = clean;
        if (strW > availW) {
            // Preserve crisp 1.0f pixel strokes via clean ellipsis truncation unless box is tiny
            if (allowEllipsis && availW >= 18) {
                int ellW = fr.getStringWidth("..");
                String trimmed = fr.trimStringToWidth(clean, Math.max(2, availW - ellW));
                if (!trimmed.isEmpty()) {
                    display = trimmed + "..";
                } else {
                    scale = Math.max(0.5f, availW / (float) strW);
                }
            } else {
                float neededScale = availW / (float) strW;
                scale = allowEllipsis ? Math.max(0.5f, neededScale) : neededScale;
            }
        }
        TextRenderer renderer = new TextRenderer();
        renderer.setAlignment(alignment, width, height);
        renderer.setColor(color);
        renderer.setShadow(shadow);
        renderer.setScale(scale);
        renderer.setPos(x, y);
        renderer.drawSimple(display);
    }

    /** Crisp 1px 4-neighbor outlined text (ideal for bright energy progress bars and slot stack counts). */
    public static void drawOutlinedSingleLine(String text, int x, int y, int width, int height, int color,
        int outlineColor, Alignment alignment) {
        if (text == null || text.isEmpty() || width <= 2 || height <= 2) return;
        drawFittedSingleLine(text, x - 1, y, width, height, outlineColor, false, alignment);
        drawFittedSingleLine(text, x + 1, y, width, height, outlineColor, false, alignment);
        drawFittedSingleLine(text, x, y - 1, width, height, outlineColor, false, alignment);
        drawFittedSingleLine(text, x, y + 1, width, height, outlineColor, false, alignment);
        drawFittedSingleLine(text, x, y, width, height, color, false, alignment);
    }

    /** Fits large non-fullscreen panels inside smaller viewports while keeping hit-testing & clipping aligned. */
    public static <P extends ModularPanel> P fitInsideViewport(P panel, int margin) {
        panel.transform((widget, stack) -> {
            int pw = Math.max(
                1,
                widget.getParentArea()
                    .w());
            int ph = Math.max(
                1,
                widget.getParentArea()
                    .h());
            int w = Math.max(
                1,
                widget.getArea()
                    .w());
            int h = Math.max(
                1,
                widget.getArea()
                    .h());
            float scale = Math.max(
                0.25f,
                Math.min(
                    1f,
                    Math.min(Math.max(1, pw - margin * 2) / (float) w, Math.max(1, ph - margin * 2) / (float) h)));
            if (scale < 0.999f) {
                float cx = w * 0.5f;
                float cy = h * 0.5f;
                stack.translate(cx, cy);
                stack.scale(scale, scale);
                stack.translate(-cx, -cy);
            }
        });
        return panel;
    }

    /** Draws subtle recessed inner scroll-edge shadows matching MIAOKATZE-Core ScrollEdges aesthetics. */
    public static void drawScrollEdges(int x, int y, int width, int height, int shadeArgb, int borderArgb) {
        if (width < 4 || height < 4) return;
        int depth = Math.min(6, Math.max(2, height / 10));
        int transparent = shadeArgb & 0x00FFFFFF;
        GuiDraw.drawVerticalGradientRect(x + 1, y + 1, width - 2, depth, shadeArgb, transparent);
        GuiDraw.drawVerticalGradientRect(x + 1, y + height - depth - 1, width - 2, depth, transparent, shadeArgb);
        GuiDraw.drawBorderInsideXYWH(x, y, width, height, borderArgb);
    }

    /** Fixed-axis scroll viewport preventing dual-axis scrollbar mutual-lock in MUI2 2.3.9x. */
    public static class FixedScrollWidget extends ScrollWidget<FixedScrollWidget> {

        public FixedScrollWidget() {
            super(new com.cleanroommc.modularui.widget.scroll.VerticalScrollData());
            getScrollArea().getScrollY()
                .setScrollSpeed(18);
        }

        @Override
        public void postResize() {
            super.postResize();
            int maxY = 0;
            for (IWidget child : getChildren()) {
                if (!child.isEnabled()) continue;
                int bottom = child.getArea().ry + child.getArea().height + 4;
                if (bottom > maxY) maxY = bottom;
            }
            getScrollArea().getScrollY()
                .setScrollSize(Math.max(getArea().height, maxY));
            getScrollArea().getScrollY()
                .clamp(getScrollArea());
        }
    }

    /** Safe arithmetic expression parser (+ - * / parentheses, k/m suffixes) for MiaoNumberStepper. */
    public static double evaluateExpression(String raw) {
        if (raw == null || raw.trim()
            .isEmpty()) throw new IllegalArgumentException("empty");
        String cleaned = raw.trim()
            .replace("_", "")
            .replace(",", "")
            .toLowerCase();
        ExprParser parser = new ExprParser(cleaned);
        double value = parser.parseExpression();
        parser.skipSpaces();
        if (parser.pos != cleaned.length())
            throw new IllegalArgumentException("trailing: " + cleaned.substring(parser.pos));
        if (!Double.isFinite(value)) throw new IllegalArgumentException("non-finite");
        return value;
    }

    private static final class ExprParser {

        final String s;
        int pos;

        ExprParser(String s) {
            this.s = s;
        }

        void skipSpaces() {
            while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) pos++;
        }

        double parseExpression() {
            double v = parseTerm();
            while (true) {
                skipSpaces();
                if (match('+')) v += parseTerm();
                else if (match('-')) v -= parseTerm();
                else return v;
            }
        }

        double parseTerm() {
            double v = parseUnary();
            while (true) {
                skipSpaces();
                if (match('*')) v *= parseUnary();
                else if (match('/')) {
                    double d = parseUnary();
                    if (Math.abs(d) < 1e-12) throw new IllegalArgumentException("div0");
                    v /= d;
                } else return v;
            }
        }

        double parseUnary() {
            skipSpaces();
            if (match('+')) return parseUnary();
            if (match('-')) return -parseUnary();
            return parsePrimary();
        }

        double parsePrimary() {
            skipSpaces();
            if (match('(')) {
                double v = parseExpression();
                skipSpaces();
                if (!match(')')) throw new IllegalArgumentException("missing )");
                return v;
            }
            int start = pos;
            while (pos < s.length() && (Character.isDigit(s.charAt(pos)) || s.charAt(pos) == '.')) pos++;
            if (start == pos) throw new IllegalArgumentException("number expected");
            double v = Double.parseDouble(s.substring(start, pos));
            if (pos < s.length()) {
                char suffix = s.charAt(pos);
                if (suffix == 'k') {
                    v *= 1_000.0;
                    pos++;
                } else if (suffix == 'm') {
                    v *= 1_000_000.0;
                    pos++;
                }
            }
            return v;
        }

        boolean match(char expected) {
            if (pos < s.length() && s.charAt(pos) == expected) {
                pos++;
                return true;
            }
            return false;
        }
    }
}
