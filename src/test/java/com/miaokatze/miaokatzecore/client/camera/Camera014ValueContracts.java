// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import com.miaokatze.miaokatzecore.api.camera.CameraBasis;
import com.miaokatze.miaokatzecore.api.camera.CameraPose;
import com.miaokatze.miaokatzecore.api.camera.CameraRay;
import com.miaokatze.miaokatzecore.api.camera.HeightSlice;
import com.miaokatze.miaokatzecore.api.camera.OrthographicProjection;

/** Pure JVM contracts for immutable settings, legacy defaults, controls and published value snapshots. */
public final class Camera014ValueContracts {

    private Camera014ValueContracts() {}

    public static void main(String[] args) {
        settings();
        wheel();
        frame();
        System.out.println("Camera014ValueContracts: PASS (settings bridge, builders, controls, frame values)");
    }

    private static void wheel() {
        CameraSettings.Navigation legacy = CameraSettings.Navigation.builder()
            .build();
        check(legacy.minScale() == .4 && legacy.maxScale() == 128, "default zoom extends five times farther out");
        check(Math.abs(CameraWheel.factor(120, legacy, true) - 1.1) < 1e-12, "legacy wheel retains 120-unit notch");
        check(
            Math.abs(CameraWheel.factor(1, legacy, true) - Math.pow(1.1, 1 / 120.0)) < 1e-12,
            "legacy unit behavior does not silently change");
        check(CameraWheel.factor(12000, legacy, true) > 100, "legacy wheel retains unbounded event response");
        CameraSettings.Navigation fast = CameraSettings.Navigation.builder()
            .wheelSensitivity(50)
            .wheelDeltaUnit(CameraSettings.Navigation.WheelDeltaUnit.AUTO)
            .wheelZoomLimit(1.5)
            .panExcludesControl(true)
            .rotateExcludesControl(true)
            .build();
        check(legacy.rotationClickThreshold() == 0, "old navigation retains immediate dragging");
        check(
            CameraSettings.Navigation.builder()
                .rotationClickThreshold(4)
                .build()
                .rotationClickThreshold() == 4,
            "click and drag discrimination is opt-in");
        expect(
            () -> CameraSettings.Navigation.builder()
                .rotationClickThreshold(-1));
        expect(
            () -> CameraSettings.Navigation.builder()
                .rotationClickThreshold(Double.NaN));
        double factor = CameraWheel.factor(1, fast, true);
        check(Math.abs(factor - 1.5) < 1e-12, "lwjgl3ify raw-one notch has controlled visible response");
        check(
            factor - 1 >= 50 * (CameraWheel.factor(1, legacy, true) - 1),
            "actual raw-one delta response increases by at least fifty times");
        check(
            Math.abs(CameraWheel.factor(-1, fast, true) * factor - 1) < 1e-12,
            "equal opposite wheel events restore scale");
        check(
            Math.abs(CameraWheel.factor(120, fast, false) - factor) < 1e-12,
            "classic and lwjgl3ify notches have the same opt-in response");
        check(Math.abs(CameraWheel.factor(0, fast, true) - 1) < 1e-12, "zero delta has no effect");
        check(
            fast.panExcludesControl() && fast.rotateExcludesControl(),
            "consumer Ctrl gestures can bypass navigation");
        expect(
            () -> CameraSettings.Navigation.builder()
                .wheelSensitivity(0));
        expect(
            () -> CameraSettings.Navigation.builder()
                .wheelZoomLimit(1));
    }

    private static void settings() {
        check(
            !CameraSettings.Render.builder()
                .build()
                .renderPlayerBody(),
            "legacy render keeps vanilla body policy");
        check(
            CameraSettings.Render.builder()
                .renderPlayerBody(true)
                .build()
                .renderPlayerBody(),
            "local body is opt-in");
        WorldCameras.Options old = new WorldCameras.Options(
            true,
            false,
            true,
            false,
            true,
            false,
            WorldCameras.MovementPolicy.HORIZONTAL,
            true);
        CameraSettings legacy = CameraSettings.legacy(old, WorldCameras.GuiPolicy.RELEASE);
        check(
            !legacy.render()
                .renderPlayerBody(),
            "Options bridge does not opt old consumers into body rendering");
        check(
            legacy.render()
                .hideHand()
                && !legacy.render()
                    .disableFog()
                && legacy.render()
                    .disableCull()
                && !legacy.render()
                    .disableVanillaFrustum(),
            "legacy render bridge");
        check(
            legacy.input()
                .consumeHotbarScroll()
                && !legacy.input()
                    .blockDebugReloads()
                && legacy.input()
                    .movement() == WorldCameras.MovementPolicy.HORIZONTAL
                && legacy.input()
                    .freeCursor(),
            "legacy input bridge");
        check(legacy.guiPolicy() == WorldCameras.GuiPolicy.RELEASE, "legacy GUI bridge");
        check(
            !legacy.input()
                .exclusiveKeyboard()
                && !legacy.hud()
                    .sliceBarVisible()
                && legacy.navigation()
                    .panButton() == 2
                && legacy.navigation()
                    .rotateButton() == -1
                && legacy.navigation()
                    .wheelZoom() == CameraSettings.Navigation.WheelZoom.CTRL,
            "legacy keyboard and mouse defaults unchanged");
        CameraSettings.Navigation modern = CameraSettings.Navigation.builder()
            .panButton(1)
            .rotateDrag(0, 19)
            .wheelZoom(CameraSettings.Navigation.WheelZoom.DIRECT_EXCEPT_ALT)
            .build();
        check(
            modern.panButton() == 1 && modern.rotateButton() == 0
                && modern.rotateKey() == 19
                && modern.wheelZoom() == CameraSettings.Navigation.WheelZoom.DIRECT_EXCEPT_ALT,
            "opt-in gestures configured independently of enabled controls");
        check(
            CameraSettings.Input.builder()
                .exclusiveKeyboard(true)
                .build()
                .exclusiveKeyboard(),
            "raw keyboard isolation explicitly enabled");
        check(
            legacy.hud()
                .crosshair() == CameraSettings.Hud.Crosshair.KEEP
                && !legacy.hud()
                    .panelVisible()
                && !legacy.navigation()
                    .pan()
                && !legacy.navigation()
                    .zoom()
                && !legacy.slice()
                    .enabled(),
            "legacy sources retain passive HUD and navigation");
        CameraSettings.Hud.Builder hudBuilder = CameraSettings.Hud.builder()
            .panelVisible(true)
            .crosshair(CameraSettings.Hud.Crosshair.HIDDEN)
            .panelPosition(4, 8)
            .panelWidth(190)
            .accentArgb(0xFFABCDEF);
        CameraSettings.Hud hud = hudBuilder.build();
        hudBuilder.panelPosition(40, 80)
            .panelVisible(false);
        check(
            hud.panelX() == 4 && hud.panelY() == 8 && hud.panelVisible() && hud.accentArgb() == 0xFFABCDEF,
            "built HUD snapshot independent of builder");
        HeightSlice slice = HeightSlice.below(70, .25);
        CameraSettings.Builder settingsBuilder = CameraSettings.builder()
            .hud(hud)
            .slice(slice)
            .navigation(
                CameraSettings.Navigation.builder()
                    .pan(true)
                    .yaw(true)
                    .pitch(true)
                    .zoom(true)
                    .reset(true)
                    .pitchRange(5, 85)
                    .scaleRange(3, 64)
                    .basePixelsPerWorldUnit(12)
                    .sliceRange(-64, 320)
                    .build());
        CameraSettings settings = settingsBuilder.build();
        settingsBuilder.slice(HeightSlice.disabled());
        check(
            settings.slice() == slice && settings.hud() == hud
                && settings.navigation()
                    .minScale() == 3
                && settings.navigation()
                    .sliceMinimumY() == -64
                && settings.navigation()
                    .basePixelsPerWorldUnit() == 12,
            "immutable named settings snapshot");
        for (CameraControl control : CameraControl.values())
            check(!CameraControls.NONE.supports(control), "NONE passive");
        CameraControls.NONE.panWorld(1, 2, 3);
        CameraControls.NONE.rotate(90, 5);
        CameraControls.NONE.zoom(1.1);
        CameraControls.NONE.resetView();
        CameraControls.NONE.requestSlice(slice);
        expect(
            () -> CameraSettings.Navigation.builder()
                .scaleRange(3, 3));
        expect(
            () -> CameraSettings.Navigation.builder()
                .pitchRange(10, 5));
        expect(
            () -> CameraSettings.Navigation.builder()
                .basePixelsPerWorldUnit(Double.NaN));
        expect(
            () -> CameraSettings.Navigation.builder()
                .sliceRange(10, 10));
        expect(
            () -> CameraSettings.Hud.builder()
                .panelWidth(0));
        expect(
            () -> CameraSettings.Navigation.builder()
                .panButton(-2));
        expect(
            () -> CameraSettings.Navigation.builder()
                .rotateDrag(0, 256));
        expect(
            () -> CameraSettings.Navigation.builder()
                .rotationDegreesPerPixel(Double.NaN));
    }

    private static void frame() {
        CameraPose pose = new CameraPose(10, 20, 30, 0, 0);
        OrthographicProjection projection = new OrthographicProjection(20, 10, 100, .05, 500);
        CameraBasis basis = new CameraBasis(pose);
        HeightSlice requested = HeightSlice.below(70, .25), committed = HeightSlice.below(71, .25);
        CameraFrame frame = new CameraFrame(
            "test:owner",
            4,
            pose,
            projection,
            basis,
            800,
            400,
            400,
            200,
            10,
            11,
            12,
            13,
            14,
            requested,
            requested,
            committed,
            SliceState.APPLYING,
            false,
            true,
            "");
        check(
            frame.ownerEpoch() == 4 && frame.transformRevision() == 10
                && frame.geometryRevision() == 11
                && frame.requestedRevision() == 12
                && frame.displayedRevision() == 13
                && frame.committedRevision() == 14
                && frame.sliceRevision() == 13,
            "frame revisions remain separate");
        check(
            frame.basis() == basis && frame.requestedSlice() == requested
                && frame.committedSlice() == committed
                && frame.sliceState() == SliceState.APPLYING
                && !frame.pickReady(),
            "read-only staged slice snapshot");
        CameraRay ray = frame.ray(400, 200);
        check(
            Math.abs(ray.originZ() - 129.95) < 1e-9 && ray.originX() == 10 && ray.directionZ() == -1,
            "frame ray remains a geometric near-plane ray even when pick publication is gated");
        for (Field field : CameraFrame.class.getDeclaredFields()) {
            check(Modifier.isFinal(field.getModifiers()), "published frame fields final");
            check(
                field.getType() != Object.class && !WorldCameras.Source.class.isAssignableFrom(field.getType()),
                "frame contains no world token or Source");
        }
        expect(
            () -> new CameraFrame(
                "test:owner",
                1,
                pose,
                projection,
                new CameraBasis(new CameraPose(11, 20, 30, 0, 0)),
                800,
                400,
                400,
                200,
                1,
                0,
                0,
                0,
                0,
                requested,
                requested,
                committed,
                SliceState.READY,
                true,
                true,
                ""));
    }

    private static void expect(Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Expected IllegalArgumentException");
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
}
