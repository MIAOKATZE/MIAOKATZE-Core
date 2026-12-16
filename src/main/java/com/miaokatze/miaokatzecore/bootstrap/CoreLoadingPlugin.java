// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.bootstrap;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.spongepowered.asm.lib.ClassReader;
import org.spongepowered.asm.lib.tree.ClassNode;
import org.spongepowered.asm.lib.tree.MethodNode;

import com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader;

import cpw.mods.fml.relauncher.FMLLaunchHandler;
import cpw.mods.fml.relauncher.IFMLLoadingPlugin;

/** Early bootstrap intentionally has no client class references. */
@IFMLLoadingPlugin.MCVersion("1.7.10")
@IFMLLoadingPlugin.Name("MIAOKATZE Core Camera")
@IFMLLoadingPlugin.TransformerExclusions("com.miaokatze.miaokatzecore.bootstrap")
public final class CoreLoadingPlugin implements IFMLLoadingPlugin, IEarlyMixinLoader {

    @Override
    public String getMixinConfig() {
        return "mixins.miaokatzecore.camera.json";
    }

    @Override
    public List<String> getMixins(Set<String> loadedCoreMods) {
        if (!FMLLaunchHandler.side()
            .isClient()) return Collections.emptyList();
        List<String> mixins = new ArrayList<>(
            Arrays.asList(
                "render.TessellatorAccessor",
                "typography.MixinUnicodeFont",
                "render.MixinTessellatorCapture",
                "camera.MixinEntityRenderer",
                "camera.MixinRenderGlobal",
                "camera.MixinMinecraft",
                "camera.MixinMovementInputFromOptions",
                "camera.MixinKeyBinding",
                "camera.MixinEntity",
                "camera.MixinCeleritasViewport",
                "camera.MixinAngelicaRenderSectionManager",
                "camera.MixinAngelicaChunkRenderer",
                "camera.slice.shader.MixinSliceShaderReload"));
        // Probe the resource without loading an optional renderer class during early bootstrap.
        if (getClass().getClassLoader()
            .getResource("com/gtnewhorizons/angelica/client/font/BatchingFontRenderer.class") != null) {
            mixins.add("typography.MixinBatchedFont");
        }
        if (getClass().getClassLoader()
            .getResource("com/gtnewhorizons/angelica/rendering/FpsReducer.class") != null) {
            mixins.add("camera.MixinAngelicaFpsReducer");
        }
        if (getClass().getClassLoader()
            .getResource("com/gtnewhorizons/angelica/rendering/celeritas/AngelicaRenderSectionManager.class") != null) {
            mixins.addAll(
                Arrays.asList(
                    "camera.slice.shader.MixinSliceShaderLoader",
                    "camera.slice.shader.MixinSliceVertexShaderGenerator",
                    "camera.slice.shader.MixinSliceFragmentShaderGenerator",
                    "camera.slice.shader.MixinSliceShaderManager",
                    "camera.slice.shader.MixinSliceDefaultChunkShaderInterface",
                    "camera.slice.shader.MixinSliceTerrainDomain",
                    "camera.slice.shader.MixinSliceTileEntityDomain",
                    "camera.slice.shader.MixinSliceGlProgram",
                    "camera.slice.mesh.MixinAngelicaSliceManager",
                    "camera.slice.mesh.MixinAngelicaSliceTask",
                    "camera.slice.mesh.MixinSliceBuildOutput",
                    "camera.slice.mesh.MixinSliceUploadManager",
                    "camera.slice.mesh.MixinSliceRenderBlocks",
                    "camera.slice.mesh.MixinSliceLightDataCache",
                    "camera.slice.mesh.MixinSliceGTWorldContext",
                    "camera.slice.mesh.MixinSliceSortTask"));
            if (hasMethod(
                getClass().getClassLoader(),
                "com/gtnewhorizons/angelica/rendering/celeritas/CeleritasWorldRenderer.class",
                "replayGlowDepth",
                "(F)V")) {
                mixins.add("camera.slice.shader.MixinSliceTileEntityGlowReplay");
            }
        }
        return mixins;
    }

    public static boolean hasMethod(ClassLoader loader, String classResource, String methodName, String descriptor) {
        if (loader == null) return false;
        try (InputStream stream = loader.getResourceAsStream(classResource)) {
            if (stream == null) return false;
            // The runtime reader also visits NestMembers. Let its native tree choose the matching ASM API.
            ClassNode type = new ClassNode();
            new ClassReader(stream)
                .accept(type, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            for (MethodNode method : type.methods) {
                if (methodName.equals(method.name) && descriptor.equals(method.desc)) return true;
            }
            return false;
        } catch (IOException | IllegalArgumentException unreadable) {
            return false;
        }
    }

    @Override
    public String[] getASMTransformerClass() {
        return new String[0];
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {}

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
