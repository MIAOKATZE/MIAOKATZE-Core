// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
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
import com.miaokatze.miaoui.widget.MiaoButton;

/**
 * Checklist Module 1: {@code NativeCanvasPane} (Revised & Expanded).
 *
 * <p>
 * Wraps an external host-owned native viewport (MiaoVision room/cat, GTMB blueprint voxel scene,
 * GTUDK structure/effect FBO, GTSR node graph) in a 5-skin chunky pixel frame while keeping mouse
 * coordinates, drag, scroll wheel, and keyboard focus untouched for the inner viewport.
 *
 * <p>
 * Additions over the initial adaptation draft:
 * 1. Narrow-viewport toolbar collapse toggle so {@code 380x240} screens maximize viewport area.
 * 2. Optional {@link ParentScreenReturn} bridge to return cleanly to a parent {@link GuiScreen}
 * or {@link ModularPanel} on close / Escape without leaking focus.
 * 3. Optional title badge & viewport bounds reporter for host FBO/scissor synchronization.
 */
public final class NativeCanvasPane extends ParentWidget<NativeCanvasPane> implements ILayoutWidget {

    /** Callback contract for returning from a sub-viewport or nested dialog to its parent screen/panel. */
    public interface ParentScreenReturn {

        void returnToParent();

        static ParentScreenReturn toGuiScreen(final GuiScreen parent) {
            return new ParentScreenReturn() {

                @Override
                public void returnToParent() {
                    Minecraft mc = Minecraft.getMinecraft();
                    if (mc != null) {
                        mc.displayGuiScreen(parent);
                    }
                }
            };
        }

        static ParentScreenReturn closeModalToParent(final ModularPanel modal, final Runnable onParentResumed) {
            return new ParentScreenReturn() {

                @Override
                public void returnToParent() {
                    if (modal != null) modal.closeIfOpen();
                    if (onParentResumed != null) onParentResumed.run();
                }
            };
        }
    }

    /** Host hook receiving the exact logical viewport rect inside the canvas frame after layout. */
    public interface ViewportBoundsListener {

        void onViewportBounds(int x, int y, int width, int height);
    }

    private final UiSkin.Context skin;
    private final Widget<?> viewport;
    private final Widget<?> toolbar;
    private final int toolbarHeight;
    private final int framePadding;
    private Supplier<String> titleSupplier;
    private boolean toolbarCollapsible = true;
    private boolean toolbarCollapsed = false;
    private int narrowCollapseThreshold = 260;
    private boolean autoCollapseInNarrow = true;
    private boolean userToggledCollapse = false;
    private ParentScreenReturn parentReturn;
    private ViewportBoundsListener boundsListener;
    private MiaoButton collapseButton;
    private MiaoButton backButton;
    private EmptyHint emptyHint;

    public NativeCanvasPane(UiSkin.Context skin, String name, Widget<?> viewport) {
        this(skin, name, viewport, null, 0);
    }

    public NativeCanvasPane(UiSkin.Context skin, String name, Widget<?> viewport, Widget<?> toolbar,
        int toolbarHeight) {
        this.skin = skin;
        this.viewport = viewport;
        this.toolbar = toolbar;
        this.toolbarHeight = toolbar == null ? 0 : Math.max(14, toolbarHeight);
        this.framePadding = 4;
        name(name);
        if (toolbar != null) {
            child(toolbar);
        }
        child(viewport);
    }

    public NativeCanvasPane title(Supplier<String> titleSupplier) {
        this.titleSupplier = titleSupplier;
        return this;
    }

    public NativeCanvasPane toolbarCollapsible(boolean collapsible) {
        this.toolbarCollapsible = collapsible;
        ensureHeaderButtons();
        return this;
    }

    public NativeCanvasPane autoCollapseBelow(int widthThreshold) {
        this.narrowCollapseThreshold = Math.max(80, widthThreshold);
        this.autoCollapseInNarrow = true;
        return this;
    }

    public NativeCanvasPane toolbarCollapsed(boolean collapsed) {
        this.toolbarCollapsed = collapsed;
        this.userToggledCollapse = true;
        return this;
    }

    public boolean isToolbarCollapsed() {
        return toolbarCollapsed;
    }

    public NativeCanvasPane parentReturn(ParentScreenReturn parentReturn, final Supplier<String> label) {
        this.parentReturn = parentReturn;
        if (parentReturn != null && backButton == null) {
            backButton = new MiaoButton(skin).variant(MiaoButton.Variant.ICON)
                .icon("arrow_left")
                .action(new Runnable() {

                    @Override
                    public void run() {
                        NativeCanvasPane.this.parentReturn.returnToParent();
                    }
                })
                .name(getName() + "-back");
            if (label != null) {
                backButton.tooltip(t -> t.addLine(IKey.dynamic(label)));
            }
            child(backButton);
        }
        return this;
    }

    public NativeCanvasPane onViewportBounds(ViewportBoundsListener listener) {
        this.boundsListener = listener;
        return this;
    }

    /** Place a passive hint over an empty native scene. Picking and camera gestures still reach the viewport. */
    public NativeCanvasPane emptyHint(BooleanSupplier visible, IDrawable emblem, Supplier<String> title,
        Supplier<String> nextStep) {
        if (emptyHint != null) remove(emptyHint);
        emptyHint = new EmptyHint(emblem, title, nextStep);
        emptyHint.name(getName() + "-empty")
            .setEnabledIf(ignored -> visible.getAsBoolean());
        child(emptyHint);
        return this;
    }

    private final class EmptyHint extends Widget<EmptyHint> {

        private final IDrawable emblem;
        private final Supplier<String> title, nextStep;

        EmptyHint(IDrawable emblem, Supplier<String> title, Supplier<String> nextStep) {
            this.emblem = emblem;
            this.title = title;
            this.nextStep = nextStep;
        }

        @Override
        public boolean canClickThrough() {
            return true;
        }

        @Override
        public boolean canHoverThrough() {
            return true;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> theme) {
            int w = getArea().width, h = getArea().height;
            if (w < 90 || h < 32) return;
            V7ModuleSkinAssets.Tokens colors = V7ModuleSkinAssets.tokens(skin);
            V7ModuleSkinAssets.drawChunkyFrame(0, 0, w, h, colors.outline, colors.bevelLight, colors.insetBg);
            GuiDraw.drawRect(3, 3, 2, h - 6, colors.accent);
            if (emblem != null) emblem.draw(context, 9, (h - 14) / 2, 14, 14, theme.getTheme());
            int left = emblem == null ? 9 : 28;
            UiBehaviors.drawFittedSingleLine(
                title.get(),
                left,
                3,
                w - left - 5,
                14,
                colors.textPrimary,
                !colors.light,
                Alignment.CenterLeft);
            UiBehaviors.drawFittedSingleLine(
                nextStep.get(),
                left,
                18,
                w - left - 5,
                12,
                colors.textMuted,
                !colors.light,
                Alignment.CenterLeft);
        }
    }

    public Widget<?> viewport() {
        return viewport;
    }

    public Widget<?> toolbar() {
        return toolbar;
    }

    public boolean invokeParentReturn() {
        if (parentReturn == null) return false;
        parentReturn.returnToParent();
        return true;
    }

    private void ensureHeaderButtons() {
        if (toolbar != null && toolbarCollapsible && collapseButton == null) {
            collapseButton = new MiaoButton(skin).variant(MiaoButton.Variant.ICON)
                .icon("compact")
                .action(new Runnable() {

                    @Override
                    public void run() {
                        userToggledCollapse = true;
                        toolbarCollapsed = !toolbarCollapsed;
                        applyBounds();
                    }
                })
                .name(getName() + "-toolbar-toggle");
            collapseButton.tooltip(
                t -> t.addLine(
                    IKey.dynamic(() -> toolbarCollapsed ? "展开工具栏 / Expand Toolbar" : "折叠工具栏 / Collapse Toolbar")));
            child(collapseButton);
        }
    }

    @Override
    public boolean layoutWidgets() {
        if (!UiBehaviors.isSized(this)) return false;
        applyBounds();
        return true;
    }

    @Override
    public boolean postLayoutWidgets() {
        if (UiBehaviors.isSized(this)) {
            applyBounds();
        }
        return true;
    }

    private void applyBounds() {
        ensureHeaderButtons();
        int w = getArea().width;
        int h = getArea().height;
        if (w < 16 || h < 16) return;

        if (toolbar != null && toolbarCollapsible && autoCollapseInNarrow && !userToggledCollapse) {
            toolbarCollapsed = (w < narrowCollapseThreshold && h < 150);
        }

        int pad = framePadding;
        int innerW = Math.max(8, w - pad * 2);
        int topY = pad;

        boolean hasHeaderRow = (titleSupplier != null || backButton != null || (toolbar != null && toolbarCollapsible));
        int headerH = 0;
        if (hasHeaderRow && (titleSupplier != null || backButton != null || toolbarCollapsed)) {
            headerH = 15;
            int rightCursor = w - pad;
            if (collapseButton != null) {
                collapseButton.setEnabled(true);
                UiBehaviors.place(collapseButton, rightCursor - 15, topY, 15, 14);
                rightCursor -= 17;
            }
            if (backButton != null) {
                backButton.setEnabled(true);
                UiBehaviors.place(backButton, pad, topY, 15, 14);
            }
            topY += headerH + 2;
        } else {
            if (collapseButton != null) {
                collapseButton.setEnabled(toolbar != null && toolbarCollapsible);
                if (toolbar != null && toolbarCollapsible) {
                    UiBehaviors.place(collapseButton, w - pad - 15, topY, 15, 14);
                }
            }
            if (backButton != null) {
                backButton.setEnabled(false);
            }
        }

        if (toolbar != null) {
            if (toolbarCollapsed) {
                toolbar.setEnabled(false);
            } else {
                toolbar.setEnabled(true);
                int tbW = (collapseButton != null && headerH == 0) ? Math.max(20, innerW - 18) : innerW;
                UiBehaviors.place(toolbar, pad, topY, tbW, toolbarHeight);
                if (toolbar instanceof ILayoutWidget) {
                    ((ILayoutWidget) toolbar).layoutWidgets();
                }
                topY += toolbarHeight + 2;
            }
        }

        int viewH = Math.max(12, h - topY - pad);
        UiBehaviors.place(viewport, pad, topY, innerW, viewH);
        if (emptyHint != null) {
            int hintW = Math.min(228, Math.max(1, innerW - 10));
            UiBehaviors.place(
                emptyHint,
                pad + (innerW - hintW) / 2,
                topY + Math.max(1, (viewH - 34) / 2),
                hintW,
                Math.min(34, viewH));
        }
        if (boundsListener != null) {
            boundsListener.onViewportBounds(getArea().x + pad, getArea().y + topY, innerW, viewH);
        }
    }

    @Override
    public void drawBackground(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        V7ModuleSkinAssets.SkinSet assets = V7ModuleSkinAssets.of(skin);

        GuiDraw.drawRect(2, 2, Math.max(2, w - 4), Math.max(2, h - 4), tk.insetBg);
        assets.canvasFrame.draw(context, 0, 0, w, h, widgetTheme.getTheme());

        if (titleSupplier != null) {
            String title = titleSupplier.get();
            if (title != null && !title.isEmpty()) {
                int tx = backButton != null && backButton.isEnabled() ? 22 : 6;
                int tw = Math.max(24, w - tx - (collapseButton != null && collapseButton.isEnabled() ? 24 : 8));
                UiBehaviors.drawFittedSingleLine(title, tx, 5, tw, 12, tk.textPrimary, !tk.light, Alignment.CenterLeft);
            }
        }
    }
}
