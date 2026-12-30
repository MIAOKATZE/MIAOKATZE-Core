// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * V8 Deluxe Shared Module: {@code PixelScrollFrame} ("统一五皮肤可见像素滚动条外框").
 *
 * <p>
 * Direct cure for multiline editors and list panes lacking a visible 5-skin scrollbar track
 * (explicitly identified in {@code V8双界面示范与设计规范.md}). Wraps content inside a chunky 5-skin
 * frame with an interactive right-edge pixel scrollbar track, up/down pixel arrow endcaps, grip-lined
 * thumb, and click/drag scroll ratio binding.
 */
public final class PixelScrollFrame extends ParentWidget<PixelScrollFrame> implements Interactable {

    private final UiSkin.Context skin;
    private Supplier<String> headerSupplier = () -> "";
    private DoubleSupplier scrollRatioSupplier = () -> 0.0;
    private DoubleSupplier visibleFractionSupplier = () -> 0.45;
    private DoubleConsumer onScrollRatioChange;
    private boolean draggingThumb;

    public PixelScrollFrame(UiSkin.Context skin, String name) {
        this.skin = skin;
        name(name);
        size(180, 90);
    }

    public PixelScrollFrame header(Supplier<String> s) {
        this.headerSupplier = s == null ? () -> "" : s;
        return this;
    }

    public PixelScrollFrame scrollRatio(DoubleSupplier ratio, DoubleSupplier visibleFraction, DoubleConsumer onChange) {
        this.scrollRatioSupplier = ratio == null ? () -> 0.0 : ratio;
        this.visibleFractionSupplier = visibleFraction == null ? () -> 0.5 : visibleFraction;
        this.onScrollRatioChange = onChange;
        return this;
    }

    public int contentWidth() {
        return Math.max(20, getArea().width - 16);
    }

    @Override
    public Result onMousePressed(int mouseButton) {
        if (mouseButton != 0 || onScrollRatioChange == null) return Result.IGNORE;
        int w = getArea().width;
        int h = getArea().height;
        int mx = getContext().getMouseX() - getArea().x;
        int my = getContext().getMouseY() - getArea().y;
        int trackX = w - 11;
        if (mx < trackX - 1 || mx > w - 2) return Result.IGNORE;

        int topY = hasHeader() ? 16 : 3;
        int botY = h - 3;
        if (my <= topY + 9) {
            setRatio(scrollRatioSupplier.getAsDouble() - 0.18);
            return Result.SUCCESS;
        }
        if (my >= botY - 9) {
            setRatio(scrollRatioSupplier.getAsDouble() + 0.18);
            return Result.SUCCESS;
        }
        draggingThumb = true;
        updateFromMouseY(my, topY + 10, botY - 10);
        return Result.SUCCESS;
    }

    @Override
    public void onMouseDrag(int mouseButton, long timeSinceClick) {
        if (!draggingThumb || onScrollRatioChange == null) return;
        int h = getArea().height;
        int my = getContext().getMouseY() - getArea().y;
        int topY = hasHeader() ? 16 : 3;
        int botY = h - 3;
        updateFromMouseY(my, topY + 10, botY - 10);
    }

    @Override
    public boolean onMouseRelease(int mouseButton) {
        if (draggingThumb) {
            draggingThumb = false;
            return true;
        }
        return false;
    }

    @Override
    public boolean onMouseScroll(UpOrDown scrollDirection, int amount) {
        if (onScrollRatioChange == null) return false;
        double delta = scrollDirection == UpOrDown.UP ? -0.15 : 0.15;
        setRatio(scrollRatioSupplier.getAsDouble() + delta);
        return true;
    }

    private void updateFromMouseY(int my, int railTop, int railBot) {
        int railH = Math.max(8, railBot - railTop);
        double r = (my - railTop) / (double) railH;
        setRatio(r);
    }

    private void setRatio(double v) {
        if (onScrollRatioChange != null) {
            onScrollRatioChange.accept(Math.max(0.0, Math.min(1.0, v)));
        }
    }

    private boolean hasHeader() {
        String s = headerSupplier.get();
        return s != null && !s.isEmpty();
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 40 || h < 34) return;

        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        V7ModuleSkinAssets.drawChunkyFrame(0, 0, w, h, tk.outline, tk.bevelDark, tk.insetBg);

        int topY = 3;
        if (hasHeader()) {
            GuiDraw.drawRect(2, 2, w - 4, 13, tk.surfaceBg);
            GuiDraw.drawRect(2, 15, w - 4, 1, tk.divider);
            UiBehaviors.drawFittedSingleLine(
                headerSupplier.get(),
                6,
                4,
                Math.max(20, w - 24),
                9,
                tk.light ? tk.accent : tk.accentBright,
                !tk.light,
                Alignment.CenterLeft);
            topY = 17;
        }

        // Right-edge visible 5-skin pixel scrollbar rail
        int barW = 9;
        int barX = w - barW - 3;
        int barH = Math.max(24, h - topY - 3);
        GuiDraw.drawRect(barX, topY, barW, barH, tk.chartBg);
        GuiDraw.drawBorderInsideXYWH(barX, topY, barW, barH, tk.outline);

        // Top & bottom pixel arrow caps (8px tall)
        drawArrowCap(barX, topY, barW, 8, true, tk);
        drawArrowCap(barX, topY + barH - 8, barW, 8, false, tk);

        // Scroll thumb inside the middle rail
        int railTop = topY + 9;
        int railH = Math.max(6, barH - 18);
        double vis = Math.max(0.15, Math.min(1.0, visibleFractionSupplier.getAsDouble()));
        double ratio = Math.max(0.0, Math.min(1.0, scrollRatioSupplier.getAsDouble()));
        int thumbH = Math.max(8, (int) Math.round(railH * vis));
        int thumbY = railTop + (int) Math.round((railH - thumbH) * ratio);

        int thumbFill = draggingThumb ? tk.accentBright : (tk.light ? tk.accent : tk.bevelLight);
        int thumbHi = PixelDigitRenderer.brighten(thumbFill, 0.32f);
        int thumbLo = PixelDigitRenderer.darken(thumbFill, 0.58f);
        PixelDigitRenderer
            .drawPixelKeycap(barX + 1, thumbY, barW - 2, thumbH, thumbFill, thumbHi, thumbLo, tk.outline, false, false);
        // Grip horizontal pixel dashes in center of thumb
        if (thumbH >= 14) {
            int gy = thumbY + thumbH / 2;
            GuiDraw.drawRect(barX + 3, gy - 2, barW - 6, 1, 0x88000000);
            GuiDraw.drawRect(barX + 3, gy, barW - 6, 1, 0x88000000);
            GuiDraw.drawRect(barX + 3, gy + 2, barW - 6, 1, 0x88000000);
        }
    }

    private static void drawArrowCap(int x, int y, int w, int h, boolean up, V7ModuleSkinAssets.Tokens tk) {
        PixelDigitRenderer.drawPixelKeycap(
            x,
            y,
            w,
            h,
            tk.surfaceBg,
            PixelDigitRenderer.brighten(tk.bevelDark, 0.38f),
            PixelDigitRenderer.darken(tk.surfaceBg, 0.62f),
            tk.outline,
            false,
            false);
        int cx = x + w / 2;
        int col = tk.textPrimary;
        if (up) {
            GuiDraw.drawRect(cx, y + 2, 1, 1, col);
            GuiDraw.drawRect(cx - 1, y + 3, 3, 1, col);
            GuiDraw.drawRect(cx - 2, y + 4, 5, 1, col);
        } else {
            GuiDraw.drawRect(cx - 2, y + 3, 5, 1, col);
            GuiDraw.drawRect(cx - 1, y + 4, 3, 1, col);
            GuiDraw.drawRect(cx, y + 5, 1, 1, col);
        }
    }
}
