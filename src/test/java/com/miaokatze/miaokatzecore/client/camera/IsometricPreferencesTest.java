// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.miaokatze.miaokatzecore.client.camera.CameraSettings.Automatic;

class IsometricPreferencesTest {

    @TempDir
    File home;

    @Test
    void panAndManualHeightNeverLeakIntoAnotherWorldOrWritePreferences() {
        IsometricPreferences prefs = IsometricPreferences.load(home);
        prefs.following(false);
        prefs.toggleSlice(78);
        prefs.shiftSlice(8);
        assertEquals(
            89,
            prefs.slice()
                .maximumY());
        assertFalse(prefs.follow());
        prefs.flush();
        assertFalse(new File(home, "config").exists());
        prefs.resetSession();
        defaults(prefs);
    }

    @Test
    void settingsRoundTripWithoutSavingTemporaryOverrides() {
        IsometricPreferences prefs = IsometricPreferences.load(home);
        prefs.nextAutomatic();
        prefs.nextAutomatic();
        prefs.toggleFollow();
        prefs.toggleSlice(10);
        prefs.toggleLight();
        assertFalse(
            prefs.slice()
                .lightCompensation());
        prefs.toggleSmooth();
        prefs.nextZoom();
        prefs.nextRotation();
        prefs.nextRotation();
        prefs.following(true);
        prefs.flush();

        IsometricPreferences saved = IsometricPreferences.load(home);
        assertEquals(Automatic.TERRAIN, saved.automatic());
        assertFalse(saved.follow());
        assertFalse(saved.light());
        assertFalse(saved.smooth());
        assertEquals(1.25, saved.zoomSpeed());
        assertEquals(1.5, saved.rotateSpeed());
        assertFalse(
            saved.slice()
                .enabled());
        saved.toggleSlice(29);
        assertFalse(
            saved.slice()
                .lightCompensation());
        saved.defaults();
        defaults(saved);
        saved.flush();
        defaults(IsometricPreferences.load(home));
    }

    @Test
    void manualHeightShowsExactlyTheLabelledLayerAndStaysWithinTheWorld() {
        IsometricPreferences prefs = IsometricPreferences.load(home);
        for (int feet = -12; feet <= 265; feet++) {
            for (int step : new int[] { -8, -1, 0, 1, 8 }) {
                prefs.toggleSlice(feet);
                prefs.shiftSlice(step);
                int top = Math.max(0, Math.min(255, Math.max(0, Math.min(255, feet + 2)) + step));
                assertTrue(
                    prefs.slice()
                        .containsBlockY(top));
                assertFalse(
                    prefs.slice()
                        .containsBlockY(top + 1));
                assertTrue(
                    prefs.slice()
                        .lightCompensation());
                prefs.toggleSlice(feet);
                prefs.shiftSlice(step);
                assertFalse(
                    prefs.slice()
                        .enabled());
            }
        }
    }

    @Test
    void invalidValuesAreIgnoredAndSpeedsCycleBackToNormal() throws IOException {
        Path path = home.toPath()
            .resolve("config/miaokatzecore/isometric.properties");
        Files.createDirectories(path.getParent());
        Files.write(
            path,
            "automatic=invalid\nfollow=?\nlight=?\nsmooth=?\nzoom=NaN\nrotation=-12\n"
                .getBytes(StandardCharsets.UTF_8));
        IsometricPreferences prefs = IsometricPreferences.load(home);
        defaults(prefs);
        for (int i = 0; i < 7; i++) {
            prefs.nextRotation();
            prefs.nextZoom();
            assertEquals(prefs.rotateSpeed(), prefs.zoomSpeed());
            assertTrue(prefs.rotateSpeed() >= .5 && prefs.rotateSpeed() <= 2);
        }
        defaults(prefs);
    }

    private static void defaults(IsometricPreferences prefs) {
        assertEquals(Automatic.TERRAIN_AND_ROOFS, prefs.automatic());
        assertTrue(prefs.follow());
        assertTrue(prefs.light());
        assertTrue(prefs.smooth());
        assertEquals(1, prefs.zoomSpeed());
        assertEquals(1, prefs.rotateSpeed());
        assertFalse(
            prefs.slice()
                .enabled());
    }
}
