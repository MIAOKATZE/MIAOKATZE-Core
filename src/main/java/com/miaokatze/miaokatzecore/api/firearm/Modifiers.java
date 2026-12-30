// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.firearm;

/** Accumulates flat bonuses, fractional bonuses and independent multipliers in separate channels. */
public final class Modifiers {

    private double amount;
    private double factor = 1;
    private double scale = 1;

    public Modifiers(double base) {
        amount = finite(base);
    }

    public Modifiers add(double addend, double percent, double multiplier) {
        double nextAmount = finite(amount + addend);
        double nextFactor = finite(factor + percent);
        scale = finite(scale * Math.max(0, finite(multiplier)));
        amount = nextAmount;
        factor = nextFactor;
        return this;
    }

    /** The consumer can apply property-specific limits to this signed result. */
    public double value() {
        return finite(amount * Math.max(0, factor) * scale);
    }

    private static double finite(double value) {
        if (!Double.isFinite(value)) throw new IllegalArgumentException("Non-finite modifier");
        return value;
    }
}
