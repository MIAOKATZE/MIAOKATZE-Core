// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.bootstrap;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.spongepowered.asm.lib.tree.ClassNode;
import org.spongepowered.asm.lib.tree.MethodNode;

class StructureLibHintShapeTest {

    @Test
    void requiresAllThreeNativeHooksAndTheLiveBatchCounter() throws Exception {
        ClassLoader loader = getClass().getClassLoader();
        assertFalse(StructureLibHintShape.supports(new ClassLoader(null) {}));
        ClassNode proxy = StructureLibHintShape.read(loader, "");
        ClassNode ticks = StructureLibHintShape.read(loader, "$FMLEventHandler");
        ClassNode forge = StructureLibHintShape.read(loader, "$ForgeEventHandler");
        assertTrue(StructureLibHintShape.matches(proxy, ticks, forge));
        for (ClassNode type : new ClassNode[] { proxy, ticks, forge }) {
            MethodNode hook = type.methods.stream()
                .filter(
                    m -> m.name.equals("endHinting") || m.name.equals("onClientTick")
                        || m.name.equals("onRenderWorldLast"))
                .findFirst()
                .get();
            String original = hook.desc;
            hook.desc = "(I)V";
            assertFalse(StructureLibHintShape.matches(proxy, ticks, forge));
            hook.desc = original;
        }
        forge.methods.forEach(
            m -> { if (m.localVariables != null) m.localVariables.removeIf(v -> v.name.equals("cubeDrawn")); });
        assertFalse(StructureLibHintShape.matches(proxy, ticks, forge));
    }
}
