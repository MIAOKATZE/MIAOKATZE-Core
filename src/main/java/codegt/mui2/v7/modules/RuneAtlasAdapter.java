// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.Locale;
import java.util.function.IntSupplier;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * Checklist Module 14: {@code RuneAtlasAdapter}.
 *
 * <p>
 * Adapts Core's {@code miaokatzecore:textures/fx/rune_glyphs.png} sprite atlas into a 5-skin
 * preview/control widget that renders ONLY the caller-selected atlas cell ({@code cellIndex} within
 * {@code cols x rows}) and exposes live texture-binding verification telemetry.
 */
public final class RuneAtlasAdapter extends Widget<RuneAtlasAdapter> {

    public static final ResourceLocation CORE_RUNE_GLYPHS = new ResourceLocation(
        "miaokatzecore",
        "textures/fx/rune_glyphs.png");

    private final UiSkin.Context skin;
    private final ResourceLocation atlasLocation;
    private final int cols;
    private final int rows;
    private final IntSupplier cellIndexSupplier;
    private int tintArgb = 0xFFFFFFFF;
    private boolean lastTextureBound = false;
    private int lastGlTextureId = 0;
    private int lastCellRendered = -1;
    private String lastUvSummary = "";

    public RuneAtlasAdapter(UiSkin.Context skin, String name, int cols, int rows, IntSupplier cellIndexSupplier) {
        this(skin, name, CORE_RUNE_GLYPHS, cols, rows, cellIndexSupplier);
    }

    public RuneAtlasAdapter(UiSkin.Context skin, String name, ResourceLocation atlasLocation, int cols, int rows,
        IntSupplier cellIndexSupplier) {
        this.skin = skin;
        this.atlasLocation = atlasLocation == null ? CORE_RUNE_GLYPHS : atlasLocation;
        this.cols = Math.max(1, cols);
        this.rows = Math.max(1, rows);
        this.cellIndexSupplier = cellIndexSupplier == null ? () -> 0 : cellIndexSupplier;
        name(name);
    }

    public RuneAtlasAdapter tint(int argb) {
        this.tintArgb = argb;
        return this;
    }

    public boolean isLastTextureBound() {
        return lastTextureBound;
    }

    public int lastGlTextureId() {
        return lastGlTextureId;
    }

    public int lastCellRendered() {
        return lastCellRendered;
    }

    public String lastUvSummary() {
        return lastUvSummary;
    }

    public ResourceLocation atlasLocation() {
        return atlasLocation;
    }

    public String telemetryLine() {
        return "atlas=" + atlasLocation.toString()
            + ",grid="
            + cols
            + "x"
            + rows
            + ",cell="
            + lastCellRendered
            + ",bound="
            + lastTextureBound
            + ",glTex="
            + lastGlTextureId
            + ",uv="
            + lastUvSummary;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 24 || h < 24) return;

        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        V7ModuleSkinAssets.drawChunkyFrame(0, 0, w, h, tk.outline, tk.accent, 0xFF0C1219);

        int total = cols * rows;
        int cell = Math.floorMod(cellIndexSupplier.getAsInt(), total);
        int col = cell % cols;
        int row = cell / cols;
        float u0 = col / (float) cols;
        float u1 = (col + 1) / (float) cols;
        float v0 = row / (float) rows;
        float v1 = (row + 1) / (float) rows;
        lastCellRendered = cell;
        lastUvSummary = String.format(Locale.ROOT, "[%.2f..%.2f,%.2f..%.2f]", u0, u1, v0, v1);

        int footerH = h >= 44 ? 12 : 0;
        int glyphSize = Math.max(12, Math.min(w - 10, h - footerH - 10));
        int gx = (w - glyphSize) / 2;
        int gy = (h - footerH - glyphSize) / 2;

        // Subtle dark circular/square rune pedestal behind selected glyph
        GuiDraw.drawRect(gx - 2, gy - 2, glyphSize + 4, glyphSize + 4, 0x99162332);
        GuiDraw.drawBorderInsideXYWH(gx - 2, gy - 2, glyphSize + 4, glyphSize + 4, tk.bevelDark);

        int effectiveTint = tintArgb == 0xFFFFFFFF ? tk.accentBright : tintArgb;
        float a = ((effectiveTint >>> 24) & 0xFF) / 255f;
        float r = ((effectiveTint >>> 16) & 0xFF) / 255f;
        float g = ((effectiveTint >>> 8) & 0xFF) / 255f;
        float b = (effectiveTint & 0xFF) / 255f;

        GL11.glPushAttrib(GL11.GL_CURRENT_BIT | GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_TEXTURE_BIT);
        try {
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null && mc.getTextureManager() != null) {
                mc.getTextureManager()
                    .bindTexture(atlasLocation);
                lastGlTextureId = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
                lastTextureBound = lastGlTextureId > 0;
            } else {
                lastGlTextureId = 0;
                lastTextureBound = false;
            }
            GL11.glColor4f(r, g, b, a);
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glTexCoord2f(u0, v0);
            GL11.glVertex2f(gx, gy);
            GL11.glTexCoord2f(u0, v1);
            GL11.glVertex2f(gx, gy + glyphSize);
            GL11.glTexCoord2f(u1, v1);
            GL11.glVertex2f(gx + glyphSize, gy + glyphSize);
            GL11.glTexCoord2f(u1, v0);
            GL11.glVertex2f(gx + glyphSize, gy);
            GL11.glEnd();
        } finally {
            GL11.glColor4f(1f, 1f, 1f, 1f);
            GL11.glPopAttrib();
        }

        if (footerH > 0) {
            String caption = "CELL #" + cell + " (" + col + "," + row + ") " + (lastTextureBound ? "OK" : "UNBOUND");
            UiBehaviors.drawFittedSingleLine(
                caption,
                4,
                h - footerH,
                w - 8,
                footerH,
                lastTextureBound ? tk.accentBright : tk.rowLock,
                true,
                Alignment.Center);
        }
    }
}
