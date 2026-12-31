// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

class FramebufferReadTest {

    @Test
    void indexedQueryAvoidsTheWindowCacheEvenForAttachmentZero() {
        assertEquals(GL20.GL_DRAW_BUFFER0, FramebufferRead.selector(true));
        assertEquals(GL11.GL_DRAW_BUFFER, FramebufferRead.selector(false));
        assertTrue(FramebufferRead.readable(1, GL30.GL_COLOR_ATTACHMENT0));
        assertFalse(FramebufferRead.readable(1, GL11.GL_BACK));
        assertTrue(FramebufferRead.readable(0, GL11.GL_BACK));
    }

    @Test
    void windowAndOffscreenSelectorsNeverCross() {
        for (int color = 0; color <= 0xffff; color++) {
            boolean attachment = color >= 0x8ce0 && color <= 0x8cff;
            assertEquals(attachment, FramebufferRead.readable(27, color));
            assertEquals(attachment, FramebufferRead.readable(-1, color));
            assertEquals(color >= 0x400 && color <= 0x407, FramebufferRead.readable(0, color));
        }
    }
}
