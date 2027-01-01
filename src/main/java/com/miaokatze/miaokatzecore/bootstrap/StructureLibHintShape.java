// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.bootstrap;

import static com.miaokatze.miaokatzecore.bootstrap.BlockRendererPreviewMixinPlugin.calls;
import static com.miaokatze.miaokatzecore.bootstrap.BlockRendererPreviewMixinPlugin.method;

import java.io.IOException;
import java.io.InputStream;

import org.spongepowered.asm.lib.ClassReader;
import org.spongepowered.asm.lib.Opcodes;
import org.spongepowered.asm.lib.tree.ClassNode;

/** The publication, sorting and batch hooks share one lifecycle. Decline an incomplete renderer. */
final class StructureLibHintShape {

    private static final String PROXY = "com/gtnewhorizon/structurelib/ClientProxy";
    static final boolean SUPPORTED = supports(StructureLibHintShape.class.getClassLoader());

    private StructureLibHintShape() {}

    static boolean supports(ClassLoader loader) {
        try {
            return matches(read(loader, ""), read(loader, "$FMLEventHandler"), read(loader, "$ForgeEventHandler"));
        } catch (IOException | RuntimeException | LinkageError unavailable) {
            return false;
        }
    }

    static ClassNode read(ClassLoader loader, String suffix) throws IOException {
        try (InputStream in = loader.getResourceAsStream(PROXY + suffix + ".class")) {
            if (in == null) throw new IOException("Missing StructureLib hint handler");
            ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, ClassReader.SKIP_FRAMES);
            return node;
        }
    }

    static boolean matches(ClassNode proxy, ClassNode ticks, ClassNode forge) {
        if (proxy.fields.stream()
            .noneMatch(
                f -> "allHintsDirty".equals(f.name) && "Z".equals(f.desc)
                    && (f.access & (Opcodes.ACC_STATIC | Opcodes.ACC_FINAL)) == Opcodes.ACC_STATIC))
            return false;
        return method(proxy, "endHinting", "(Lnet/minecraft/world/World;)V")
            && calls(proxy, "endHinting", PROXY + "$HintGroup", "setCreationTime", "(I)V") == 1
            && method(ticks, "onClientTick", "(Lcpw/mods/fml/common/gameevent/TickEvent$ClientTickEvent;)V")
            && calls(ticks, "onClientTick", "java/util/List", "sort", "(Ljava/util/Comparator;)V") == 1
            && calls(
                forge,
                "onRenderWorldLast",
                "net/minecraft/client/renderer/Tessellator",
                "startDrawing",
                "(I)V",
                "func_78371_b") == 3
            && forge.methods.stream()
                .anyMatch(
                    m -> "onRenderWorldLast".equals(m.name)
                        && "(Lnet/minecraftforge/client/event/RenderWorldLastEvent;)V".equals(m.desc)
                        && m.localVariables != null
                        && m.localVariables.stream()
                            .filter(v -> "cubeDrawn".equals(v.name) && "I".equals(v.desc))
                            .count() == 1);
    }
}
