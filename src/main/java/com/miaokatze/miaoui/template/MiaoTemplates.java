// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaoui.template;

import java.util.function.Consumer;

import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetTheme;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.MiaoI18n;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.fx.UiShaders;
import com.miaokatze.miaoui.skin.UiSkin;
import com.miaokatze.miaoui.widget.MiaoButton;
import com.miaokatze.miaoui.widget.MiaoDisplay;
import com.miaokatze.miaoui.widget.MiaoDraw;
import com.miaokatze.miaoui.widget.MiaoNavigation;

/**
 * V2 Diegetic Minecraft UI Shells:
 * 1. FullscreenWorkbenchShell: protruding physical top folder tabs + right-edge protruding 5-skin material bookmarks
 * + chunky 3px MC panel bezel + sculpted golden ear silhouette on Neko + slim status groove (ZERO web sidebar bloat).
 * 2. CompactWindowShell & Modal Dialogs: matching physical top folder tabs, sculpted Neko ear silhouette, PanelFit
 * scaling.
 */
public final class MiaoTemplates {

    private MiaoTemplates() {}

    /** Renders layered tiled MC panel background + pixel-quantized Bayer GLSL atmosphere + chunky 3px frame. */
    public static void drawThemedPanelChrome(ModularGuiContext context, UiSkin skin, int x, int y, int w, int h,
        boolean glowEdge, WidgetTheme theme) {
        skin.surfaces()
            .panelTile()
            .draw(context, x, y, w, h, theme);
        UiShaders.drawPanelAtmosphere(x, y, w, h, skin);
        skin.surfaces()
            .panelFrame()
            .draw(context, x, y, w, h, theme);
        if (glowEdge) {
            UiShaders.drawGlowBorder(x + 2, y + 2, Math.max(4, w - 4), Math.max(4, h - 4), 1.0f, 0.78f, skin);
        }
    }

    /**
     * Primary V2 fullscreen diegetic workbench shell:
     * - Top protruding physical folder tabs (fusing into panel top wall when active)
     * - Top-right compact utility tools
     * - Right-edge protruding 5-skin physical material bookmarks (each showing its own MC material!)
     * - Sculpted golden cat-ear silhouette fused onto top bezel corners ONLY on NEKO skin
     * - Full-width inner workbench stage + slim bottom status groove
     */
    public static final class FullscreenWorkbenchShell extends ModularPanel
        implements com.cleanroommc.modularui.api.layout.ILayoutWidget {

        private final UiSkin.Context skinCtx;
        private final ParentWidget<?> topTabsHost;
        private final UiBehaviors.ResponsivePane topToolsHost;
        private final ParentWidget<?> skinBookmarksHost;
        private final ParentWidget<?> contentHost;
        private final UiBehaviors.ResponsivePane statusBar;
        private final MiaoDisplay.MiaoToastStack toastStack;
        private final java.util.Map<Character, Runnable> hotkeys = new java.util.HashMap<>();
        private Runnable onEscape;

        private int bodyX = 4;
        private int bodyY = 20;
        private int bodyW = 432;
        private int bodyH = 238;

        public FullscreenWorkbenchShell(String name, UiSkin.Context skinCtx) {
            super(name);
            this.skinCtx = skinCtx;
            disableThemeBackground(true);
            left(4).right(4)
                .top(4)
                .bottom(4);

            this.topTabsHost = new ParentWidget<>().name("shell_top_tabs");
            this.topToolsHost = new UiBehaviors.ResponsivePane();
            this.topToolsHost.name("shell_top_tools");
            this.skinBookmarksHost = new ParentWidget<>().name("shell_skin_bookmarks");
            this.contentHost = new ParentWidget<>().name("shell_content");
            this.statusBar = new UiBehaviors.ResponsivePane();
            this.statusBar.name("shell_status");
            this.toastStack = new MiaoDisplay.MiaoToastStack(skinCtx);
            this.toastStack.name("shell_toasts");

            child(contentHost).child(statusBar)
                .child(topTabsHost)
                .child(topToolsHost)
                .child(skinBookmarksHost)
                .child(toastStack);
        }

        // All four edges follow the viewport. ModularUI only supports dragging fixed-size panels.
        @Override
        public boolean isDraggable() {
            return false;
        }

        @Override
        public boolean disablePanelsBelow() {
            return !isMainPanel();
        }

        public ParentWidget<?> topTabsHost() {
            return topTabsHost;
        }

        public UiBehaviors.ResponsivePane topToolsHost() {
            return topToolsHost;
        }

        public ParentWidget<?> skinBookmarksHost() {
            return skinBookmarksHost;
        }

        public ParentWidget<?> contentHost() {
            return contentHost;
        }

        public UiBehaviors.ResponsivePane statusBar() {
            return statusBar;
        }

        public MiaoDisplay.MiaoToastStack toasts() {
            return toastStack;
        }

        public FullscreenWorkbenchShell registerHotkey(char key, Runnable action) {
            if (action != null) hotkeys.put(Character.toLowerCase(key), action);
            return this;
        }

        public FullscreenWorkbenchShell onEscape(Runnable action) {
            this.onEscape = action;
            return this;
        }

        @Override
        public boolean onKeyPressed(char typedChar, int keyCode) {
            if (keyCode == 1 && onEscape != null) {
                onEscape.run();
                return true;
            }
            IWidget focused = getContext().getFocusedWidget()
                .getElement();
            if (focused == null || !focused.isValid()) {
                char lower = Character.toLowerCase(typedChar);
                Runnable action = hotkeys.get(lower);
                if (action != null) {
                    action.run();
                    return true;
                }
            }
            return super.onKeyPressed(typedChar, keyCode);
        }

        @Override
        public void onInit() {
            super.onInit();
            ModularScreen screen = getScreen();
            if (screen != null) {
                skinCtx.attachScreen(screen);
            }
        }

        @Override
        public boolean layoutWidgets() {
            if (!UiBehaviors.isSized(this)) return false;
            applyShellLayout();
            return true;
        }

        @Override
        public boolean postLayoutWidgets() {
            applyShellLayout();
            return true;
        }

        private void applyShellLayout() {
            int pw = Math.max(320, getArea().width);
            int ph = Math.max(210, getArea().height);

            int bookmarkW = 34;
            bodyX = 4;
            bodyY = 20;
            bodyW = Math.max(260, pw - bodyX - bookmarkW - 2);
            bodyH = Math.max(176, ph - bodyY - 4);

            boolean narrow = pw < 430;
            int toolsW = narrow ? 69 : 88;
            int toolsX = bodyX + bodyW - (narrow ? 9 : 18) - toolsW;
            int tabsX = bodyX + (narrow ? 10 : 18);
            int tabsW = Math.min(324, toolsX - tabsX - 2);
            UiBehaviors.place(topTabsHost, tabsX, 2, tabsW, 18);
            UiBehaviors.place(topToolsHost, toolsX, 3, toolsW, 16);

            // Right-edge protruding 5-skin physical material bookmarks
            int bmH = Math.min(186, Math.max(120, bodyH - 20));
            UiBehaviors.place(skinBookmarksHost, bodyX + bodyW, bodyY + 10, bookmarkW, bmH);

            // Inner workbench stage + slim bottom status groove
            int pad = 8;
            int statusH = 13;
            int innerW = Math.max(160, bodyW - pad * 2);
            int innerH = Math.max(100, bodyH - pad * 2 - statusH - 4);
            UiBehaviors.place(contentHost, bodyX + pad, bodyY + pad, innerW, innerH);
            UiBehaviors.place(statusBar, bodyX + pad, bodyY + bodyH - pad - statusH + 2, innerW, statusH);

            int toastW = Math.min(168, Math.max(110, innerW - 120));
            UiBehaviors.place(toastStack, bodyX + (bodyW - toastW) / 2, bodyY + 3, toastW, 18);
        }

        @Override
        public void drawBackground(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            WidgetTheme widgetTheme = widgetThemeEntry.getTheme();
            UiSkin skin = skinCtx.skin();
            drawThemedPanelChrome(context, skin, bodyX, bodyY, bodyW, bodyH, false, widgetTheme);
            // Sculpted golden pixel cat ears fused seamlessly onto the top bezel ONLY on NEKO!
            MiaoDraw.drawNekoEars(context, skin, bodyX + 4, bodyX + bodyW - 18, bodyY - 6);
            // Slim recessed divider groove above status line
            GuiDraw.drawRect(
                bodyX + 8,
                bodyY + bodyH - 21,
                Math.max(4, bodyW - 16),
                1,
                skin.palette()
                    .divider());
        }
    }

    /** Standardized modal confirmation dialog with matching Neko ear silhouette & pixel-pulse border. */
    public static ModularPanel createConfirmDialog(UiSkin.Context skinCtx, String title, String message,
        String confirmLabel, boolean danger, Runnable onConfirm) {
        final int w = 236, h = 100;
        final int bodyY = 8;
        final int bodyH = h - bodyY;
        ModularPanel dialog = new ModularPanel("modal_confirm_dialog") {

            @Override
            public boolean disablePanelsBelow() {
                return true;
            }

            @Override
            public boolean onKeyPressed(char typedChar, int keyCode) {
                if (keyCode == 1) {
                    closeIfOpen();
                    return true;
                }
                return super.onKeyPressed(typedChar, keyCode);
            }

            @Override
            public void drawBackground(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
                UiSkin skin = skinCtx.skin();
                drawThemedPanelChrome(context, skin, 0, bodyY, w, bodyH, true, widgetTheme.getTheme());
                MiaoDraw.drawNekoEars(context, skin, 6, w - 20, 2);
            }
        };
        dialog.size(w, h)
            .disableThemeBackground(true);
        dialog.child(MiaoDraw.canvas((context, cw, ch, widgetTheme) -> {
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            MiaoDraw.drawTintedIcon(
                skin,
                context,
                danger ? "warn" : "info",
                10,
                bodyY + 9,
                10,
                danger ? pal.statusError() : pal.textAccent(),
                widgetTheme);
            UiBehaviors.drawFittedSingleLine(
                title,
                24,
                bodyY + 8,
                w - 34,
                12,
                pal.textTitle(),
                pal.textShadowOnSurface(),
                Alignment.CenterLeft);
            GuiDraw.drawRect(8, bodyY + 23, w - 16, 1, pal.divider());
            UiBehaviors.drawFittedSingleLine(
                message,
                10,
                bodyY + 32,
                w - 20,
                12,
                pal.textBody(),
                pal.textShadowOnSurface(),
                Alignment.CenterLeft);
        })
            .pos(0, 0)
            .size(w, bodyY + 46));

        dialog.child(
            new MiaoButton(skinCtx).variant(MiaoButton.Variant.DEFAULT)
                .label(() -> MiaoI18n.tr("miaoui.action.cancel"))
                .action(dialog::closeIfOpen)
                .name("confirm_cancel")
                .pos(w - 134, h - 26)
                .size(56, 18));
        dialog.child(
            new MiaoButton(skinCtx).variant(danger ? MiaoButton.Variant.DANGER : MiaoButton.Variant.PRIMARY)
                .label(confirmLabel)
                .icon(danger ? "warn" : "check")
                .action(() -> {
                    if (onConfirm != null) onConfirm.run();
                    dialog.closeIfOpen();
                })
                .name("confirm_ok")
                .pos(w - 74, h - 26)
                .size(66, 18));
        return UiBehaviors.fitInsideViewport(dialog, 6);
    }

    /** Standardized modal rename / text input dialog. */
    public static ModularPanel createRenameDialog(UiSkin.Context skinCtx, String currentName, Consumer<String> onSave) {
        final int w = 244, h = 118;
        final int bodyY = 8;
        final int bodyH = h - bodyY;
        final String[] draft = { currentName == null ? "" : currentName };
        ModularPanel dialog = new ModularPanel("modal_rename_dialog") {

            @Override
            public boolean disablePanelsBelow() {
                return true;
            }

            @Override
            public boolean onKeyPressed(char typedChar, int keyCode) {
                if (keyCode == 1) {
                    closeIfOpen();
                    return true;
                }
                return super.onKeyPressed(typedChar, keyCode);
            }

            @Override
            public void drawBackground(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
                UiSkin skin = skinCtx.skin();
                drawThemedPanelChrome(context, skin, 0, bodyY, w, bodyH, true, widgetTheme.getTheme());
                MiaoDraw.drawNekoEars(context, skin, 6, w - 20, 2);
            }
        };
        dialog.size(w, h)
            .disableThemeBackground(true);
        dialog.child(MiaoDraw.canvas((context, cw, ch, widgetTheme) -> {
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            MiaoDraw.drawTintedIcon(
                skin,
                context,
                skin.decor()
                    .cutePawMotif() ? "paw" : "star",
                10,
                bodyY + 9,
                10,
                pal.textAccent(),
                widgetTheme);
            UiBehaviors.drawFittedSingleLine(
                MiaoI18n.tr("miaoui.rename.title"),
                24,
                bodyY + 8,
                w - 34,
                12,
                pal.textTitle(),
                pal.textShadowOnSurface(),
                Alignment.CenterLeft);
            GuiDraw.drawRect(8, bodyY + 23, w - 16, 1, pal.divider());
            UiBehaviors.drawFittedSingleLine(
                MiaoI18n.tr("miaoui.rename.name"),
                10,
                bodyY + 30,
                w - 20,
                11,
                pal.textLabel(),
                pal.textShadowOnSurface(),
                Alignment.CenterLeft);
        })
            .pos(0, 0)
            .size(w, bodyY + 46));

        MiaoNavigation.MiaoTextField input = new MiaoNavigation.MiaoTextField(skinCtx, draft[0], "", v -> draft[0] = v);
        input.name("rename_input")
            .pos(10, bodyY + 46)
            .size(w - 20, 20);
        dialog.child(input);

        dialog.child(
            new MiaoButton(skinCtx).variant(MiaoButton.Variant.DEFAULT)
                .label(() -> MiaoI18n.tr("miaoui.action.cancel"))
                .action(dialog::closeIfOpen)
                .name("rename_cancel")
                .pos(w - 134, h - 26)
                .size(56, 18));
        dialog.child(
            new MiaoButton(skinCtx).variant(MiaoButton.Variant.PRIMARY)
                .label(() -> MiaoI18n.tr("miaoui.action.save"))
                .icon("check")
                .action(() -> {
                    if (onSave != null && !draft[0].trim()
                        .isEmpty()) onSave.accept(draft[0].trim());
                    dialog.closeIfOpen();
                })
                .name("rename_save")
                .pos(w - 74, h - 26)
                .size(66, 18));
        return UiBehaviors.fitInsideViewport(dialog, 6);
    }

    public static Widget<?> labeledText(UiSkin.Context skinCtx, String text, int x, int y, int width) {
        return MiaoDraw.canvas((context, w, h, widgetTheme) -> {
            UiSkin.UiPalette pal = skinCtx.skin()
                .palette();
            UiBehaviors.drawFittedSingleLine(
                text,
                0,
                0,
                w,
                h,
                pal.textLabel(),
                pal.textShadowOnSurface(),
                Alignment.CenterLeft);
        })
            .pos(x, y)
            .size(width, 13);
    }
}
