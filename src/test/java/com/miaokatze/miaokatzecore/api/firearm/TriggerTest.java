// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.firearm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;

import org.junit.jupiter.api.Test;

class TriggerTest {

    @Property(tries = 150)
    void repeatingAHeldPressNeverRefillsAFiniteSeries(@ForAll @IntRange(min = 1, max = 100) int count,
        @ForAll boolean requireHold) {
        for (FireMode mode : FireMode.values()) {
            Trigger trigger = new Trigger(mode, count, requireHold);
            int shots = 0;
            for (int tick = 0; tick < 120; tick++) {
                trigger.press(tick, true);
                if (trigger.wantsShot()) {
                    shots++;
                    assertEquals(mode == FireMode.BURST && shots < count, trigger.paid());
                }
            }
            assertEquals(mode == FireMode.AUTO ? 120 : mode == FireMode.SEMI ? 1 : count, shots);
            assertTrue(trigger.held());
            trigger.release(120);
            assertFalse(trigger.wantsShot());
            assertThrows(IllegalStateException.class, trigger::paid);
        }
    }

    @Test
    void aShortBurstCannotBeBankedOrExtended() {
        Trigger held = new Trigger(FireMode.BURST, 3, true);
        held.press(8, true);
        held.release(9.1);
        assertFalse(held.wantsShot());
        held.press(10, true);
        held.release(11);
        assertFalse(held.paid());
        held.press(12, true);
        assertTrue(held.paid());
        held.release(13);
        assertFalse(held.wantsShot());
        Trigger fixed = new Trigger(FireMode.BURST, 3, false);
        fixed.press(12, true);
        assertTrue(fixed.paid());
        fixed.release(13);
        fixed.press(13, true);
        assertTrue(fixed.paid());
        assertFalse(fixed.paid());
        assertFalse(fixed.wantsShot());
    }

    @Test
    void blockedPressDryFireAndHeartbeatHaveSeparateEffects() {
        Trigger trigger = new Trigger(FireMode.SEMI, 1, false);
        trigger.press(0, false);
        trigger.press(1, true);
        assertFalse(trigger.wantsShot());
        trigger.release(2);
        trigger.press(2, true);
        assertTrue(trigger.wantsShot());
        trigger.discard();
        trigger.heartbeat(10);
        assertFalse(trigger.stale(30, 20));
        assertTrue(trigger.stale(31, 20));
        assertFalse(trigger.wantsShot());
        trigger.cancel();
        assertFalse(trigger.held());
        assertFalse(trigger.stale(40, 20));
    }
}
