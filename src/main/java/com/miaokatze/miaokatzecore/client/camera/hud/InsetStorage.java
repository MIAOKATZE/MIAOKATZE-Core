// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.hud;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;

import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

/** Optional CubicChunks column access. Bind once per implementation, never ask for an unloaded cube. */
final class InsetStorage {

    private static final ClassValue<InsetStorage> COLUMNS = new ClassValue<InsetStorage>() {

        @Override
        protected InsetStorage computeValue(Class<?> column) {
            try {
                Method loaded = column.getMethod("getLoadedCube", int.class);
                Method storage = loaded.getReturnType()
                    .getMethod("getStorage");
                if (storage.getReturnType() != ExtendedBlockStorage.class) return null;
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                return new InsetStorage(lookup.unreflect(loaded), lookup.unreflect(storage));
            } catch (NoSuchMethodException absent) {
                return null;
            } catch (IllegalAccessException failure) {
                throw new IllegalStateException("Cannot read loaded column " + column.getName(), failure);
            }
        }
    };

    private final MethodHandle loaded, storage;

    private InsetStorage(MethodHandle loaded, MethodHandle storage) {
        this.loaded = loaded;
        this.storage = storage;
    }

    static ExtendedBlockStorage read(Chunk chunk, int row) {
        int height = chunk.worldObj == null ? 256 : chunk.worldObj.getHeight();
        if (row < 0 || row > (height - 1) >> 4) return null;
        if (height > 256) {
            InsetStorage reader = COLUMNS.get(chunk.getClass());
            if (reader != null) return reader.cube(chunk, row);
        }
        ExtendedBlockStorage[] sections = chunk.getBlockStorageArray();
        return row < sections.length ? sections[row] : null;
    }

    private ExtendedBlockStorage cube(Chunk column, int row) {
        try {
            Object cube = loaded.invoke(column, row);
            return cube == null ? null : (ExtendedBlockStorage) storage.invoke(cube);
        } catch (RuntimeException | Error failure) {
            throw failure;
        } catch (Throwable failure) {
            throw new IllegalStateException("Cannot inspect loaded cube", failure);
        }
    }
}
