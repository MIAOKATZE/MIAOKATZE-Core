// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
package com.miaokatze.miaokatzecore.api.tooltip.component;

import java.util.List;

/** Immutable presentation snapshot. New block types (sprites, charts) supply their own client renderer. */
public interface TooltipBlock {

    /** A complete, independently readable representation for non-component consumers. */
    List<String> fallbackLines();
}
