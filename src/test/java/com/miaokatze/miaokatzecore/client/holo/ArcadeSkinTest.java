// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.holo;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.miaokatze.miaokatzecore.holo.HoloPanel;

final class ArcadeSkinTest {

    @Test
    void theScreenNeverOverwritesTheKeysOrScoreboard() {
        ArcadeSkin skin = new ArcadeSkin();
        int[] pixels = new int[ArcadeSkin.WIDTH * ArcadeSkin.HEIGHT];
        for (int n : new int[] { 4, 5, 7 }) {
            assertTrue(skin.update(pixels, n, -1, -1, 0, 120));
            int[] baseline = pixels.clone();
            assertFalse(skin.update(pixels, n, -1, -1, 0, 120));
            skin.clear();
            assertTrue(skin.update(pixels, n, -1, -1, 0, 120));
            assertArrayEquals(baseline, pixels);
            assertEquals(0, pixels[0]);
            for (int i = 0; i < n; ++i) {
                HoloPanel.Key key = HoloPanel.key(i, n, true);
                assertTrue(skin.update(pixels, n, i, -1, 0, 120));
                assertNotEquals(Arrays.hashCode(baseline), Arrays.hashCode(pixels));
                int[] hovered = pixels.clone();
                assertTrue(skin.update(pixels, n, i, i, 0, 120));
                assertFalse(Arrays.equals(hovered, pixels));
                for (int j = 0; j < pixels.length; j++) if (pixels[j] != baseline[j]) {
                    int x = j % ArcadeSkin.WIDTH - ArcadeSkin.WIDTH / 2;
                    int y = j / ArcadeSkin.WIDTH - ArcadeSkin.HEIGHT / 2;
                    assertTrue(Math.abs(x - key.x * 2) <= key.width + 3);
                    assertTrue(Math.abs(y - key.y * 2) <= key.height + 4);
                    assertTrue(y >= 58);
                }
            }
            assertTrue(skin.update(pixels, n, -1, -1, Integer.MAX_VALUE, 0));
            for (int j = ArcadeSkin.WIDTH * 46; j < pixels.length; j++) assertEquals(baseline[j], pixels[j]);
            assertTrue(skin.update(pixels, n, -1, -1, 0, 120));
            assertArrayEquals(baseline, pixels);
        }
    }

    @Test
    void allSheetsFitTheInsetAndOnlyChangedTabsRepaint() {
        ArcadeSkin skin = new ArcadeSkin();
        int[] pixels = new int[ArcadeSkin.WIDTH * ArcadeSkin.HEIGHT];
        for (int n = 1; n <= 5; n++) {
            int previous = 0;
            for (int row = 0; row < n; row++) {
                int center = ArcadeSkin.rowCenter(row, n);
                assertTrue(center - 16 >= 46 && center + 16 < 238);
                assertTrue(center - previous > 32);
                previous = center;
            }
            int key = 0;
            for (int tab = 0; tab < 4; tab++) {
                assertTrue(skin.update(pixels, 4, -1, -1, -1, 0, tab, n));
                assertFalse(skin.update(pixels, 4, -1, -1, -1, 0, tab, n));
                int changed = Arrays.hashCode(pixels);
                assertNotEquals(key, changed);
                key = changed;
            }
        }
    }

    @Test
    void menuToGameReusesTheTextureWithNoStaleControls() {
        ArcadeSkin skin = new ArcadeSkin();
        int[] pixels = new int[ArcadeSkin.WIDTH * ArcadeSkin.HEIGHT];
        for (int count = 2; count <= 4; count++) {
            assertTrue(skin.update(pixels, count, -1, -1, -1, 0));
            int[] initial = pixels.clone();
            assertTrue(skin.update(pixels, 4, 0, -1, 1575, 17));
            assertTrue(skin.update(pixels, count, -1, -1, -1, 0));
            assertArrayEquals(initial, pixels);
            assertTrue(skin.update(initial, count, -1, -1, -1, 0));
        }
    }
}
