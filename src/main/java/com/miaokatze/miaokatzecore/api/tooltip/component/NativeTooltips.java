// SPDX-License-Identifier: AGPL-3.0-only
package com.miaokatze.miaokatzecore.api.tooltip.component;

/** Opt-in component bridge. No client or optional library types enter the common API. */
public final class NativeTooltips {

    public interface Backend {

        /** Register an immutable snapshot for actual rendering only; never retain the ItemStack. */
        boolean prepare(String itemKey, TooltipPageBody page);
    }

    private static volatile Backend backend;

    private NativeTooltips() {}

    public static void install(Backend clientBackend) {
        backend = clientBackend;
    }

    static void publish(TooltipPageBody body) {
        Backend target = backend;
        if (target != null) target.prepare(body.key, body);
    }
}
