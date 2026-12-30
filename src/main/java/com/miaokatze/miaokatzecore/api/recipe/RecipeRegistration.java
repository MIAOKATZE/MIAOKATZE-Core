// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.recipe;

import java.util.List;

/**
 * Process-wide recipe registration. Register callbacks during mod loading; registration never executes them.
 * All main callbacks run in registration order. With GT loaded, Core then derives only their newly added
 * NonCell recipes using the native GT converter; consumer derived callbacks follow in registration order.
 * Callbacks run synchronously once per JVM, not once per world. Item, block and machine registration stays in
 * the consumer's existing early lifecycle. IDs are stable consumer IDs such as {@code gtit}.
 *
 * <p>
 * Duplicate IDs and submissions after execution begins are errors. A failed callback stops the pipeline;
 * partial recipe changes are not rolled back or retried. The public contract deliberately exposes no physical
 * loading event for the {@link #register(String, Runnable) existing pipeline}, so Core can adjust its scheduling
 * independently of consumers.
 *
 * @since 0.1.27
 */
public final class RecipeRegistration {

    static final RecipeRegistrationEngine ENGINE = new RecipeRegistrationEngine();
    static final RecipeRegistrationEngine NATIVE_ASSEMBLY_LINE = new RecipeRegistrationEngine("native-assembly-line");

    private RecipeRegistration() {}

    public static void register(String id, Runnable recipes) {
        register(id, recipes, null);
    }

    /** The optional derived callback may be null. The main callback must not be null. */
    public static void register(String id, Runnable recipes, Runnable derived) {
        ENGINE.register(id, recipes, derived);
    }

    /**
     * Submit native GT assembly line recipes and associated scanner or TecTech research during PostInit, before GT's
     * PostInit handler. The callback executes once at the end of GT's postload, before other mods' LoadComplete.
     * Use the native GT or TecTech adders inside the callback. IDs are unique independently of the late pipeline.
     *
     * @since 0.2.33
     */
    public static void registerNativeAssemblyLine(String id, Runnable recipes) {
        NATIVE_ASSEMBLY_LINE.register(id, recipes, null);
    }

    /** True only after the entire pipeline, including successful finalization, has completed. */
    public static boolean isComplete() {
        return ENGINE.isComplete();
    }

    /** Immutable registration-order snapshot, retained after success or failure for diagnostics. */
    public static List<String> registeredIds() {
        return ENGINE.registeredIds();
    }
}
