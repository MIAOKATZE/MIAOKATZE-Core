// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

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
 * Checklist Module 15: {@code SoftGlowAdapter}.
 *
 * <p>
 * Adapts Core's {@code miaokatzecore:textures/misc/glow_soft.png} additive glow halo into a
 * 5-skin verifiable viewport widget & reusable helper:
 * 1. When {@code scenePopulated} is true, renders a real voxel block core with layered additive
 * {@code glow_soft.png} halo ({@code GL_SRC_ALPHA, GL_ONE}) and records texture read + GL bind ID.
 * 2. When {@code scenePopulated} is false (empty host scene), does NOT fabricate a fake glow; instead
 * explicitly records verdict {@code PENDING_HOST_SCENE} ("待证") and displays a clear pending badge.
 */
public final class SoftGlowAdapter extends Widget<SoftGlowAdapter> {

    public static final ResourceLocation CORE_SOFT_GLOW = new ResourceLocation(
        "miaokatzecore",
        "textures/misc/glow_soft.png");

    private final UiSkin.Context skin;
    private final ResourceLocation glowTexture;
    private BooleanSupplier scenePopulated = () -> true;
    private Supplier<String> pendingLabel = () -> "待证 / PENDING";
    private int haloColorArgb = 0xFF7AD9FF;
    private float intensity = 0.85f;
    private boolean lastTextureRead = false;
    private int lastGlTextureId = 0;
    private String lastVerdict = "PENDING_HOST_SCENE";

    public SoftGlowAdapter(UiSkin.Context skin, String name) {
        this(skin, name, CORE_SOFT_GLOW);
    }

    public SoftGlowAdapter(UiSkin.Context skin, String name, ResourceLocation glowTexture) {
        this.skin = skin;
        this.glowTexture = glowTexture == null ? CORE_SOFT_GLOW : glowTexture;
        name(name);
    }

    public SoftGlowAdapter scenePopulated(BooleanSupplier populated) {
        this.scenePopulated = populated == null ? () -> false : populated;
        return this;
    }

    public SoftGlowAdapter pendingLabel(Supplier<String> label) {
        this.pendingLabel = label;
        return this;
    }

    public SoftGlowAdapter haloColor(int argb) {
        this.haloColorArgb = argb;
        return this;
    }

    public SoftGlowAdapter intensity(float intensity) {
        this.intensity = Math.max(0.1f, Math.min(1.5f, intensity));
        return this;
    }

    public boolean isLastTextureRead() {
        return lastTextureRead;
    }

    public int lastGlTextureId() {
        return lastGlTextureId;
    }

    public String lastVerdict() {
        return lastVerdict;
    }

    public String telemetryLine() {
        return "glowTex=" + glowTexture.toString()
            + ",textureRead="
            + lastTextureRead
            + ",glTex="
            + lastGlTextureId
            + ",scenePopulated="
            + scenePopulated.getAsBoolean()
            + ",verdict="
            + lastVerdict;
    }

    /** Static additive soft-glow pass usable by external hosts inside an FBO or 2D/3D overlay. */
    public static int drawSoftHaloPass(ResourceLocation texture, float cx, float cy, float radius, int argb,
        float alphaScale) {
        float r = ((argb >>> 16) & 0xFF) / 255f;
        float g = ((argb >>> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;
        float a = Math.max(0f, Math.min(1f, (((argb >>> 24) & 0xFF) / 255f) * alphaScale));
        int texId = 0;
        GL11.glPushAttrib(GL11.GL_CURRENT_BIT | GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_TEXTURE_BIT);
        try {
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null && mc.getTextureManager() != null) {
                mc.getTextureManager()
                    .bindTexture(texture);
                texId = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            }
            GL11.glColor4f(r, g, b, a);
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glTexCoord2f(0f, 0f);
            GL11.glVertex2f(cx - radius, cy - radius);
            GL11.glTexCoord2f(0f, 1f);
            GL11.glVertex2f(cx - radius, cy + radius);
            GL11.glTexCoord2f(1f, 1f);
            GL11.glVertex2f(cx + radius, cy + radius);
            GL11.glTexCoord2f(1f, 0f);
            GL11.glVertex2f(cx + radius, cy - radius);
            GL11.glEnd();
        } finally {
            GL11.glColor4f(1f, 1f, 1f, 1f);
            GL11.glPopAttrib();
        }
        return texId;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 28 || h < 28) return;

        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        V7ModuleSkinAssets.drawChunkyFrame(0, 0, w, h, tk.outline, tk.accent, 0xFF0A1018);

        boolean populated = scenePopulated.getAsBoolean();
        if (!populated) {
            lastTextureRead = false;
            lastGlTextureId = 0;
            lastVerdict = "PENDING_HOST_SCENE";
            UiBehaviors.drawFittedSingleLine(
                pendingLabel.get(),
                4,
                2,
                w - 8,
                h - 4,
                tk.light ? 0xFFEFE0BF : tk.textPrimary,
                false,
                Alignment.Center);
            return;
        }

        int footerH = h >= 44 ? 12 : 0;
        int cx = w / 2;
        int cy = (h - footerH) / 2;
        float radius = Math.max(14f, Math.min(w, h - footerH) * 0.46f);

        int glowColor = haloColorArgb == 0 ? tk.accentBright : haloColorArgb;
        // Outer additive soft halo + inner bright core halo using Core's real glow_soft.png
        int texId = drawSoftHaloPass(glowTexture, cx, cy, radius, glowColor, 0.72f * intensity);
        drawSoftHaloPass(glowTexture, cx, cy, radius * 0.56f, 0xFFFFFFFF, 0.52f * intensity);
        lastGlTextureId = texId;
        lastTextureRead = texId > 0;
        lastVerdict = lastTextureRead ? "VERIFIED_GLOW_SCENE" : "TEXTURE_UNBOUND";

        // Draw crisp pixel-art isometric voxel crystal inside the halo so bloom contrast is unmistakable
        int vHalf = Math.max(5, Math.min(12, (int) (radius * 0.34f)));
        drawPixelVoxel(cx, cy, vHalf, tk.outline, glowColor);

        if (footerH > 0) {
            String caption = lastTextureRead ? "GLOW HALO OK (tex#" + texId + ")" : "GLOW UNBOUND";
            UiBehaviors.drawFittedSingleLine(
                caption,
                4,
                h - footerH,
                w - 8,
                footerH,
                lastTextureRead ? tk.accentBright : tk.rowLock,
                true,
                Alignment.Center);
        }
    }

    private static void drawPixelVoxel(int cx, int cy, int s, int outline, int glowColor) {
        // Chunky pixel-art 3-face cube silhouette
        GuiDraw.drawRect(cx - s - 1, cy - s - 1, s * 2 + 2, s * 2 + 2, outline);
        // Top lit face
        GuiDraw.drawRect(cx - s, cy - s, s * 2, Math.max(2, s / 2 + 1), 0xFFEAF7FF);
        // Left mid face
        GuiDraw.drawRect(cx - s, cy - s / 2 + 1, s, s + s / 2 - 1, glowColor);
        // Right shaded face
        int shaded = (glowColor & 0xFF000000) | ((((glowColor >> 16) & 0xFF) * 2 / 3) << 16)
            | ((((glowColor >> 8) & 0xFF) * 2 / 3) << 8)
            | ((glowColor & 0xFF) * 2 / 3);
        GuiDraw.drawRect(cx, cy - s / 2 + 1, s, s + s / 2 - 1, shaded);
        // Specular center pip
        GuiDraw.drawRect(cx - 2, cy - 2, 4, 4, 0xCCFFFFFF);
    }
}
