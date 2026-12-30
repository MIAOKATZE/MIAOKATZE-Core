// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.function.BooleanSupplier;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.drawable.UITexture;
import com.miaokatze.miaoui.skin.UiSkin;

/** A skin's 16px surround for a caller-owned 12px action glyph. */
public final class PixelActionMark {

    public static final int SIZE = 16;
    public static final int GLYPH_SIZE = 12;
    private static final int LABEL_MIN_WIDTH = 42;
    private final UITexture face;
    private final boolean lightSurface;

    public PixelActionMark(UiSkin.Context skin) {
        lightSurface = V7ModuleSkinAssets.tokens(skin).light;
        if (V8ControlSurfaces.isMounted(skin)) {
            face = V8ControlSurfaces.texture(skin, V8ControlSurfaces.Surface.BADGE);
        } else {
            face = UITexture.builder()
                .location(
                    "miaoui",
                    "textures/v7modules/" + V7ModuleSkinAssets.normalizeSkinId(skin) + "/action_mark.png")
                .imageSize(SIZE, SIZE)
                .fullImage()
                .nonOpaque()
                .build()
                .withColorOverride(0xFFFFFFFF);
        }
    }

    public boolean isLightSurface() {
        return lightSurface;
    }

    public IDrawable overlay(IDrawable glyph, IDrawable caption, BooleanSupplier expanded) {
        return (context, x, y, width, height, theme) -> {
            if (width < GLYPH_SIZE || height < GLYPH_SIZE) {
                if (caption != null) caption.draw(context, x, y, width, height, theme);
                return;
            }
            int size = Math.min(width, height) < SIZE ? GLYPH_SIZE : SIZE;
            boolean labeled = caption != null && width >= LABEL_MIN_WIDTH && expanded.getAsBoolean();
            int markX = labeled ? x + 3 : x + (width - size) / 2;
            int markY = y + (height - size) / 2;
            if (size == SIZE) face.draw(context, markX, markY, SIZE, SIZE, theme);
            int inset = (size - GLYPH_SIZE) / 2;
            glyph.draw(context, markX + inset, markY + inset, GLYPH_SIZE, GLYPH_SIZE, theme);
            if (labeled) {
                int labelOffset = 3 + size;
                caption.draw(context, x + labelOffset, y, width - labelOffset, height, theme);
            }
        };
    }
}
