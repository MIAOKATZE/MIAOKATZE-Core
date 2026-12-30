// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import com.cleanroommc.modularui.drawable.UITexture;

/** Monochrome interface symbols. Machine, item, blueprint and viewport icons use their own renderers. */
public final class V8ControlGlyphs {

    private static final String PATH = "textures/v8controls/controls";
    private static final Map<String, UITexture> ICONS = load();

    private V8ControlGlyphs() {}

    public static UITexture icon(String name) {
        return ICONS.get(name);
    }

    private static Map<String, UITexture> load() {
        Map<String, UITexture> icons = new HashMap<>();
        InputStream stream = V8ControlGlyphs.class.getResourceAsStream("/assets/miaoui/" + PATH + ".txt");
        if (stream == null) throw new IllegalStateException("Missing V8 control glyph index");
        try (BufferedReader in = new BufferedReader(new InputStreamReader(stream, StandardCharsets.US_ASCII))) {
            String name;
            for (int index = 0; (name = in.readLine()) != null; index++) {
                UITexture cell = UITexture.builder()
                    .location("miaoui", PATH + ".png")
                    .imageSize(128, 32)
                    .subAreaXYWH(index % 16 * 8, index / 16 * 8, 7, 7)
                    .nonOpaque()
                    .build();
                icons.put(name, cell);
            }
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot read V8 control glyph index", failure);
        }
        return icons;
    }
}
