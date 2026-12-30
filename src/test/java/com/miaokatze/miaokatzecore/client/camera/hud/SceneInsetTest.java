// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.hud;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SceneInsetTest {

    @Test
    void cadenceAndCoalescing() {
        for (int hz : new int[] { 15, 24, 30, 45, 60, 144 }) {
            for (int fps : new int[] { 0, 15, 24, 30, 45, 60 }) {
                SceneInset.Schedule s = new SceneInset.Schedule();
                int work = 0;
                for (int i = 0; i < hz * 10; i++) {
                    long now = Long.MAX_VALUE - 1234 + i * 1_000_000_000L / hz;
                    if (s.due(now, fps, 1)) {
                        s.complete(now, fps, 1, s.reset(now, fps, 1));
                        work++;
                    }
                    assertFalse(s.due(now, fps, 1));
                }
                assertEquals(Math.max(1, Math.min(hz, fps) * 10), work);
            }
        }
    }

    @Test
    void discontinuitiesAndIndependentWindows() {
        SceneInset.Schedule s = new SceneInset.Schedule();
        s.complete(100, 24, 7, true);
        assertTrue(new SceneInset.Schedule().due(100, 24, 7));
        assertFalse(s.due(101, 24, 7));
        assertTrue(s.due(101, 24, 8));
        assertTrue(s.due(101, 45, 7));
        assertTrue(s.due(99, 24, 7));
        s.complete(2_000_000_000L, 24, 7, false);
        assertFalse(s.due(2_000_000_001L, 24, 7));
        s.valid = false;
        assertTrue(s.due(2_000_000_001L, 24, 7));
        assertThrows(IllegalArgumentException.class, () -> SceneInset.perspective(0, 0, 0, 55, 1, .1, 50));
    }
}
