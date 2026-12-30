// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import org.apache.logging.log4j.LogManager;

import com.miaokatze.miaokatzecore.api.camera.HeightSlice;
import com.miaokatze.miaokatzecore.api.io.AtomicFilePublisher;
import com.miaokatze.miaokatzecore.client.camera.CameraSettings.Automatic;

/** Only explicit settings are saved. Panning, refocusing and a world-specific cut are temporary. */
final class IsometricPreferences {

    private final Path file;
    private final Properties values = new Properties();
    private boolean dirty, following;
    private HeightSlice manual = HeightSlice.disabled();
    private int rotate, zoom;

    static IsometricPreferences load(File mcDataDir) {
        return new IsometricPreferences(
            mcDataDir.toPath()
                .resolve("config/miaokatzecore/isometric.properties"));
    }

    private IsometricPreferences(Path file) {
        this.file = file;
        if (Files.isRegularFile(file)) try (InputStream in = Files.newInputStream(file)) {
            values.load(in);
        } catch (IOException | IllegalArgumentException e) {
            values.clear();
            LogManager.getLogger("MIAOKATZE-Core")
                .warn("Cannot read isometric view preferences", e);
        }
        rotate = speed("rotation");
        zoom = speed("zoom");
        resetSession();
    }

    private int speed(String key) {
        try {
            int value = Integer.parseInt(values.getProperty(key, "100"));
            if (value >= 50 && value <= 200 && value % 25 == 0) return value;
        } catch (NumberFormatException ignored) {}
        return 100;
    }

    Automatic automatic() {
        String value = values.getProperty("automatic");
        if ("OFF".equals(value)) return Automatic.OFF;
        if ("TERRAIN".equals(value)) return Automatic.TERRAIN;
        return Automatic.TERRAIN_AND_ROOFS;
    }

    boolean follow() {
        return following;
    }

    void following(boolean value) {
        following = value;
    }

    boolean light() {
        return !"false".equals(values.getProperty("light"));
    }

    boolean smooth() {
        return !"false".equals(values.getProperty("smooth"));
    }

    double rotateSpeed() {
        return rotate / 100.0;
    }

    double zoomSpeed() {
        return zoom / 100.0;
    }

    HeightSlice slice() {
        return manual;
    }

    void clearSlice() {
        manual = HeightSlice.disabled();
    }

    void resetSession() {
        following = !"false".equals(values.getProperty("follow"));
        clearSlice();
    }

    void toggleSlice(int feetY) {
        if (manual.enabled()) clearSlice();
        else ceiling(feetY + 2);
    }

    void shiftSlice(int steps) {
        if (manual.enabled()) ceiling(manual.maximumY() - 1 + steps);
    }

    // The label names the last visible layer. HeightSlice takes the first hidden one.
    private void ceiling(int top) {
        manual = HeightSlice.below(Math.max(0, Math.min(255, top)) + 1, 1)
            .withLightCompensation(light());
    }

    void nextAutomatic() {
        Automatic[] modes = Automatic.values();
        put("automatic", modes[(automatic().ordinal() + 1) % modes.length].name());
    }

    void toggleFollow() {
        following = !following;
        put("follow", following);
    }

    void toggleLight() {
        put("light", !light());
        if (manual.enabled()) manual = manual.withLightCompensation(light());
    }

    void toggleSmooth() {
        put("smooth", !smooth());
    }

    void nextRotation() {
        rotate = rotate == 200 ? 50 : rotate + 25;
        put("rotation", rotate);
    }

    void nextZoom() {
        zoom = zoom == 200 ? 50 : zoom + 25;
        put("zoom", zoom);
    }

    void defaults() {
        values.clear();
        rotate = zoom = 100;
        dirty = true;
        resetSession();
    }

    private void put(String key, Object value) {
        values.setProperty(key, value.toString());
        dirty = true;
    }

    void flush() {
        if (!dirty) return;
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            values.store(out, "Local isometric camera");
            Files.createDirectories(file.getParent());
            AtomicFilePublisher.publishAtomic(file, out.toByteArray());
            dirty = false;
        } catch (IOException e) {
            LogManager.getLogger("MIAOKATZE-Core")
                .warn("Cannot save isometric view preferences", e);
        }
    }
}
