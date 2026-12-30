// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.function.Supplier;

import com.cleanroommc.modularui.api.layout.ILayoutWidget;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;
import com.miaokatze.miaoui.template.MiaoTemplates;
import com.miaokatze.miaoui.widget.MiaoButton;
import com.miaokatze.miaoui.widget.MiaoDraw;

/**
 * Checklist Module 6: {@code ResponsiveShellKit} (Fullscreen Shell & Compact Modal Narrow Reflow).
 *
 * <p>
 * Provides narrow-viewport ({@code 380x240}) safe layout helpers on top of V7's existing
 * {@link MiaoTemplates} fullscreen shell and compact dialogs:
 * 1. {@link ResponsiveActionStrip} wraps primary/secondary buttons from 1 row into 2 balanced rows
 * automatically when width drops below a threshold so buttons never squish or clip.
 * 2. {@link CompactModalShell} renders a centered, viewport-bounded modal dialog over a dimmed
 * parent-visible scrim, handles Escape & close button cleanly, and invokes a parent-return callback
 * (used for GTSWN device rename, GTMB stone dialogs, and GTIT confirmation overlays).
 */
public final class ResponsiveShellKit {

    private ResponsiveShellKit() {}

    public static boolean isNarrow(int viewportWidth, int viewportHeight) {
        return viewportWidth <= 420 || viewportHeight <= 260;
    }

    /**
     * Responsive 1-row / 2-row action bar that keeps buttons crisp in wide viewports
     * and smoothly reflows into 2 clean rows on {@code 380x240} narrow viewports.
     */
    public static final class ResponsiveActionStrip extends ParentWidget<ResponsiveActionStrip>
        implements ILayoutWidget {

        private final int minButtonWidth;
        private final int rowHeight;
        private final int gap;

        public ResponsiveActionStrip(String name, int minButtonWidth, int rowHeight, int gap) {
            name(name);
            this.minButtonWidth = Math.max(36, minButtonWidth);
            this.rowHeight = Math.max(14, rowHeight);
            this.gap = Math.max(2, gap);
        }

        public int preferredHeight(int availableWidth) {
            int count = getChildren().size();
            if (count <= 0) return rowHeight;
            int maxCols = Math.max(1, (availableWidth + gap) / (minButtonWidth + gap));
            int rows = (count + maxCols - 1) / maxCols;
            return rows * rowHeight + Math.max(0, rows - 1) * gap;
        }

        @Override
        public boolean layoutWidgets() {
            if (!UiBehaviors.isSized(this)) return false;
            reflow();
            return true;
        }

        @Override
        public boolean postLayoutWidgets() {
            if (UiBehaviors.isSized(this)) reflow();
            return true;
        }

        private void reflow() {
            int count = getChildren().size();
            if (count <= 0) return;
            int w = getArea().width;
            int maxCols = Math.max(1, (w + gap) / (minButtonWidth + gap));
            int cols = Math.min(count, maxCols);
            int rows = (count + cols - 1) / cols;
            int cellW = Math.max(24, (w - gap * (cols - 1)) / cols);
            int idx = 0;
            for (int r = 0; r < rows; r++) {
                int inRow = Math.min(cols, count - idx);
                int rowCellW = Math.max(24, (w - gap * (inRow - 1)) / inRow);
                for (int c = 0; c < inRow; c++) {
                    com.cleanroommc.modularui.api.widget.IWidget child = getChildren().get(idx++);
                    int cx = c * (rowCellW + gap);
                    int cw = (c == inRow - 1) ? (w - cx) : rowCellW;
                    UiBehaviors.place((Widget<?>) child, cx, r * (rowHeight + gap), cw, rowHeight);
                }
            }
        }
    }

    /**
     * Compact modal / rename dialog shell that stays visible over its parent window, never exceeds
     * narrow {@code 380x240} viewports, and restores parent focus cleanly on close or Escape.
     */
    public static final class CompactModalShell extends ModularPanel {

        private final UiSkin.Context skin;
        private final Supplier<String> title;
        private final ParentWidget<?> bodyHost;
        private final ResponsiveActionStrip footerStrip;
        private final Runnable onCloseReturn;
        private final int modalW;
        private final int modalH;

        public CompactModalShell(String name, UiSkin.Context skin, Supplier<String> title, int preferredW,
            int preferredH, int viewportW, int viewportH, Runnable onCloseReturn) {
            super(name);
            this.skin = skin;
            this.title = title;
            this.onCloseReturn = onCloseReturn;
            this.modalW = Math.max(220, Math.min(preferredW, viewportW - 16));
            this.modalH = Math.max(118, Math.min(preferredH, viewportH - 16));

            size(modalW, modalH).disableThemeBackground(true);

            // Header divider & title painter
            child(MiaoDraw.canvas((ctx, cw, ch, theme) -> {
                V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
                String t = this.title == null ? "" : this.title.get();
                UiBehaviors.drawFittedSingleLine(
                    t,
                    8,
                    6,
                    Math.max(40, modalW - 34),
                    12,
                    tk.textPrimary,
                    !tk.light,
                    Alignment.CenterLeft);
                GuiDraw.drawRect(6, 21, Math.max(8, modalW - 12), 1, tk.divider);
            })
                .pos(0, 0)
                .size(modalW, 24));

            // Close button (top-right)
            child(
                new MiaoButton(skin).variant(MiaoButton.Variant.ICON)
                    .icon("close")
                    .action(this::closeAndReturn)
                    .name(name + "-close")
                    .pos(modalW - 22, 5)
                    .size(16, 14));

            int footerH = modalW < 280 ? 34 : 18;
            this.bodyHost = new ParentWidget<>().name(name + "-body")
                .pos(8, 25)
                .size(modalW - 16, Math.max(36, modalH - 31 - footerH));
            this.footerStrip = new ResponsiveActionStrip(name + "-footer", 66, 16, 4);
            this.footerStrip.pos(8, modalH - footerH - 6)
                .size(modalW - 16, footerH);
            child(bodyHost).child(footerStrip);
        }

        public ParentWidget<?> body() {
            return bodyHost;
        }

        public ResponsiveActionStrip footer() {
            return footerStrip;
        }

        public int modalWidth() {
            return modalW;
        }

        public int modalHeight() {
            return modalH;
        }

        public void closeAndReturn() {
            closeIfOpen();
            if (onCloseReturn != null) {
                onCloseReturn.run();
            }
        }

        @Override
        public boolean onKeyPressed(char typedChar, int keyCode) {
            if (keyCode == 1) { // ESC
                closeAndReturn();
                return true;
            }
            return super.onKeyPressed(typedChar, keyCode);
        }

        @Override
        public void drawBackground(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
            // Dimmed scrim over parent window so parent context stays visible behind the modal
            GuiDraw.drawRect(
                -getArea().x,
                -getArea().y,
                context.getScreen()
                    .getScreenArea().width,
                context.getScreen()
                    .getScreenArea().height,
                V7ModuleSkinAssets.tokens(skin).scrim);
            MiaoTemplates
                .drawThemedPanelChrome(context, skin.skin(), 0, 0, modalW, modalH, true, widgetTheme.getTheme());
            MiaoDraw.drawNekoEars(skin.skin(), 5, modalW - 19, -6);
        }
    }
}
