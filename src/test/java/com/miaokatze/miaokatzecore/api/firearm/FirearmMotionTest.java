// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.firearm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import net.jqwik.api.ForAll;
import net.jqwik.api.Property;

import org.junit.jupiter.api.Test;

class FirearmMotionTest {

    @Property(tries = 120)
    void everyLiveClipContributesExactlyOnce(@ForAll long seed) {
        Random random = new Random(seed);
        ShotTimeline track = new ShotTimeline();
        List<long[]> log = new ArrayList<>();
        long now = 100;
        for (int i = 0; i < 100; i++) {
            now += random.nextInt(4) * 1_000_000L;
            float seconds = random.nextInt(5) / 32f;
            boolean last = random.nextBoolean();
            track.add(now, seconds, last);
            if (seconds > 0) log.add(new long[] { now, Math.round(seconds * 1e9), last ? 1 : 0 });
            List<Float> expected = new ArrayList<>();
            for (long[] shot : log) {
                long elapsed = now - shot[0];
                if (elapsed <= shot[1]) expected.add((float) (elapsed * 1e-9) + shot[2]);
            }
            Collections.sort(expected);
            List<Float> actual = new ArrayList<>();
            track.sample(now, (age, finalRound) -> actual.add(age + (finalRound ? 1 : 0)));
            Collections.sort(actual);
            assertEquals(expected, actual);
        }
    }

    @Test
    void receiptRetimesOnlyTheNewestClipAndCannotReviveAnExpiredOne() {
        ShotTimeline track = new ShotTimeline();
        track.add(10, .25f, false);
        track.add(11, .25f, false);
        track.markLatestLast(.5f);
        List<Float> hits = new ArrayList<>();
        ShotTimeline.Visitor observer = (age, last) -> hits.add(last ? age : -age);
        track.sample(500_000_011L, observer);
        track.sample(500_000_012L, observer);
        track.markLatestLast(1f);
        track.sample(500_000_013L, observer);
        assertEquals(Collections.singletonList(.5f), hits);
        track.add(600_000_000L, Float.NaN, true);
        assertEquals(.25f, track.latestAge(850_000_000L));
        track.clear();
        track.add(900_000_000L, .1f, false);
        track.clear();
        track.sample(900_000_000L, observer);
        assertEquals(1, hits.size());
        assertEquals(Float.POSITIVE_INFINITY, track.latestAge(900_000_000L));
    }

    @Property(tries = 180)
    void aHeldAimIsIndependentOfRenderCadence(@ForAll int elapsed) {
        int ticks = Math.floorMod(elapsed, 192) + 1;
        for (double frequency : new double[] { .5, 1.2 }) {
            AimResponse slow = new AimResponse(frequency, 1.2, .5);
            AimResponse fast = new AimResponse(frequency, 1.2, .5);
            slow.sample(0, 80, 30);
            fast.sample(0, 80, 30);
            for (int i = 1; i < ticks; i++) fast.sample(i * 6_000_000L, 80, 30);
            long end = ticks * 6_000_000L;
            float result = slow.sample(end, 80, 30);
            assertEquals(result, fast.sample(end, 80, 30));
            assertEquals(result, slow.sample(end, 80, 40));
            assertTrue(Float.isFinite(result));
            assertEquals(40f, slow.sample(end + 2_000_000_000L, 80, 20));
            assertEquals(80f, slow.sample(1, 80, 20));
            slow.clear();
            assertEquals(55f, slow.sample(end, 55, 30));
        }
    }

    @Test
    void invalidAimDynamicsFailAtDefinitionTime() {
        assertThrows(IllegalArgumentException.class, () -> new AimResponse(0, 1.2, .5));
        assertThrows(IllegalArgumentException.class, () -> new AimResponse(25, 1.2, .5));
        assertThrows(IllegalArgumentException.class, () -> new AimResponse(1.2, .3, Double.NaN));
    }
}
