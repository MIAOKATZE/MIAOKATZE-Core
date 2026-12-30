// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.function.Supplier;

import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * V8 Deluxe Shared Module: {@code EmptyTelemetryState} ("结构化空态／等待样本雷达引导卡").
 *
 * <p>
 * Direct cure for "black void empty screens" (e.g. GTSWN Device Terminal's giant empty dark box
 * and GTSR Critical Controller's barren box with a lone {@code -} and pink-black missingno).
 * Renders a pure-pixel radar/signal emblem (ZERO missingno risk), high-contrast title, clear
 * guidance line, and an optional clickable retry/setup action button.
 */
public final class EmptyTelemetryState extends Widget<EmptyTelemetryState> implements Interactable {

    private final UiSkin.Context skin;
    private Supplier<String> titleSupplier = () -> "等待服务端遥测样本";
    private Supplier<String> subtitleSupplier = () -> "请确认主结构完整或点击刷新重新拉取";
    private Supplier<String> actionLabelSupplier = () -> "";
    private Runnable onAction;
    private int btnX, btnY, btnW, btnH;

    public EmptyTelemetryState(UiSkin.Context skin, String name) {
        this.skin = skin;
        name(name);
        size(220, 86);
    }

    public EmptyTelemetryState title(Supplier<String> s) {
        this.titleSupplier = s == null ? () -> "" : s;
        return this;
    }

    public EmptyTelemetryState subtitle(Supplier<String> s) {
        this.subtitleSupplier = s == null ? () -> "" : s;
        return this;
    }

    public EmptyTelemetryState action(Supplier<String> label, Runnable callback) {
        this.actionLabelSupplier = label == null ? () -> "" : label;
        this.onAction = callback;
        return this;
    }

    @Override
    public Result onMousePressed(int mouseButton) {
        if (mouseButton != 0 || onAction == null || btnW <= 0) return Result.IGNORE;
        int mx = getContext().getMouseX();
        int my = getContext().getMouseY();
        if (mx >= btnX && mx <= btnX + btnW && my >= btnY && my <= btnY + btnH) {
            onAction.run();
            return Result.SUCCESS;
        }
        return Result.IGNORE;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 80 || h < 44) return;

        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        V7ModuleSkinAssets.drawChunkyFrame(0, 0, w, h, tk.outline, tk.bevelDark, tk.chartBg);

        // Subtle pixel dot-grid backdrop so the empty card never feels like a dead flat hole
        int dotCol = PixelDigitRenderer.withAlpha(tk.gridLine, 0x55);
        for (int gy = 8; gy < h - 6; gy += 10) {
            for (int gx = 8; gx < w - 6; gx += 12) {
                GuiDraw.drawRect(gx, gy, 1, 1, dotCol);
            }
        }

        String actionLbl = actionLabelSupplier.get();
        boolean hasAction = actionLbl != null && !actionLbl.isEmpty() && onAction != null && h >= 68;
        int radarSize = h >= 76 ? 24 : (hasAction ? 14 : 18);
        int totalH = radarSize + 26 + (hasAction ? 20 : 0);
        int startY = Math.max(6, (h - totalH) / 2);

        // Pure-pixel radar emblem (concentric square reticle + animated sweep pip — zero texture dependency!)
        int rx = (w - radarSize) / 2;
        int ry = startY;
        int accent = tk.light ? tk.accent : tk.accentBright;
        GuiDraw.drawRect(rx, ry, radarSize, radarSize, tk.insetBg);
        GuiDraw.drawBorderInsideXYWH(rx, ry, radarSize, radarSize, tk.outline);
        GuiDraw.drawBorderInsideXYWH(
            rx + 3,
            ry + 3,
            radarSize - 6,
            radarSize - 6,
            PixelDigitRenderer.withAlpha(accent, 0x88));
        // Crosshairs
        int midX = rx + radarSize / 2;
        int midY = ry + radarSize / 2;
        GuiDraw.drawRect(rx + 2, midY, radarSize - 4, 1, PixelDigitRenderer.withAlpha(accent, 0x55));
        GuiDraw.drawRect(midX, ry + 2, 1, radarSize - 4, PixelDigitRenderer.withAlpha(accent, 0x55));
        // Pulsing radar center core + smooth rotating radar sweep ray & ping blip via V8MotionClock
        float radarBreath = V8MotionClock.breath(1800L, 0.68f, 1.0f, 0L);
        V8HardwareShaders
            .drawLampBloom(rx - 4, ry - 4, radarSize + 8, radarSize + 8, accent, 0.48f * radarBreath, 2.0f);
        GuiDraw.drawRect(midX - 1, midY - 1, 3, 3, accent);
        double angle = V8MotionClock.seconds() * 2.1;
        int radius = Math.max(4, radarSize / 2 - 3);
        int tipX = midX + (int) Math.round(Math.cos(angle) * radius);
        int tipY = midY + (int) Math.round(Math.sin(angle) * radius);
        V7ModuleSkinAssets
            .drawPixelLine(midX, midY, tipX, tipY, PixelDigitRenderer.withAlpha(tk.statusOnline, 0xCC), 1);
        GuiDraw.drawRect(tipX - 1, tipY - 1, 2, 2, tk.statusOnline);

        // High-contrast title & guidance line
        int textY = ry + radarSize + 4;
        UiBehaviors.drawFittedSingleLine(
            safe(titleSupplier.get()),
            8,
            textY,
            w - 16,
            10,
            tk.textPrimary,
            !tk.light,
            Alignment.Center);
        UiBehaviors.drawFittedSingleLine(
            safe(subtitleSupplier.get()),
            8,
            textY + 12,
            w - 16,
            9,
            tk.textMuted,
            !tk.light,
            Alignment.Center);

        if (hasAction) {
            btnW = Math.min(116, Math.max(68, w - 32));
            btnH = 17;
            btnX = (w - btnW) / 2;
            btnY = Math.min(h - btnH - 5, textY + 25);
            boolean hov = isHovering() && context.getMouseX() >= btnX
                && context.getMouseX() <= btnX + btnW
                && context.getMouseY() >= btnY
                && context.getMouseY() <= btnY + btnH;
            V8ControlSurfaces.drawButton(
                tk,
                btnX,
                btnY,
                btnW,
                btnH,
                true,
                false,
                hov,
                hov && V8ControlSurfaces.primaryPressed(),
                DomainIconButton.KeyTone.STANDARD);
            UiBehaviors.drawFittedSingleLine(
                actionLbl,
                btnX + 4,
                btnY + 2,
                btnW - 8,
                btnH - 4,
                tk.textPrimary,
                !tk.light,
                Alignment.Center);
        } else {
            btnW = 0;
        }
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
