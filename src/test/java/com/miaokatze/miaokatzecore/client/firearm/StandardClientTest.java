// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.firearm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraftforge.client.model.ModelFormatException;
import net.minecraftforge.client.model.obj.WavefrontObject;

import org.junit.jupiter.api.Test;

import com.miaokatze.miaokatzecore.api.firearm.MiaoGun.Button;

class StandardClientTest {

    @Test
    void canceledReleasesStopBothButtonsWithoutTakingTheOtherHandlersEvent() {
        List<Button> sent = new ArrayList<>();
        StandardButtons input = new StandardButtons(sent::add);
        assertFalse(input.mouse(0, true, true, false));
        assertFalse(input.mouse(1, false, false, false));
        assertFalse(input.mouse(2, true, false, false));
        assertTrue(input.mouse(0, true, false, false));
        assertTrue(input.mouse(1, true, false, false));
        assertTrue(input.aiming());
        assertFalse(input.mouse(0, false, true, false));
        assertFalse(input.mouse(1, false, true, false));
        assertFalse(input.aiming());
        for (int i = 0; i < 12; i++) input.tick();
        assertEquals(Arrays.asList(Button.PRESS, Button.AIM, Button.RELEASE, Button.LOWER), sent);
    }

    @Test
    void switchingAwayAndBackInOneTickRequiresFreshPress() {
        List<Button> sent = new ArrayList<>();
        StandardButtons input = new StandardButtons(sent::add);
        input.mouse(1, true, false, false);
        input.mouse(0, true, false, false);
        input.cancel(true);
        input.cancel(false);
        assertFalse(input.aiming());
        assertFalse(input.mouse(0, false, false, false));
        assertFalse(input.mouse(1, false, false, false));
        for (int i = 0; i < 16; i++) input.tick();
        input.mouse(1, true, false, true);
        input.mouse(1, false, false, false);
        input.mouse(0, true, false, false);
        assertEquals(Arrays.asList(Button.AIM, Button.PRESS, Button.CANCEL, Button.FIT, Button.PRESS), sent);
    }

    @Test
    void aSyntheticHoldRenewsUntilForgeReleasesIt() {
        List<Button> sent = new ArrayList<>();
        StandardButtons input = new StandardButtons(sent::add);
        input.mouse(0, true, false, false);
        input.mouse(1, true, false, false);
        for (int i = 0; i < 8; i++) input.tick();
        input.mouse(0, false, true, false);
        for (int i = 0; i < 4; i++) input.tick();
        input.mouse(1, false, true, false);
        for (int i = 0; i < 8; i++) input.tick();
        assertEquals(
            Arrays
                .asList(Button.PRESS, Button.AIM, Button.KEEP, Button.KEEP, Button.RELEASE, Button.KEEP, Button.LOWER),
            sent);
    }

    private static WavefrontObject obj(String source) {
        return new WavefrontObject("test.obj", new ByteArrayInputStream(source.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void brokenResourcesAreIsolatedAndRetriedOnReload() {
        AtomicInteger reads = new AtomicInteger();
        List<String> failures = new ArrayList<>();
        WavefrontObject repaired = obj("v 0 0 0\nv 1 0 0\nv 0 1 0\nf 1 2 3\n");
        StandardModels models = new StandardModels(path -> {
            if (reads.incrementAndGet() > 4) return repaired;
            switch (path.getResourcePath()) {
                case "gun.obj":
                    throw new ModelFormatException("missing");
                case "grip.obj":
                    return obj("v malformed");
                case "scope.obj":
                    return obj("# no faces");
                default:
                    return repaired;
            }
        }, (path, cause) -> failures.add(path));
        for (int i = 0; i < 100; i++) {
            assertNull(models.get("test:gun.obj"));
            assertNull(models.get("test:grip.obj"));
            assertNull(models.get("test:scope.obj"));
            assertSame(repaired, models.get("test:other.obj"));
        }
        assertEquals(Arrays.asList("test:gun.obj", "test:grip.obj", "test:scope.obj"), failures);
        assertEquals(4, reads.get());
        models.reload();
        assertSame(repaired, models.get("test:gun.obj"));
        assertSame(repaired, models.get("test:grip.obj"));
        assertEquals(6, reads.get());
    }
}
