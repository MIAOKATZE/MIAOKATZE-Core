// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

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
        // Pulsing radar center core + orbiting sweep pixel + subtle GLSL radar glow
        V8HardwareShaders.drawLampBloom(rx - 4, ry - 4, radarSize + 8, radarSize + 8, accent, 0.44f, 2.0f);
        GuiDraw.drawRect(midX - 1, midY - 1, 3, 3, accent);
        int phase = (int) ((System.currentTimeMillis() / 350L) & 3L);
        int px = phase == 0 ? midX + 4 : (phase == 1 ? midX + 4 : (phase == 2 ? midX - 5 : midX - 5));
        int py = phase == 0 ? midY - 5 : (phase == 1 ? midY + 4 : (phase == 2 ? midY + 4 : midY - 5));
        GuiDraw.drawRect(px, py, 2, 2, tk.statusOnline);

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
            PixelDigitRenderer.drawPixelKeycap(
                btnX,
                btnY,
                btnW,
                btnH,
                tk.surfaceBg,
                accent,
                PixelDigitRenderer.darken(tk.surfaceBg, 0.62f),
                tk.outline,
                false,
                true);
            UiBehaviors.drawFittedSingleLine(
                actionLbl,
                btnX + 4,
                btnY + 3,
                btnW - 8,
                10,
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
