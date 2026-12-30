// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.firearm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;

import org.junit.jupiter.api.Test;

public final class FirearmMechanicsTest {

    @Property(tries = 300)
    void everyRoundIsAccountedFor(@ForAll long seed, @ForAll @IntRange(min = 1, max = 100) int capacity) {
        Random random = new Random(seed);
        Magazine magazine = new Magazine(capacity, 0, false);
        int balance = 0;
        for (int i = 0; i < 300; i++) {
            switch (random.nextInt(6)) {
                case 0:
                    int amount = random.nextInt(capacity + 1);
                    int accepted = Math.min(amount, capacity - magazine.magazine());
                    assertEquals(accepted, magazine.load(amount));
                    balance += accepted;
                    break;
                case 1:
                    boolean possible = !magazine.chamber() && magazine.magazine() > 0;
                    assertEquals(possible, magazine.chamberRound());
                    break;
                case 2:
                    if (magazine.chamber() && magazine.missing() == 0)
                        assertThrows(IllegalStateException.class, magazine::openChamber);
                    else magazine.openChamber();
                    break;
                default:
                    Magazine.Bolt bolt = Magazine.Bolt.values()[random.nextInt(3)];
                    boolean canFire = bolt == Magazine.Bolt.MANUAL ? magazine.chamber()
                        : bolt == Magazine.Bolt.OPEN ? magazine.magazine() > 0 : balance > 0;
                    assertEquals(canFire, magazine.fire(bolt));
                    if (canFire) balance--;
            }
            assertEquals(balance, magazine.total());
            assertEquals(capacity, magazine.missing() + magazine.magazine());
            assertTrue(magazine.missing() >= 0 && magazine.magazine() >= 0);
        }
    }

    @Property(tries = 250)
    void cadenceDoesNotDriftOrCatchUp(@ForAll @IntRange(min = 1, max = 1200) int rpm) {
        long start = 1234567890;
        ShotClock clock = new ShotClock(start);
        for (int i = 0; i < 200; i++) {
            long tick = start + (1200L * i + rpm - 1) / rpm;
            assertTrue(clock.ready(tick));
            assertFalse(clock.ready(tick - 1));
            clock.advance(tick, ShotClock.interval(rpm));
            assertFalse(clock.ready(tick));
        }
        long resume = (long) clock.nextShot() + 1000;
        clock.advance(resume, 2.5);
        assertEquals(resume + 2.5, clock.nextShot());
        clock.delayUntil(resume + 4);
        assertEquals(resume + 4, clock.nextShot());
        assertThrows(IllegalStateException.class, () -> clock.advance(resume, 1));
    }

    @Test
    void routesAndVariantsAreOrderedAndFrozen() {
        Map<String, Integer> entries = new LinkedHashMap<>();
        entries.put("a", 1);
        entries.put("b", 2);
        entries.put("c", 3);
        FirearmCatalog.Builder<String, Integer, Integer, Integer> rules = FirearmCatalog
            .builder(entries, entries, entries);
        entries.clear();
        FirearmCatalog<String, Integer, Integer, Integer> catalog = rules.direct("a", "b")
            .rail("a", "rail", "c")
            .variant("a", "c")
            .variant("a", "b")
            .variant("a", "c")
            .build();
        rules.direct("a", "c")
            .rail("a", "other", "c");
        assertTrue(catalog.direct("a", "b"));
        assertFalse(catalog.direct("a", "c"));
        assertTrue(catalog.canMount("a", "c"));
        assertTrue(catalog.allows("a", "c", "rail"));
        assertFalse(catalog.allows("a", "b", "rail"));
        assertFalse(catalog.allows("a", "c", "other"));
        assertEquals(Arrays.asList("a", "c", "b"), catalog.rounds("a"));
        assertTrue(
            catalog.rounds("c")
                .isEmpty());
        assertThrows(
            UnsupportedOperationException.class,
            () -> catalog.guns()
                .clear());
        assertThrows(
            UnsupportedOperationException.class,
            () -> catalog.rounds("a")
                .clear());
        assertThrows(IllegalArgumentException.class, () -> rules.rail("a", "rail", "unknown"));
    }

    @Test
    void modifierChannelsComposeBeforeClamping() {
        assertEquals(
            30,
            new Modifiers(6).add(2, -.5, 2)
                .add(2, 1, 1)
                .value());
        assertEquals(
            0,
            new Modifiers(9).add(2, 1, -2)
                .add(1, 0, -3)
                .value());
        assertEquals(
            0,
            new Modifiers(10).add(0, -2, 1)
                .value());
        assertThrows(IllegalArgumentException.class, () -> new Modifiers(5).add(0, Double.NaN, 1));
        assertThrows(
            IllegalArgumentException.class,
            () -> new Modifiers(Double.MAX_VALUE).add(0, 0, 2)
                .value());
    }
}
