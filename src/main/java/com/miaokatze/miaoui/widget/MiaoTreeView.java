// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaoui.widget;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.layout.ILayoutWidget;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetTheme;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.MiaoI18n;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * GTMB Blueprint Hierarchy & GTSR Node Directory Tree + Stateful Scrollable List (instantiating MiaoScrollList!):
 * 1. MiaoTreeView - Expandable/collapsible multi-level pixel tree with branch lines, icons & wheel scroll.
 * 2. MiaoStatefulList - Demonstrates Long Scrollable List (using MiaoNavigation.MiaoScrollList), Empty Guide State,
 * and No-Search-Result State with one-click filter reset.
 */
public final class MiaoTreeView {

    private MiaoTreeView() {}

    public static final class TreeNode {

        public final String id;
        public final String labelKey;
        public final String icon;
        public final List<TreeNode> children = new ArrayList<>();
        public boolean expanded = true;

        public TreeNode(String id, String labelKey, String icon) {
            this.id = id;
            this.labelKey = labelKey;
            this.icon = icon;
        }

        public TreeNode add(TreeNode child) {
            children.add(child);
            return this;
        }

        public boolean isFolder() {
            return !children.isEmpty();
        }
    }

    public static final class PixelTreeWidget extends Widget<PixelTreeWidget> implements Interactable {

        private static final int ROW_LEFT = 2;
        private static final int ROW_TOP = 3;
        private static final int ROW_HEIGHT = 14;
        private static final int SCROLLBAR_INSET = 5;

        private static final class FlatRow {

            private final TreeNode node;
            private final int depth;

            private FlatRow(TreeNode node, int depth) {
                this.node = node;
                this.depth = depth;
            }

            TreeNode node() {
                return node;
            }

            int depth() {
                return depth;
            }
        }

        private final UiSkin.Context skinCtx;
        private final List<TreeNode> roots;
        private final Consumer<TreeNode> onSelect;
        private String selectedId;
        private int scrollOffset;

        public PixelTreeWidget(UiSkin.Context skinCtx, List<TreeNode> roots, Consumer<TreeNode> onSelect) {
            this.skinCtx = skinCtx;
            this.roots = roots;
            this.onSelect = onSelect;
            if (!roots.isEmpty()) this.selectedId = roots.get(0).id;
        }

        private List<FlatRow> flatten() {
            List<FlatRow> out = new ArrayList<>();
            for (TreeNode r : roots) visit(r, 0, out);
            return out;
        }

        private void visit(TreeNode node, int depth, List<FlatRow> out) {
            out.add(new FlatRow(node, depth));
            if (node.isFolder() && node.expanded) {
                for (TreeNode c : node.children) visit(c, depth + 1, out);
            }
        }

        private int visibleRows() {
            return Math.max(0, (getArea().height - 2 * ROW_TOP) / ROW_HEIGHT);
        }

        private int visibleRowAt(ModularGuiContext context, int visible) {
            int x = context.getMouseX();
            int y = context.getMouseY() - ROW_TOP;
            if (x < ROW_LEFT || x >= getArea().width - SCROLLBAR_INSET || y < 0 || y >= visible * ROW_HEIGHT) return -1;
            return y / ROW_HEIGHT;
        }

        @Override
        public Result onMousePressed(int mouseButton) {
            if (mouseButton != 0) return Result.IGNORE;
            int visible = visibleRows();
            int row = visibleRowAt(getContext(), visible);
            if (row < 0) return Result.IGNORE;

            List<FlatRow> rows = flatten();
            scrollOffset = Math.min(Math.max(0, rows.size() - visible), scrollOffset);
            int index = scrollOffset + row;
            if (index >= rows.size()) return Result.IGNORE;

            TreeNode target = rows.get(index)
                .node();
            if (target.isFolder()) {
                target.expanded = !target.expanded;
            }
            selectedId = target.id;
            if (onSelect != null) onSelect.accept(target);
            return Result.SUCCESS;
        }

        @Override
        public boolean onMouseScroll(UpOrDown scrollDirection, int amount) {
            int visible = visibleRows();
            if (!isHovering() || visible == 0) return false;
            int maxScroll = Math.max(0, flatten().size() - visible);
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset + (scrollDirection == UpOrDown.UP ? -1 : 1)));
            return true;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            WidgetTheme theme = widgetThemeEntry.getTheme();
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;

            skin.surfaces()
                .inset()
                .draw(context, 0, 0, w, h, theme);
            List<FlatRow> rows = flatten();
            int visible = visibleRows();
            int maxScroll = Math.max(0, rows.size() - visible);
            scrollOffset = Math.min(maxScroll, scrollOffset);
            int hoveredRow = isHovering() ? visibleRowAt(context, visible) : -1;
            int rowWidth = w - SCROLLBAR_INSET - ROW_LEFT;

            for (int i = 0; i < visible && scrollOffset + i < rows.size(); i++) {
                FlatRow fr = rows.get(scrollOffset + i);
                TreeNode node = fr.node();
                int ry = ROW_TOP + i * ROW_HEIGHT;
                boolean sel = node.id.equals(selectedId);

                if (sel) {
                    GuiDraw.drawRect(ROW_LEFT, ry, rowWidth, ROW_HEIGHT, pal.rowSelected());
                    GuiDraw.drawRect(ROW_LEFT, ry + 1, 2, ROW_HEIGHT - 2, pal.textAccent());
                } else if (i == hoveredRow) {
                    GuiDraw.drawRect(ROW_LEFT, ry, rowWidth, ROW_HEIGHT, pal.rowHover());
                }

                int indent = 5 + fr.depth() * 10;
                if (fr.depth() > 0) {
                    // Chunky 2px pixel branch guide
                    GuiDraw.drawRect(indent - 6, ry, 1, ROW_HEIGHT / 2 + 1, pal.divider());
                    GuiDraw.drawRect(indent - 6, ry + ROW_HEIGHT / 2, 5, 1, pal.divider());
                }
                if (node.isFolder()) {
                    String chev = node.expanded ? "v" : ">";
                    UiBehaviors.drawFittedSingleLine(
                        chev,
                        indent,
                        ry,
                        8,
                        ROW_HEIGHT,
                        pal.textAccent(),
                        pal.textShadowOnSurface(),
                        Alignment.Center);
                    indent += 9;
                }
                MiaoDraw.drawTintedIcon(
                    skin,
                    context,
                    node.icon,
                    indent,
                    ry + 2,
                    10,
                    sel ? pal.iconTintAccent() : pal.iconTint(),
                    theme);
                UiBehaviors.drawFittedSingleLine(
                    MiaoI18n.tr(node.labelKey),
                    indent + 12,
                    ry,
                    Math.max(16, w - indent - 18),
                    ROW_HEIGHT,
                    sel ? pal.textTitle() : pal.textBody(),
                    pal.textShadowOnSurface(),
                    Alignment.CenterLeft);
            }
            if (visible > 0 && maxScroll > 0) {
                int trackH = h - 2 * ROW_TOP;
                GuiDraw.drawRect(w - SCROLLBAR_INSET, ROW_TOP, 3, trackH, 0x44000000);
                int thumbH = Math.max(8, (trackH * visible) / rows.size());
                int thumbY = ROW_TOP + ((trackH - thumbH) * scrollOffset) / maxScroll;
                GuiDraw.drawRect(w - SCROLLBAR_INSET, thumbY, 3, thumbH, pal.textAccent());
            }
        }
    }

    /**
     * Demonstrates MiaoNavigation.MiaoScrollList in 3 real GTNH states: Long List, Empty State, and No Search Matches!
     */
    public static final class MiaoStatefulList extends ParentWidget<MiaoStatefulList>
        implements ILayoutWidget, UiBehaviors.TopDownLayout {

        public enum ListMode {
            LONG_LIST,
            EMPTY,
            NO_MATCH
        }

        private final UiSkin.Context skinCtx;
        private final MiaoButton btnLong;
        private final MiaoButton btnEmpty;
        private final MiaoButton btnNoMatch;
        private final MiaoButton btnClearFilter;
        private final MiaoNavigation.MiaoScrollList scrollList;
        private ListMode mode = ListMode.LONG_LIST;
        private int selectedRow = 0;

        public MiaoStatefulList(UiSkin.Context skinCtx, Consumer<String> onSelect) {
            this.skinCtx = skinCtx;
            this.btnLong = new MiaoButton(skinCtx).variant(MiaoButton.Variant.PILL_TAG)
                .label(() -> MiaoI18n.tr("miaoui.list.mode_long"))
                .selectedIf(() -> mode == ListMode.LONG_LIST)
                .action(() -> setMode(ListMode.LONG_LIST))
                .name("list_mode_long");
            this.btnEmpty = new MiaoButton(skinCtx).variant(MiaoButton.Variant.PILL_TAG)
                .label(() -> MiaoI18n.tr("miaoui.list.mode_empty"))
                .selectedIf(() -> mode == ListMode.EMPTY)
                .action(() -> setMode(ListMode.EMPTY))
                .name("list_mode_empty");
            this.btnNoMatch = new MiaoButton(skinCtx).variant(MiaoButton.Variant.PILL_TAG)
                .label(() -> MiaoI18n.tr("miaoui.list.mode_nomatch"))
                .selectedIf(() -> mode == ListMode.NO_MATCH)
                .action(() -> setMode(ListMode.NO_MATCH))
                .name("list_mode_nomatch");
            this.btnClearFilter = new MiaoButton(skinCtx).variant(MiaoButton.Variant.PRIMARY)
                .icon("reset")
                .label(() -> MiaoI18n.tr("miaoui.list.clear_filter"))
                .action(() -> setMode(ListMode.LONG_LIST))
                .name("list_clear_filter_btn");

            this.scrollList = new MiaoNavigation.MiaoScrollList(skinCtx);
            this.scrollList.name("preset_scroll_list");
            for (int i = 0; i < 12; i++) {
                final int idx = i;
                MiaoButton row = new MiaoButton(skinCtx).variant(MiaoButton.Variant.ROW)
                    .icon(i % 2 == 0 ? "paper" : "gear")
                    .label(() -> MiaoI18n.tr("miaoui.list.row_item", idx + 1))
                    .selectedIf(() -> selectedRow == idx)
                    .action(() -> {
                        selectedRow = idx;
                        if (onSelect != null) onSelect.accept(MiaoI18n.tr("miaoui.list.row_item", idx + 1));
                    })
                    .name("scroll_row_" + idx);
                row.height(15);
                scrollList.addRow(row);
            }

            child(btnLong).child(btnEmpty)
                .child(btnNoMatch)
                .child(scrollList)
                .child(btnClearFilter);
            syncVisibility();
        }

        public void setMode(ListMode next) {
            this.mode = next;
            syncVisibility();
        }

        private void syncVisibility() {
            scrollList.setEnabled(mode == ListMode.LONG_LIST);
            btnClearFilter.setEnabled(mode == ListMode.NO_MATCH);
        }

        @Override
        public void applyTopDownLayout(int w, int h) {
            if (w < 80 || h < 48) return;
            int gap = 3;
            int bw = Math.max(24, (w - gap * 2) / 3);
            UiBehaviors.place(btnLong, 0, 0, bw, 13);
            UiBehaviors.place(btnEmpty, bw + gap, 0, bw, 13);
            UiBehaviors.place(btnNoMatch, (bw + gap) * 2, 0, Math.max(24, w - (bw + gap) * 2), 13);

            int bodyY = 16;
            int bodyH = Math.max(28, h - bodyY);
            UiBehaviors.place(scrollList, 0, bodyY, w, bodyH);
            int cbW = Math.min(82, Math.max(54, w - 20));
            UiBehaviors.place(btnClearFilter, (w - cbW) / 2, bodyY + Math.max(16, bodyH - 20), cbW, 15);
        }

        @Override
        public boolean layoutWidgets() {
            if (!UiBehaviors.isSized(this)) return false;
            applyTopDownLayout(getArea().width, getArea().height);
            return true;
        }

        @Override
        public boolean postLayoutWidgets() {
            applyTopDownLayout(getArea().width, getArea().height);
            return true;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            if (mode == ListMode.LONG_LIST) return;
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            int bodyY = 16;
            int bodyH = Math.max(28, h - bodyY);
            skin.surfaces()
                .inset()
                .draw(context, 0, bodyY, w, bodyH, widgetThemeEntry.getTheme());

            String titleKey = mode == ListMode.EMPTY ? "miaoui.list.empty_title" : "miaoui.list.nomatch_title";
            String hintKey = mode == ListMode.EMPTY ? "miaoui.list.empty_hint" : "miaoui.list.nomatch_hint";
            UiBehaviors.drawFittedSingleLine(
                MiaoI18n.tr(titleKey),
                6,
                bodyY + 5,
                w - 12,
                10,
                pal.textTitle(),
                pal.textShadowOnSurface(),
                Alignment.Center);
            UiBehaviors.drawFittedSingleLine(
                MiaoI18n.tr(hintKey),
                6,
                bodyY + 16,
                w - 12,
                10,
                pal.textMuted(),
                pal.textShadowOnSurface(),
                Alignment.Center);
        }
    }
}
