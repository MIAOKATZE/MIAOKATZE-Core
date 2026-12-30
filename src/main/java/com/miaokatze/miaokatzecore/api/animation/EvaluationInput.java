// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.animation;

/**
 * Absolute local time in integer milliseconds; negative times clamp to the
 * first pose.
 */
public final class EvaluationInput {

    public final long localTimeMs;

    public EvaluationInput(long localTimeMs) {
        this.localTimeMs = localTimeMs;
    }
}
