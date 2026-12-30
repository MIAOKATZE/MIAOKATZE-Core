// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.
package com.miaokatze.miaokatzecore.client.items;

/** Compatibility bootstrap; Tooltip controls and render integration now live in the dedicated module. */
public final class TooltipInput {

    private TooltipInput() {}

    public static void install() {
        com.miaokatze.miaokatzecore.client.tooltip.TooltipController.install();
    }
}
