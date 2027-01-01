// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.holo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.FloatBuffer;
import java.util.Arrays;
import java.util.List;

import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;

import org.junit.jupiter.api.Test;

import com.miaokatze.miaokatzecore.holo.HoloView;
import com.miaokatze.miaokatzecore.holo.Holograms;

class HoloLayoutTest {

    @Test
    void localCountdownSnapshotsTextAndUsesTheSuppliedDeadlineWithoutPublishing() {
        List<String> lines = Arrays.asList("First", "Second");
        HoloView view = HoloView.localCountdown(lines, 86400000L, 6);
        lines.set(0, "Changed");
        assertEquals(Arrays.asList("First", "Second"), view.lines);
        assertEquals("countdown", view.kind);
        assertEquals(6, view.range);
        assertEquals("24:00:00", HoloLayout.time(HoloLayout.secondsLeft(view.value, 0), true));
        assertEquals("00:00:01", HoloLayout.time(HoloLayout.secondsLeft(view.value, 86399999), true));
        assertEquals("00:00:00", HoloLayout.time(HoloLayout.secondsLeft(view.value, 86400000), true));
        HologramRenderer.drawLocal(view, 0, 1, 0, 86399999);
        assertTrue(
            Holograms.visible()
                .isEmpty());
        assertTrue(
            Holograms.ids()
                .isEmpty());
        assertThrows(IllegalArgumentException.class, () -> HoloView.localCountdown(lines, 0, 6));
        assertThrows(IllegalArgumentException.class, () -> HoloView.localCountdown(lines, 1, 3));
    }

    @Property
    void barOnlyCompletesAtTheLimit(@ForAll @IntRange(min = 1, max = 1000000000) int max,
        @ForAll @IntRange(min = 0) int value) {
        assertEquals(Math.min(116L, 116L * value / max), HoloLayout.progress(value, max, 116));
        assertTrue(HoloLayout.progress(max - 1, max, 116) < 116);
        assertEquals(116, HoloLayout.progress(max, max, 116));
    }

    @Property
    void gameClockRepeatsAndStaysWithinOneDay(@ForAll int ticks) {
        long minute = HoloLayout.minuteOfDay(ticks);
        assertTrue(minute >= 0 && minute < 1440);
        assertEquals(minute, HoloLayout.minuteOfDay(ticks + 24000L));
    }

    @Test
    void clockAndCountdownBoundaries() {
        assertEquals(360, HoloLayout.minuteOfDay(0));
        assertEquals(720, HoloLayout.minuteOfDay(6000));
        assertEquals(1439, HoloLayout.minuteOfDay(17999));
        assertEquals(0, HoloLayout.minuteOfDay(18000));
        assertEquals("00:00:00", HoloLayout.time(0, true));
        assertEquals("06:05", HoloLayout.time(21900, false));
        assertEquals("100:01:01", HoloLayout.time(360061, true));
        assertEquals(2, HoloLayout.secondsLeft(2500, 1499));
        assertEquals(1, HoloLayout.secondsLeft(2500, 1500));
        assertEquals(1, HoloLayout.secondsLeft(2500, 2499));
        assertEquals(0, HoloLayout.secondsLeft(2500, 2500));
        assertEquals(0, HoloLayout.secondsLeft(2500, 2501));
    }

    @Property
    void renderedBallotIncludesViewRoll(@ForAll @IntRange(min = -179, max = 180) int roll,
        @ForAll @IntRange(min = 4, max = 94) int x, @ForAll @IntRange(min = -5, max = 5) int y) {
        assertEquals(4, HoloLayout.pick(model(x, y, 4, roll), 95));
        assertEquals(-4, HoloLayout.pick(model(-x, y, 4, roll), 95));
    }

    @Test
    void centerGapOutOfRangeAndWrongRowsDoNotSwallowClicks() {
        assertEquals(0, HoloLayout.pick(model(0, 0, 3, 0), 40));
        assertEquals(0, HoloLayout.pick(model(41, 0, 3, 0), 40));
        assertEquals(0, HoloLayout.pick(model(5, -12, 3, 0), 40));
        assertEquals(0, HoloLayout.pick(model(5, 0, -3, 0), 40));
        assertEquals(0, HoloLayout.pick(model(5, 0, 7, 0), 40));
        assertEquals(0, HoloLayout.pick(FloatBuffer.allocate(16), 40));
    }

    private static FloatBuffer model(double x, double y, float distance, int roll) {
        double a = Math.cos(Math.toRadians(roll)) * HoloLayout.SCALE;
        double b = Math.sin(Math.toRadians(roll)) * HoloLayout.SCALE;
        FloatBuffer buffer = FloatBuffer.allocate(16);
        buffer.put(0, (float) a)
            .put(1, (float) b);
        buffer.put(4, (float) -b)
            .put(5, (float) a);
        buffer.put(12, (float) (-a * x + b * y));
        buffer.put(13, (float) (-b * x - a * y));
        buffer.put(14, -distance);
        return buffer;
    }
}
