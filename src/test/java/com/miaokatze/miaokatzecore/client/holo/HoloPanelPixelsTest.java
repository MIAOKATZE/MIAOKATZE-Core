// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.holo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.miaokatze.miaokatzecore.holo.HoloPanel;

class HoloPanelPixelsTest {

    @Test
    void preserveRowOrderRgbAndTransparencyWithoutUploadingDuplicateFrames() {
        int[] pixels = new int[HoloPanel.GAME_WIDTH * HoloPanel.GAME_HEIGHT];
        int[] texture = new int[pixels.length];
        pixels[0] = 0xFF0000;
        pixels[HoloPanel.GAME_WIDTH - 1] = 0x00FF00;
        pixels[HoloPanel.GAME_WIDTH] = 0x0000FF;
        pixels[pixels.length - 1] = 0x080F1A;
        assertTrue(PanelRows.updatePixels(pixels, texture));
        assertEquals(0xFFFF0000, texture[0]);
        assertEquals(0xFF00FF00, texture[255]);
        assertEquals(0xFF0000FF, texture[256]);
        assertEquals(0xFF080F1A, texture[24575]);
        assertEquals(0, texture[1]);
        assertEquals(0xFF0000, pixels[0]);
        assertFalse(PanelRows.updatePixels(pixels.clone(), texture));
        Arrays.fill(pixels, 0);
        assertTrue(PanelRows.updatePixels(pixels, texture));
        assertTrue(Arrays.equals(pixels, texture));
        assertFalse(PanelRows.updatePixels(pixels, texture));
    }
}
