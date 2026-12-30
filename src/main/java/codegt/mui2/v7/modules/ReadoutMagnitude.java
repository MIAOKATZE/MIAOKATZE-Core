// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;

/** Decimal display labels for integral readings. Callers retain the exact value for actions and tooltips. */
public final class ReadoutMagnitude {

    private static final String[] SUFFIX = { "", "K", "M", "G", "T" };
    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1000);
    private static final MathContext THREE_DIGITS = new MathContext(3, RoundingMode.HALF_UP);

    private ReadoutMagnitude() {}

    public static String compact(long value) {
        return compact(BigInteger.valueOf(value));
    }

    public static String compact(BigInteger value) {
        BigDecimal number = new BigDecimal(value);
        int group = Math.min((number.precision() - 1) / 3, SUFFIX.length - 1);
        if (group == 0) return value.toString();
        BigDecimal scaled = number.movePointLeft(group * 3)
            .setScale(1, RoundingMode.HALF_UP);
        if (group < SUFFIX.length - 1 && scaled.abs()
            .compareTo(THOUSAND) >= 0) {
            group++;
            scaled = scaled.movePointLeft(3);
        }
        return scaled.stripTrailingZeros()
            .toPlainString() + SUFFIX[group];
    }

    /** Bounded face text for an arbitrary-size reading whose T mantissa no longer fits the glass. */
    public static String scientific(BigInteger value) {
        if (value.signum() == 0) return "0";
        BigDecimal rounded = new BigDecimal(value).round(THREE_DIGITS);
        int exponent = rounded.precision() - rounded.scale() - 1;
        return rounded.movePointLeft(exponent)
            .setScale(2, RoundingMode.UNNECESSARY)
            .toPlainString() + "E"
            + exponent;
    }
}
