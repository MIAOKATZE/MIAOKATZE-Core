// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.firearm;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.IModelCustom;
import net.minecraftforge.client.model.obj.GroupObject;
import net.minecraftforge.client.model.obj.WavefrontObject;

/** Render-thread cache shared by all guns and parts. A failed resource is retried only after reload. */
final class StandardModels {

    private final Map<String, IModelCustom> entries = new HashMap<>();
    private final Function<ResourceLocation, IModelCustom> loader;
    private final BiConsumer<String, RuntimeException> warning;

    StandardModels(Function<ResourceLocation, IModelCustom> loader, BiConsumer<String, RuntimeException> warning) {
        this.loader = loader;
        this.warning = warning;
    }

    IModelCustom get(String path) {
        IModelCustom cached = entries.get(path);
        if (cached != null || entries.containsKey(path)) return cached;
        try {
            IModelCustom model = loader.apply(new ResourceLocation(path));
            if (model == null) throw new IllegalArgumentException("Missing model");
            if (model instanceof WavefrontObject) {
                // Forge appends a null group to empty OBJ files. A trailing empty group has draw mode -1.
                // Fail before renderAll starts a shared tessellator batch.
                List<GroupObject> groups = ((WavefrontObject) model).groupObjects;
                GroupObject last = groups.isEmpty() ? null : groups.get(groups.size() - 1);
                if (last == null || last.faces.isEmpty()) throw new IllegalArgumentException("Missing OBJ faces");
            }
            entries.put(path, model);
            return model;
        } catch (RuntimeException failure) {
            entries.put(path, null);
            warning.accept(path, failure);
            return null;
        }
    }

    void reload() {
        entries.clear();
    }
}
