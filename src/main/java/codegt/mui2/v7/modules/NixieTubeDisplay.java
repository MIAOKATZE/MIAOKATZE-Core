// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package codegt.mui2.v7.modules;

import java.util.function.Supplier;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * V8 Deluxe Shared Module: {@code NixieTubeDisplay} ("复古辉光管数显阵列").
 *
 * <p>
 * Row of individual cylindrical vacuum glass Nixie tubes with brass/steel sockets, smoky glass
 * domes, faint copper cathode wire-mesh grids, incandescent orange-amber filament digits with
 * golden-white inner cores, and curved vertical glass specular highlights. The outer rack housing
 * adapts across all 5 V7 skins while preserving authentic warm-amber Nixie hardware character.
 */
public final class NixieTubeDisplay extends Widget<NixieTubeDisplay> {

    private final UiSkin.Context skin;
    private Supplier<String> valueSupplier = () -> "54.0%";
    private Supplier<String> captionSupplier = () -> "";
    private int filamentColor = 0xFFFF7C1A;

    public NixieTubeDisplay(UiSkin.Context skin, String name) {
        this.skin = skin;
        name(name);
        size(144, 52);
    }

    public NixieTubeDisplay value(Supplier<String> supplier) {
        this.valueSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public NixieTubeDisplay caption(Supplier<String> supplier) {
        this.captionSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public NixieTubeDisplay filamentColor(int argb) {
        this.filamentColor = argb;
        return this;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 48 || h < 30) return;

        String skinId = V7ModuleSkinAssets.normalizeSkinId(skin);
        PixelDigitRenderer.drawHardwareBezel(0, 0, w, h, skin, 0xFF100B09, filamentColor, false);

        String raw = valueSupplier.get();
        if (raw == null || raw.isEmpty()) raw = "0";
        String caption = captionSupplier.get();
        boolean hasCaption = caption != null && !caption.isEmpty() && h >= 44;

        int padX = 6;
        int padTop = 6;
        int capH = hasCaption ? 10 : 0;
        int availW = w - padX * 2;
        int availH = h - padTop - 5 - capH;
        int tubeCount = raw.length();
        int gap = availW >= tubeCount * 16 ? 3 : 2;
        int tubeW = Math.max(10, Math.min(28, (availW - gap * (tubeCount - 1)) / tubeCount));
        // Enforce authentic stout cylindrical IN-18 glass tube proportion (never stretch into tall chimneys!)
        int tubeAreaH = Math.min(availH, Math.max(28, Math.round(tubeW * 1.95f)));
        int tubeTopY = padTop + Math.max(0, (availH - tubeAreaH) / 2);
        int totalW = tubeCount * tubeW + gap * (tubeCount - 1);
        int startX = padX + Math.max(0, (availW - totalW) / 2);

        // Socket base color slightly tuned to skin metal (brass for kraft/neko/enamel, dark steel for industrial/scifi)
        int socketColor = ("industrial".equals(skinId) || "scifi".equals(skinId)) ? 0xFF3E4652 : 0xFF8B622E;
        int socketHighlight = ("industrial".equals(skinId) || "scifi".equals(skinId)) ? 0xFF6B7787 : 0xFFD4A459;

        // Subtle horizontal mounting chassis rail under the sockets
        GuiDraw.drawRect(startX - 3, tubeTopY + tubeAreaH - 3, totalW + 6, 4, 0xFF1F1713);
        GuiDraw.drawRect(
            startX - 3,
            tubeTopY + tubeAreaH - 3,
            totalW + 6,
            1,
            PixelDigitRenderer.withAlpha(filamentColor, 0x44));

        for (int i = 0; i < tubeCount; i++) {
            char ch = raw.charAt(i);
            int tx = startX + i * (tubeW + gap);
            boolean smallSep = (ch == '.' || ch == ':');
            if (smallSep && tubeW >= 12) {
                drawSeparatorBulb(tx, tubeTopY, tubeW, tubeAreaH, ch);
            } else {
                drawSingleTube(tx, tubeTopY, tubeW, tubeAreaH, ch, socketColor, socketHighlight);
            }
        }

        if (hasCaption) {
            int cy = h - 13;
            GuiDraw.drawRect(5, cy - 1, w - 10, 1, 0xFF2A1D16);
            UiBehaviors.drawFittedSingleLine(caption, 6, cy, w - 12, 9, 0xFFEBC088, false, Alignment.Center);
        }
    }

    private void drawSingleTube(int x, int y, int w, int h, char ch, int socketCol, int socketHi) {
        int baseH = Math.max(4, h / 6);
        int glassH = Math.max(12, h - baseH);

        // Rounded glass dome silhouette (cut 1px top corners)
        GuiDraw.drawRect(x + 1, y, w - 2, 1, 0xFF3E2D24);
        GuiDraw.drawRect(x, y + 1, w, glassH - 1, 0xFF160E0B);
        GuiDraw.drawBorderInsideXYWH(x, y + 1, w, glassH - 1, 0xFF38271E);

        // Warm ambient backlight glow inside the glass envelope
        GuiDraw.drawRect(
            x + 2,
            y + 3,
            Math.max(2, w - 4),
            Math.max(4, glassH - 6),
            PixelDigitRenderer.withAlpha(filamentColor, 0x1F));

        // Subtle dark copper hexagonal/wire anode mesh behind the digit
        for (int my = y + 3; my < y + glassH - 2; my += 3) {
            GuiDraw.drawRect(x + 2, my, Math.max(1, w - 4), 1, 0x336B4226);
        }
        for (int mx = x + 3; mx < x + w - 2; mx += 3) {
            GuiDraw.drawRect(mx, y + 3, 1, Math.max(1, glassH - 5), 0x266B4226);
        }

        // Incandescent filament digit!
        PixelDigitRenderer.drawNixieGlyph(ch, x + 1, y + 2, w - 2, glassH - 4, filamentColor);

        // Cylindrical vacuum-tube GLSL glass sheen + warm orange plasma bloom!
        V8HardwareShaders.drawNixieGlass(x, y + 1, w, glassH - 1, filamentColor, 0.72f);

        // Crisp pixel glass specular highlights on top of shader for unmistakable pixel craft
        GuiDraw.drawRect(x + 1, y + 3, 1, Math.max(4, glassH - 7), 0x66FFF4E0);
        if (w >= 13) {
            GuiDraw.drawRect(x + 2, y + 2, 1, 2, 0x55FFFFFF);
            GuiDraw.drawRect(x + w - 2, y + 4, 1, Math.max(3, glassH - 9), 0x33FFD4A0);
        }

        // Ceramic/brass tube socket base + warm light cast on socket top
        int by = y + glassH;
        GuiDraw.drawRect(x, by, w, baseH, socketCol);
        GuiDraw.drawBorderInsideXYWH(x, by, w, baseH, 0xFF0A0705);
        GuiDraw.drawRect(x + 1, by + 1, Math.max(1, w - 2), 1, socketHi);
        V8HardwareShaders.drawLampBloom(x - 2, y + glassH - 4, w + 4, 8, filamentColor, 0.34f, 1.0f);
    }

    private void drawSeparatorBulb(int x, int y, int w, int h, char ch) {
        int cx = x + w / 2 - 1;
        if (ch == ':') {
            int y1 = y + h / 3 - 1;
            int y2 = y + (h * 2) / 3 - 2;
            drawGlowDot(cx, y1);
            drawGlowDot(cx, y2);
        } else {
            drawGlowDot(cx, y + h - Math.max(8, h / 4));
        }
    }

    private void drawGlowDot(int x, int y) {
        GuiDraw.drawRect(x - 1, y - 1, 5, 5, 0x44FF5500);
        GuiDraw.drawRect(x, y, 3, 3, filamentColor);
        GuiDraw.drawRect(x + 1, y + 1, 1, 1, 0xFFFFF0C8);
    }
}
