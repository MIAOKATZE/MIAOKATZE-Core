// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;

import org.junit.jupiter.api.Test;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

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

    @Test
    void onlyTheSelectedAttachmentMayBePresentOnAnUnindexedTarget() {
        for (int mask = 0; mask < 256; mask++) {
            final int images = mask;
            for (int selected = -1; selected <= 8; selected++) {
                assertEquals(
                    selected >= 0 && selected < 8 && mask == (1 << selected),
                    FramebufferRead.unique(
                        GL30.GL_COLOR_ATTACHMENT0 + selected,
                        8,
                        slot -> (images & (1 << (slot - GL30.GL_COLOR_ATTACHMENT0))) != 0));
            }
        }
    }

    @Test
    void modernClassesDoNotLinkUnmappedLegacyCalls() throws Exception {
        String client = "/com/miaokatze/miaokatzecore/client/";
        for (String path : new String[] { client + "render/FramebufferRead", client + "render/FramebufferRead$Sdl",
            client + "miaovisonlite/MiaoVisonLiteTarget", "/codegt/mui2/v7/modules/DisplayPixelSurface$Surface" }) {
            try (InputStream in = getClass().getResourceAsStream(path + ".class")) {
                ClassNode type = new ClassNode();
                new ClassReader(in).accept(type, ClassReader.SKIP_DEBUG);
                for (MethodNode method : type.methods)
                    for (AbstractInsnNode instruction : method.instructions.toArray()) {
                        if (!(instruction instanceof MethodInsnNode)) continue;
                        MethodInsnNode call = (MethodInsnNode) instruction;
                        assertFalse(
                            call.name.equals("glGetFramebufferAttachmentParameteriEXT")
                                || call.name.equals("glBlitFramebufferEXT")
                                || (call.name.equals("glBlitFramebuffer")
                                    && call.owner.endsWith("/ARBFramebufferObject")),
                            path + "." + method.name + " -> " + call.name);
                    }
            }
        }
    }
}
