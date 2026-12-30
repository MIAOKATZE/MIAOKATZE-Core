// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.api.tooltip;

import java.nio.file.Files;
import java.nio.file.Path;

/** First-look control hints are recorded on GUI close. */
public final class TooltipPreferenceContracts {

    public static void run() throws Exception {
        Path dir = Files.createTempDirectory("tooltip-pages");
        Path file = dir.resolve("preferences.properties");
        try {
            TooltipPages.load(file);
            require(
                !TooltipPages.controlLabel("refund", "scope")
                    .startsWith("§"));
            TooltipPages.controlRendered("refund");
            require(
                TooltipPages.controlLabel("refund", "scope")
                    .startsWith("§e"));
            require(!Files.exists(file)); // A draw observation may not synchronously create the preference file.
            TooltipPages.flush();
            require(Files.isRegularFile(file));
            TooltipPages.load(file);
            TooltipPages.controlRendered("refund");
            require(
                !TooltipPages.controlLabel("refund", "scope")
                    .startsWith("§"));
        } finally {
            Files.deleteIfExists(file);
            Files.delete(dir);
        }
    }

    private static void require(boolean condition) {
        if (!condition) throw new AssertionError("per-item tooltip preference contract");
    }
}
