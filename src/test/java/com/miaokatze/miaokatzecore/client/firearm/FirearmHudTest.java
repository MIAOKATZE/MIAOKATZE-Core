// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.firearm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;

import org.junit.jupiter.api.Test;

class FirearmHudTest {

    @Property
    void filledSegmentsMatchUncompressedAmmunition(@ForAll @IntRange(min = 1) int capacity,
        @ForAll @IntRange(min = 0) int rounds) {
        int cells = Math.min(28, capacity);
        int expected = 0;
        for (int i = 0; i < cells; i++) if ((long) i * capacity < (long) rounds * cells) expected++;
        assertEquals(expected, FirearmHud.segments(capacity, rounds));
    }

    @Test
    void focusNarrowsAndRecoilSettles() {
        assertEquals(8, FirearmHud.gap(0, 0));
        assertEquals(5, FirearmHud.gap(0, Float.POSITIVE_INFINITY));
        for (int t = 0; t < 20; t++) {
            assertEquals(2, FirearmHud.gap(1, t));
            assertTrue(FirearmHud.gap(.35f, t) >= FirearmHud.gap(.35f, t + 1));
        }
    }
}
