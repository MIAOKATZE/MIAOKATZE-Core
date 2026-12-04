// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package codegt.mui2.v7.modules;

import java.util.function.Supplier;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * V8 Deluxe Shared Module: {@code StatusFooterDock} ("统一高对比底部回执船坞").
 *
 * <p>
 * Direct cure for orphan floating footer status text (e.g. {@code effect-review} dumping
 * {@code 播放中} raw on the panel bottom-left, or {@code critical-controller} printing low-contrast
 * pale-blue status text on light Kraft parchment). Frames the status lamp + high-contrast message
 * inside a dedicated 5-skin dock bar with reserved right-side space for action buttons.
 */
public final class StatusFooterDock extends ParentWidget<StatusFooterDock> {

    public enum DockTone {
        READY,
        DIRTY,
        PENDING,
        SUCCESS,
        ERROR
    }

    private final UiSkin.Context skin;
    private Supplier<DockTone> toneSupplier = () -> DockTone.READY;
    private Supplier<String> messageSupplier = () -> "";
    private Supplier<String> tagSupplier = () -> "";
    private int actionReserveWidth = 0;

    public StatusFooterDock(UiSkin.Context skin, String name) {
        this.skin = skin;
        name(name);
        size(280, 22);
    }

    public StatusFooterDock tone(Supplier<DockTone> s) {
        this.toneSupplier = s == null ? () -> DockTone.READY : s;
        return this;
    }

    public StatusFooterDock message(Supplier<String> s) {
        this.messageSupplier = s == null ? () -> "" : s;
        return this;
    }

    public StatusFooterDock tag(Supplier<String> s) {
        this.tagSupplier = s == null ? () -> "" : s;
        return this;
    }

    public StatusFooterDock actionReserveWidth(int px) {
        this.actionReserveWidth = Math.max(0, px);
        return this;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 60 || h < 16) return;

        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        DockTone tone = toneSupplier.get();
        if (tone == null) tone = DockTone.READY;

        int lampCol;
        int borderCol;
        int textCol;
        switch (tone) {
            case SUCCESS:
                lampCol = tk.statusOnline;
                borderCol = tk.statusOnline;
                textCol = tk.textPrimary;
                break;
            case DIRTY:
            case PENDING:
                lampCol = tk.statusWarn;
                borderCol = tk.statusWarn;
                textCol = tk.textPrimary;
                break;
            case ERROR:
                lampCol = tk.statusError;
                borderCol = tk.statusError;
                textCol = tk.light ? tk.statusError : 0xFFFFB2AA;
                break;
            case READY:
            default:
                lampCol = tk.accentBright;
                borderCol = tk.bevelDark;
                textCol = tk.textPrimary;
                break;
        }

        PixelDigitRenderer.drawPixelBevelBox(
            0,
            0,
            w,
            h,
            tk.outline,
            PixelDigitRenderer.brighten(borderCol, 0.25f),
            PixelDigitRenderer.darken(borderCol, 0.55f),
            tk.surfaceBg,
            true);
        V8HardwareShaders.drawSurfaceGrain(2, 2, w - 4, h - 4, tk.bevelLight, 0.25f);
        GuiDraw.drawRect(2, 3, 2, Math.max(2, h - 6), lampCol);

        // Glowing pixel jewel status indicator pip
        int pipY = (h - 5) / 2;
        GuiDraw.drawRect(6, pipY - 1, 7, 7, 0x8806080C);
        GuiDraw.drawRect(7, pipY, 5, 5, lampCol);
        GuiDraw.drawRect(8, pipY + 1, 2, 2, 0xCCFFFFFF);
        V8HardwareShaders.drawLampBloom(3, pipY - 4, 13, 13, lampCol, 0.72f, 1.0f);

        int usableW = Math.max(24, w - 18 - actionReserveWidth);
        String tag = tagSupplier.get();
        int msgX = 16;
        if (tag != null && !tag.isEmpty() && usableW >= 80) {
            int tagW = Math.min(54, Math.max(30, tag.length() * 6 + 8));
            int ty = (h - 12) / 2;
            GuiDraw.drawRect(msgX, ty, tagW, 12, tk.badgeBg);
            GuiDraw.drawBorderInsideXYWH(msgX, ty, tagW, 12, tk.outline);
            GuiDraw.drawRect(msgX + 1, ty + 1, tagW - 2, 1, lampCol);
            UiBehaviors
                .drawFittedSingleLine(tag, msgX + 2, ty + 1, tagW - 4, 10, tk.badgeText, false, Alignment.Center);
            msgX += tagW + 5;
            usableW = Math.max(16, usableW - tagW - 5);
        }

        UiBehaviors.drawFittedSingleLine(
            safe(messageSupplier.get()),
            msgX,
            (h - 10) / 2,
            usableW,
            10,
            textCol,
            !tk.light,
            Alignment.CenterLeft);
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
