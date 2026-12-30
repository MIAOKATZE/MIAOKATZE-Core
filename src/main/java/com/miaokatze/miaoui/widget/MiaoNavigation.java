// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaoui.widget;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.UITexture;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetTheme;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.StringValue;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widget.sizer.Area;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.miaokatze.miaoui.core.Motion;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.core.UiClock;
import com.miaokatze.miaoui.fx.UiShaders;
import com.miaokatze.miaoui.skin.UiSkin;

import codegt.mui2.v7.modules.V7ModuleSkinAssets;

/**
 * V2 Diegetic Minecraft navigation components:
 * 1. MiaoFolderTabs: physical protruding top folder tabs that fuse into the panel top bezel when active.
 * 2. MiaoSideBookmarks: physical protruding right-edge material tabs (each rendered with its own skin texture).
 * 3. MiaoAnimatedPages: smooth directional slide + pixel-stepped sheen transition.
 * 4. MiaoTextField & MiaoScrollList: skin-aware recessed inputs and scroll containers.
 */
public final class MiaoNavigation {

    private MiaoNavigation() {}

    /** Physical protruding Minecraft top folder tabs with smooth sliding pixel-stepped glow crest. */
    public static final class MiaoFolderTabs extends ParentWidget<MiaoFolderTabs>
        implements com.cleanroommc.modularui.api.layout.ILayoutWidget, UiBehaviors.TopDownLayout {

        private final UiSkin.Context skinCtx;
        private final IntSupplier activeGetter;
        private final IntConsumer activeSetter;
        private final List<FolderTab> tabs = new ArrayList<>();
        private final Motion.AnimatedFloat indicatorPos;

        public MiaoFolderTabs(UiSkin.Context skinCtx, IntSupplier activeGetter, IntConsumer activeSetter) {
            this.skinCtx = skinCtx;
            this.activeGetter = activeGetter;
            this.activeSetter = activeSetter;
            this.indicatorPos = new Motion.AnimatedFloat(activeGetter.getAsInt(), 65f);
        }

        public MiaoFolderTabs addTab(String widgetName, String label, String icon) {
            return addTab(widgetName, () -> label, icon);
        }

        public MiaoFolderTabs addTab(String widgetName, java.util.function.Supplier<String> label, String icon) {
            int idx = tabs.size();
            FolderTab tab = new FolderTab(skinCtx, label, icon, () -> activeGetter.getAsInt() == idx, () -> {
                activeSetter.accept(idx);
                indicatorPos.setTarget(idx);
            });
            if (widgetName != null && !widgetName.isEmpty()) tab.name(widgetName);
            tabs.add(tab);
            child(tab);
            return this;
        }

        @Override
        public void applyTopDownLayout(int w, int h) {
            int count = tabs.size();
            if (count == 0 || w <= 8 || h <= 8) return;
            int gap = count >= 7 ? 1 : 2;
            int each = (w - gap * (count - 1)) / count;
            for (int i = 0; i < count; i++) {
                int x = i * (each + gap);
                int tw = (i == count - 1) ? w - x : each;
                UiBehaviors.place(tabs.get(i), x, 0, tw, h);
            }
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
        public void drawOverlay(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            int count = tabs.size();
            if (count == 0) return;
            int active = Math.max(0, Math.min(count - 1, activeGetter.getAsInt()));
            indicatorPos.setTarget(active);
            float pos = Math.max(0, Math.min(count - 1, indicatorPos.sample()));
            int fromIndex = (int) pos;
            Area from = tabs.get(fromIndex)
                .getArea();
            Area to = tabs.get(Math.min(count - 1, fromIndex + 1))
                .getArea();
            float fraction = pos - fromIndex;
            int ix = from.rx + Math.round((to.rx - from.rx) * fraction) + 4;
            int width = from.width + Math.round((to.width - from.width) * fraction) - 8;
            UiShaders.drawTabIndicator(ix, 2, width, 2, true, skinCtx.skin());
        }

        private static final class FolderTab extends Widget<FolderTab> implements Interactable {

            private final UiSkin.Context skinCtx;
            private final java.util.function.Supplier<String> label;
            private final String icon;
            private final java.util.function.BooleanSupplier selected;
            private final Runnable onClick;
            private final Motion.AnimatedFloat hoverAnim = new Motion.AnimatedFloat(0f, 70f);

            FolderTab(UiSkin.Context skinCtx, java.util.function.Supplier<String> label, String icon,
                java.util.function.BooleanSupplier selected, Runnable onClick) {
                this.skinCtx = skinCtx;
                this.label = label;
                this.icon = icon;
                this.selected = selected;
                this.onClick = onClick;
            }

            @Override
            public Result onMousePressed(int mouseButton) {
                if (mouseButton != 0) return Result.IGNORE;
                onClick.run();
                return Result.SUCCESS;
            }

            @Override
            public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
                WidgetTheme theme = widgetThemeEntry.getTheme();
                UiSkin skin = skinCtx.skin();
                UiSkin.UiPalette pal = skin.palette();
                int w = getArea().width;
                int h = getArea().height;
                boolean sel = selected.getAsBoolean();
                boolean hov = isHovering();
                hoverAnim.setTarget(hov ? 1f : 0f);
                float hv = hoverAnim.sample();

                int topOffset = sel ? 0 : 3;
                int drawH = sel ? h + 3 : h - 3; // Active tab merges 3px down into the panel top bezel!
                UITexture tex = sel ? skin.surfaces()
                    .tabActive()
                    : skin.surfaces()
                        .tabInactive();
                tex.draw(context, 0, topOffset, w, drawH, theme);
                if (hv > 0.04f && !sel) {
                    UiShaders.drawButtonSheen(0, topOffset, w, drawH, hv * 0.75f, 0f, false, skin);
                }

                int textCol = sel ? pal.textTitle() : pal.textLabel();
                int iconCol = sel ? pal.iconTintAccent() : pal.iconTint();
                boolean shadow = pal.textShadowOnSurface();
                int contentY = topOffset + 1;
                int contentH = Math.max(10, h - topOffset - 2);
                String txt = label.get();
                if (icon != null && !icon.isEmpty() && w >= 40) {
                    MiaoDraw.drawTintedIcon(skin, context, icon, 3, contentY + (contentH - 10) / 2, 10, iconCol, theme);
                    UiBehaviors.drawFittedSingleLine(
                        txt,
                        14,
                        contentY,
                        Math.max(8, w - 16),
                        contentH,
                        textCol,
                        shadow,
                        Alignment.CenterLeft,
                        false);
                } else {
                    UiBehaviors.drawFittedSingleLine(
                        txt,
                        2,
                        contentY,
                        Math.max(8, w - 4),
                        contentH,
                        textCol,
                        shadow,
                        Alignment.Center,
                        false);
                }
            }
        }
    }

    /**
     * Physical right-edge protruding material bookmark tabs for the 5 skins.
     * Each bookmark renders its OWN skin's side_tab texture and ink so all 5 materials peek out tactilely!
     */
    public static final class MiaoSideBookmarks extends ParentWidget<MiaoSideBookmarks>
        implements com.cleanroommc.modularui.api.layout.ILayoutWidget, UiBehaviors.TopDownLayout {

        private final UiSkin.Context activeCtx;
        private final List<BookmarkTab> bookmarks = new ArrayList<>();

        public MiaoSideBookmarks(UiSkin.Context activeCtx) {
            this.activeCtx = activeCtx;
        }

        public MiaoSideBookmarks addSkinBookmark(String widgetName, UiSkin sampleSkin, String icon, Runnable onSelect) {
            BookmarkTab tab = new BookmarkTab(activeCtx, sampleSkin, icon, onSelect);
            if (widgetName != null && !widgetName.isEmpty()) tab.name(widgetName);
            bookmarks.add(tab);
            child(tab);
            return this;
        }

        @Override
        public void applyTopDownLayout(int w, int h) {
            int count = bookmarks.size();
            if (count == 0 || w <= 8 || h <= 8) return;
            int gap = 3;
            int each = Math.min(34, Math.max(22, (h - gap * (count - 1)) / count));
            for (int i = 0; i < count; i++) {
                UiBehaviors.place(bookmarks.get(i), 0, i * (each + gap), w, each);
            }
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

        private static final class BookmarkTab extends Widget<BookmarkTab> implements Interactable {

            private final UiSkin.Context activeCtx;
            private final UiSkin sampleSkin;
            private final String icon;
            private final Runnable onSelect;
            private final Motion.AnimatedFloat hoverAnim = new Motion.AnimatedFloat(0f, 70f);

            BookmarkTab(UiSkin.Context activeCtx, UiSkin sampleSkin, String icon, Runnable onSelect) {
                this.activeCtx = activeCtx;
                this.sampleSkin = sampleSkin;
                this.icon = icon;
                this.onSelect = onSelect;
            }

            @Override
            public Result onMousePressed(int mouseButton) {
                if (mouseButton != 0) return Result.IGNORE;
                if (onSelect != null) onSelect.run();
                return Result.SUCCESS;
            }

            @Override
            public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
                WidgetTheme theme = widgetThemeEntry.getTheme();
                boolean active = activeCtx.skin() == sampleSkin;
                boolean hov = isHovering();
                hoverAnim.setTarget(hov ? 1f : 0f);
                float hv = hoverAnim.sample();

                int w = getArea().width;
                int h = getArea().height;
                UiSkin.UiPalette pal = sampleSkin.palette();
                int drawX = active ? -3 : 0; // Active bookmark fuses 3px into the panel right wall!
                int drawW = active ? w + 3 : Math.max(16, w - 3);
                UITexture tex = active ? sampleSkin.surfaces()
                    .sideTabActive()
                    : sampleSkin.surfaces()
                        .sideTabInactive();
                tex.draw(context, drawX, 0, drawW, h, theme);

                if (active) {
                    UiShaders.drawTabIndicator(w - 4, 4, 2, Math.max(6, h - 8), false, sampleSkin);
                } else if (hv > 0.04f) {
                    UiShaders.drawButtonSheen(drawX, 0, drawW, h, hv * 0.7f, 0f, false, sampleSkin);
                }

                int textCol = active ? pal.textTitle() : pal.textBody();
                int iconCol = active ? pal.iconTintAccent() : pal.iconTint();
                int innerLeft = active ? 2 : 3;
                int innerW = Math.max(10, drawW - (active ? 8 : 6));
                String bmKey = "miaoui.skin." + sampleSkin.id();
                String bmLabel = com.miaokatze.miaoui.core.MiaoI18n.tr(bmKey);
                if (bmLabel == null || bmLabel.equals(bmKey)) {
                    bmLabel = sampleSkin.decor()
                        .shortBookmarkLabel();
                }
                if (h >= 28 && icon != null && !icon.isEmpty()) {
                    MiaoDraw.drawTintedIcon(
                        sampleSkin,
                        context,
                        icon,
                        innerLeft + (innerW - 10) / 2,
                        3,
                        10,
                        iconCol,
                        theme);
                    UiBehaviors.drawFittedSingleLine(
                        bmLabel,
                        innerLeft,
                        14,
                        innerW,
                        Math.max(10, h - 16),
                        textCol,
                        pal.textShadowOnSurface(),
                        Alignment.Center,
                        false);
                } else {
                    UiBehaviors.drawFittedSingleLine(
                        bmLabel,
                        innerLeft,
                        0,
                        innerW,
                        h,
                        textCol,
                        pal.textShadowOnSurface(),
                        Alignment.Center,
                        false);
                }
            }
        }
    }

    /** Multi-page container with directional smooth slide + pixel-stepped sheen transition on every tab switch. */
    public static final class MiaoAnimatedPages extends ParentWidget<MiaoAnimatedPages>
        implements UiBehaviors.TopDownLayout {

        private final UiSkin.Context skinCtx;
        private final List<IWidget> pages = new ArrayList<>();
        private int currentPage;
        private int direction = 1;
        private long switchMs = -10_000L;

        public MiaoAnimatedPages(UiSkin.Context skinCtx) {
            this.skinCtx = skinCtx;
        }

        public MiaoAnimatedPages addPage(IWidget page) {
            int idx = pages.size();
            pages.add(page);
            page.setEnabled(idx == currentPage);
            child(page);
            return this;
        }

        public int currentPage() {
            return currentPage;
        }

        public void setPage(int next) {
            if (next < 0 || next >= pages.size() || next == currentPage) return;
            direction = next > currentPage ? 1 : -1;
            currentPage = next;
            switchMs = UiClock.nowMs();
            for (int i = 0; i < pages.size(); i++) {
                pages.get(i)
                    .setEnabled(i == currentPage);
            }
            applyTopDownLayout(getArea().width, getArea().height);
            scheduleResize();
        }

        @Override
        public void applyTopDownLayout(int width, int height) {
            if (width <= 0 || height <= 0) return;
            for (IWidget page : pages) {
                UiBehaviors.place(page, 0, 0, width, height);
            }
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
            long elapsed = Math.max(0L, UiClock.nowMs() - switchMs);
            float duration = 220f / Math.max(0.25f, UiClock.motionSpeed());
            float progress = Motion.clamp01(elapsed / duration);
            if (progress < 0.999f) {
                float eased = Motion.easeOutCubic(progress);
                // Pixel-snapped horizontal slide matching top folder tabs!
                float slideX = Math.round((1f - eased) * 12f * direction);
                GL11.glPushMatrix();
                GL11.glTranslatef(slideX, 0f, 0f);
                super.draw(context, widgetTheme);
                GL11.glPopMatrix();
                int w = getArea().width;
                int sweepW = Math.max(12, Math.round(w * (0.25f + 0.75f * eased)));
                int sweepX = (w - sweepW) / 2;
                UiShaders.drawTabIndicator(sweepX, 0, sweepW, 2, true, skinCtx.skin());
            } else {
                super.draw(context, widgetTheme);
            }
        }
    }

    /** Skin-aware recessed Minecraft text field with pixel-pulse focus glow and dynamic ink sync. */
    public static final class MiaoTextField extends TextFieldWidget {

        private final UiSkin.Context skinCtx;
        private final StringValue backing;
        private final Motion.AnimatedFloat focusAnim = new Motion.AnimatedFloat(0f, 65f);
        private boolean suppressCallback;
        private String lastDispatched = "";

        public MiaoTextField(UiSkin.Context skinCtx, String initial, String hint, Consumer<String> onChange) {
            this.skinCtx = skinCtx;
            String initText = initial == null ? "" : initial;
            this.lastDispatched = initText;
            this.backing = new StringValue(initText);
            value(backing);
            hintText(hint == null ? "" : hint);
            height(18);
            autoUpdateOnChange(true);
            disableHoverBackground();
            if (onChange != null) {
                backing.setStringValue(initText);
                onUpdateListener(widget -> {
                    if (!suppressCallback) {
                        String cur = getText();
                        if (!cur.equals(lastDispatched)) {
                            lastDispatched = cur;
                            onChange.accept(cur);
                        }
                    }
                });
            }
            background((context, x, y, w, h, theme) -> {
                UiSkin skin = skinCtx.skin();
                boolean focused = isFocused();
                focusAnim.setTarget(focused ? 1f : 0f);
                float fv = focusAnim.sample();
                (focused ? skin.surfaces()
                    .inputFocus()
                    : skin.surfaces()
                        .input()).draw(context, x, y, w, h, theme);
                if (fv > 0.03f) {
                    UiShaders.drawGlowBorder(x, y, w, h, 1.0f, fv * 0.9f, skin);
                }
            });
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
            UiSkin.UiPalette pal = skinCtx.skin()
                .palette();
            setTextColor(pal.textTitle());
            hintColor(pal.textMuted());
            setMarkedColor(pal.rowSelected());
            super.draw(context, widgetTheme);
        }

        public void setTextSilent(String text) {
            suppressCallback = true;
            try {
                lastDispatched = text == null ? "" : text;
                setText(lastDispatched);
            } finally {
                suppressCallback = false;
            }
        }
    }

    /** Recessed vertical scroll list combining FixedScrollWidget with themed inner scroll-edge shadows. */
    public static final class MiaoScrollList extends UiBehaviors.FixedScrollWidget
        implements UiBehaviors.TopDownLayout {

        private final UiSkin.Context skinCtx;

        public MiaoScrollList(UiSkin.Context skinCtx) {
            this.skinCtx = skinCtx;
        }

        public MiaoScrollList addRow(IWidget row) {
            if (row != null) child(row);
            return this;
        }

        @Override
        public void applyTopDownLayout(int width, int height) {
            if (width <= 16) return;
            int rowW = Math.max(40, width - 12);
            int y = 3;
            for (IWidget child : getChildren()) {
                int rh = Math.max(16, child.getArea().height);
                UiBehaviors.place(child, 3, y, rowW, rh);
                y += rh + 2;
            }
            postResize();
        }

        @Override
        public void drawBackground(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            WidgetTheme widgetTheme = widgetThemeEntry.getTheme();
            UiSkin skin = skinCtx.skin();
            getScrollArea().getScrollY()
                .texture(
                    skin.surfaces()
                        .scrollbarThumb());
            skin.surfaces()
                .inset()
                .draw(context, 0, 0, getArea().width, getArea().height, widgetTheme);
        }

        @Override
        public void drawOverlay(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
            super.drawOverlay(context, widgetTheme);
            if (skinCtx.skin()
                .isV8()) return;
            UiSkin.UiPalette pal = skinCtx.skin()
                .palette();
            UiBehaviors.drawScrollEdges(0, 0, getArea().width, getArea().height, pal.scrollShade(), pal.scrollBorder());
        }

        @Override
        public void postDraw(ModularGuiContext context, boolean transformed) {
            if (!skinCtx.skin()
                .isV8()) {
                super.postDraw(context, transformed);
                return;
            }
            int oldTrack = getScrollArea().getScrollBarBackgroundColor();
            boolean oldShadows = isShowScrollShadows();
            getScrollArea().setScrollBarBackgroundColor(V7ModuleSkinAssets.tokens(skinCtx).insetBg);
            showScrollShadows(false);
            try {
                super.postDraw(context, transformed);
            } finally {
                getScrollArea().setScrollBarBackgroundColor(oldTrack);
                showScrollShadows(oldShadows);
            }
        }
    }
}
