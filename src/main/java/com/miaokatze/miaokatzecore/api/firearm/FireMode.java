// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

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
