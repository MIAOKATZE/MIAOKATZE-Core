// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.slice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

import com.miaokatze.miaokatzecore.api.camera.Cutaway;
import com.miaokatze.miaokatzecore.api.camera.Cutaway.Focus;
import com.miaokatze.miaokatzecore.api.camera.Cutaway.Window;
import com.miaokatze.miaokatzecore.api.camera.HeightSlice;

class AutomaticCutawayStabilityTest {

    private static final long MS = 1_000_000L;
    private static final Focus PLAYER = new Focus(0, 75, 0);
    private final AutomaticCutaway.Stability state = new AutomaticCutaway.Stability();

    private void observe(int ceiling, long ms) {
        state.observe(HeightSlice.automatic(ceiling, Cutaway.NONE), ms * MS, PLAYER, null);
    }

    private void at(long ms, int ceiling) {
        assertEquals(
            ceiling,
            state.poll(ms * MS)
                .maximumY());
    }

    private void enter() {
        observe(82, -200);
        at(0, 82);
    }

    @Test
    void briefNetherStepNeverRaisesTheCeiling() {
        enter();
        observe(83, 0);
        at(1500, 82);
        observe(82, 1500);
        at(2000, 82);
        observe(83, 2100);
        observe(83, 3000);
        at(3749, 82);
        at(3750, 83);
        observe(82, 3751);
        at(3751, 82);
    }

    @Test
    void aTwoBlockLedgeDuringAnOrbitCannotFlashBetweenSurveys() {
        enter();
        for (int ms : new int[] { 0, 107, 217, 317, 432, 1014, 1126 }) {
            observe(84, ms);
            at(ms, 82);
        }
        at(1214, 82);
        observe(83, 1344);
        observe(82, 1573);
        at(3000, 82);
        observe(84, 3001);
        at(4650, 82);
        at(4651, 84);
        observe(80, 4652);
        at(4652, 80);
    }

    @Test
    void resumingALevelWalkRechecksThePendingLedgeFromTheNewPosition() {
        enter();
        observe(83, 0);
        at(1650, 83);
        observe(85, 1800);
        state.resumeAfterPause(3260 * MS);
        observe(85, 3260);
        at(3460, 83);
        observe(84, 3580);
        observe(83, 3900);
        at(6000, 83);
        observe(85, 6100);
        state.resumeAfterPause(6300 * MS);
        observe(85, 6300);
        at(7949, 83);
        at(7950, 85);
        observe(82, 7951);
        at(7951, 82);
    }

    @Test
    void pausingWithAHigherReadingCannotLeaveAnEarlierLedgeQueued() {
        enter();
        observe(83, 0);
        observe(84, 100);
        observe(86, 300);
        state.resumeAfterPause(1100 * MS);
        observe(86, 1100);
        at(1300, 82);
        observe(83, 1400);
        observe(82, 1600);
        at(3100, 82);
    }

    @Test
    void walkingUnderTheSameRoofConfirmsEntryBeforeTheFullDelay() {
        HeightSlice a = HeightSlice.automatic(Integer.MAX_VALUE, new Cutaway(new Window(0, 80, 0, 4, 81, 4)));
        HeightSlice b = HeightSlice.automatic(Integer.MAX_VALUE, new Cutaway(new Window(6, 82, 0, 8, 83, 4)));
        state.observe(a, 0, PLAYER, null);
        state.observe(b, 103 * MS, PLAYER, null);
        assertFalse(
            state.poll(140 * MS)
                .enabled());
        state.reset();
        state.observe(a, 0, PLAYER, null);
        state.observe(a, 103 * MS, PLAYER, null);
        assertSame(a, state.poll(103 * MS));
        state.observe(HeightSlice.disabled(), 120 * MS, PLAYER, null);
        assertSame(a, state.poll(510 * MS));
        assertFalse(
            state.poll(520 * MS)
                .enabled());
    }

    @Test
    void aRepeatedTwoBlockStepIsNotAContinuedAscent() {
        enter();
        observe(83, 0);
        observe(84, 100);
        observe(84, 1200);
        at(1300, 82);
        at(1749, 82);
        at(1750, 84);
    }

    @Test
    void heightChangesRestartEntryAndRiseButRoofMovementKeepsTheDeadline() {
        observe(81, 0);
        observe(82, 180);
        assertFalse(
            state.poll(379 * MS)
                .enabled());
        at(380, 82);
        observe(90, 400);
        observe(83, 750);
        at(1799, 82);
        observe(86, 1799);
        HeightSlice roof = HeightSlice.automatic(86, new Cutaway(new Window(2, 78, 2, 4, 79, 4)));
        state.observe(roof, 2000 * MS, PLAYER, null);
        at(2998, 82);
        assertSame(roof, state.poll(2999 * MS));
    }

    @Test
    void steadyAscentAdvancesOnlyToConfirmedStepsAndSettlesWithoutMoreSurveys() {
        enter();
        for (int i = 0; i <= 20; i++) {
            observe(83 + i, i * 100);
            at(i * 100, i < 13 ? 82 : 84);
        }
        at(3200, 103);
    }

    @Test
    void lowerRockAndClimbingPlayerBypassTheTimerAndDiscardOldSteps() {
        enter();
        observe(84, 0);
        observe(85, 100);
        observe(86, 200);
        observe(80, 300);
        at(300, 80);
        at(700, 80);
        observe(81, 800);
        assertFalse(state.safeAt(0, 80, 0));
        state.observe(HeightSlice.automatic(81, Cutaway.NONE), 810 * MS, new Focus(0, 80, 0), null);
        at(810, 81);
    }

    @Test
    void anOlderStepCannotOvertakeThePlayerOrSurviveAWorldReset() {
        observe(82, 0);
        observe(83, 100);
        observe(84, 200);
        assertFalse(state.safeAt(0, 83, 0));
        state.observe(HeightSlice.automatic(84, Cutaway.NONE), 250 * MS, new Focus(0, 83, 0), null);
        assertFalse(
            state.poll(300 * MS)
                .enabled());
        at(400, 84);
        observe(85, 500);
        observe(86, 600);
        observe(87, 700);
        state.reset();
        assertFalse(
            state.poll(2000 * MS)
                .enabled());
    }
}
