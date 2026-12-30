// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetTheme;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;
import com.miaokatze.miaoui.template.MiaoTemplates;

/**
 * V8 Shared Module: {@code CompactStudioFrame} ("紧凑工作室浮窗框与像素切换键").
 *
 * <p>
 * Provides cohesive 5-skin floating studio sub-window framing (dimmed scrim revealing the parent
 * workspace around the border, sculpted Neko top ears on Neko skin, titled section headers, and
 * compact pixel-art style toggles such as Bold / Underline / Vertical) without bloating sub-windows
 * to fullscreen.
 */
public final class CompactStudioFrame {

    private CompactStudioFrame() {}

    /** Draws dimmed parent scrim + themed 5-skin panel chrome + Neko top ears (if Neko). */
    public static IDrawable floatingBackdrop(final UiSkin.Context skin) {
        return backdrop(skin, true);
    }

    /** A modeless tool palette leaves the interactive scene underneath at its original brightness. */
    public static IDrawable attachedBackdrop(final UiSkin.Context skin) {
        return backdrop(skin, false);
    }

    private static IDrawable backdrop(final UiSkin.Context skin, final boolean dimParent) {
        return new IDrawable() {

            @Override
            public void draw(com.cleanroommc.modularui.screen.viewport.GuiContext context, int x, int y, int width,
                int height, WidgetTheme widgetTheme) {
                V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
                if (context instanceof ModularGuiContext) {
                    ModularGuiContext mgc = (ModularGuiContext) context;
                    if (dimParent) {
                        int sw = mgc.getScreen()
                            .getScreenArea().width;
                        int sh = mgc.getScreen()
                            .getScreenArea().height;
                        GuiDraw.drawRect(-sw, -sh, sw * 3, sh * 3, 0x7A0A0D12);
                    }
                    MiaoTemplates.drawThemedPanelChrome(mgc, skin.skin(), x, y, width, height, true, widgetTheme);
                } else {
                    V7ModuleSkinAssets.drawChunkyFrame(x, y, width, height, tk.outline, tk.bevelLight, tk.surfaceBg);
                }
                V8ControlSurfaces.drawAnimatedEarPair(context, skin.skin(), x + 6, x + width - 20, y - 6);
                GuiDraw.drawRect(x + 6, y + 19, Math.max(4, width - 12), 1, tk.divider);
            }
        };
    }

    /** Framed studio section mat (e.g. drafting box around native glyph preview or parameter grid). */
    public static final class SectionMat extends Widget<SectionMat> {

        private final UiSkin.Context skin;
        private final Supplier<String> headerLeft;
        private final Supplier<String> headerRight;

        public SectionMat(UiSkin.Context skin, String name, Supplier<String> headerLeft, Supplier<String> headerRight) {
            this.skin = skin;
            this.headerLeft = headerLeft;
            this.headerRight = headerRight;
            name(name);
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
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
            int w = getArea().width;
            int h = getArea().height;
            if (w < 20 || h < 16) return;
            V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
            V7ModuleSkinAssets.drawChunkyFrame(0, 0, w, h, tk.outline, tk.bevelDark, tk.insetBg);
            String left = headerLeft == null ? "" : headerLeft.get();
            String right = headerRight == null ? "" : headerRight.get();
            if ((left != null && !left.isEmpty()) || (right != null && !right.isEmpty())) {
                GuiDraw.drawRect(2, 2, Math.max(2, w - 4), 12, tk.surfaceBg);
                GuiDraw.drawRect(2, 14, Math.max(2, w - 4), 1, tk.divider);
                if (left != null && !left.isEmpty()) {
                    UiBehaviors.drawFittedSingleLine(
                        left,
                        5,
                        3,
                        Math.max(20, w / 2),
                        10,
                        tk.textPrimary,
                        !tk.light,
                        Alignment.CenterLeft);
                }
                if (right != null && !right.isEmpty()) {
                    UiBehaviors.drawFittedSingleLine(
                        right,
                        w / 2,
                        3,
                        Math.max(20, w - w / 2 - 5),
                        10,
                        tk.light ? tk.accent : tk.accentBright,
                        !tk.light,
                        Alignment.CenterRight);
                }
            }
        }
    }

    public static SectionMat sectionMat(UiSkin.Context skin, String name, Supplier<String> headerLeft,
        Supplier<String> headerRight) {
        return new SectionMat(skin, name, headerLeft, headerRight);
    }

    /**
     * Compact tactile pixel toggle chip (e.g. {@code B 加粗} / {@code U 下划线} / {@code ↕ 竖排})
     * designed to sit directly in an inline style ribbon right under a text editor.
     */
    public static final class InlineStyleToggle extends Widget<InlineStyleToggle> implements Interactable {

        private final UiSkin.Context skin;
        private final String glyphPrefix;
        private final Supplier<String> labelSupplier;
        private final BooleanSupplier activeSupplier;
        private final Runnable onToggle;

        public InlineStyleToggle(UiSkin.Context skin, String name, String glyphPrefix, Supplier<String> labelSupplier,
            BooleanSupplier activeSupplier, Runnable onToggle) {
            this.skin = skin;
            this.glyphPrefix = glyphPrefix == null ? "" : glyphPrefix;
            this.labelSupplier = labelSupplier == null ? () -> "" : labelSupplier;
            this.activeSupplier = activeSupplier == null ? () -> false : activeSupplier;
            this.onToggle = onToggle;
            name(name);
            size(48, 16);
        }

        @Override
        public Result onMousePressed(int mouseButton) {
            if (mouseButton != 0) return Result.IGNORE;
            Interactable.playButtonClickSound();
            if (onToggle != null) onToggle.run();
            return Result.SUCCESS;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
            int w = getArea().width;
            int h = getArea().height;
            if (w < 16 || h < 12) return;
            V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
            boolean active = activeSupplier.getAsBoolean();
            boolean hov = isHovering();
            boolean pressed = hov && V8ControlSurfaces.primaryPressed();

            if (V8ControlSurfaces.isMounted(skin)) {
                V8ControlSurfaces
                    .drawButton(tk, 0, 0, w, h, true, active, hov, pressed, DomainIconButton.KeyTone.STANDARD);
            } else {
                V7ModuleSkinAssets.SkinSet assets = V7ModuleSkinAssets.of(skin);
                (active && hov ? assets.btnToolSelectedHover
                    : active ? assets.btnToolSelected : hov ? assets.btnToolHover : assets.btnToolNormal)
                        .draw(context, 0, 0, w, h, widgetTheme.getTheme());
            }

            // Recessed physical indicator lamp well on left (unmistakable ON/OFF contrast across all 5 skins)
            int pressShift = pressed ? 1 : (active ? 0 : -1);
            int dotX = active ? 6 : 5;
            int dotY = Math.max(3, (h - 5) / 2 + (pressed ? 1 : 0));
            GuiDraw.drawRect(dotX - 1, dotY - 1, 6, 6, tk.outline);
            if (active) {
                int litCol = tk.light ? tk.statusOnline : tk.accentBright;
                GuiDraw.drawRect(dotX, dotY, 4, 4, litCol);
                GuiDraw.drawRect(dotX, dotY, 2, 1, 0xEEFFFFFF);
                V8HardwareShaders.drawLampBloom(dotX - 4, dotY - 4, 12, 12, litCol, 0.72f, 1.0f);
            } else {
                int offWell = tk.light ? PixelDigitRenderer.darken(tk.bevelDark, 0.72f) : 0xFF151A22;
                GuiDraw.drawRect(dotX, dotY, 4, 4, offWell);
                GuiDraw.drawRect(dotX + 1, dotY + 1, 1, 1, PixelDigitRenderer.withAlpha(tk.bevelLight, 0x44));
            }

            String lbl = labelSupplier.get();
            String combined = glyphPrefix.isEmpty() ? lbl : (w >= 46 ? glyphPrefix + " " + lbl : glyphPrefix);
            int textX = dotX + 8;
            int textColor = active ? tk.textPrimary : (tk.light ? tk.textMuted : tk.textPrimary);
            UiBehaviors.drawFittedSingleLine(
                combined,
                textX,
                pressShift,
                Math.max(8, w - textX - 3),
                h,
                textColor,
                !tk.light,
                Alignment.CenterLeft);
        }
    }
}
