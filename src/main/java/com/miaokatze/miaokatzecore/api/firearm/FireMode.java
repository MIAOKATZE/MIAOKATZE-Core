// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.api.firearm;

import java.util.Locale;

/** What one trigger press asks for. Cadence and ammunition are separate decisions. */
public enum FireMode {

    SEMI,
    BURST,
    AUTO;

    public static FireMode parse(String name) {
        return valueOf(name.toUpperCase(Locale.ROOT));
    }
}
