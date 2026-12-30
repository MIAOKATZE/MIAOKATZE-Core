// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import com.miaokatze.miaokatzecore.client.camera.hud.CameraHud;
import com.miaokatze.miaokatzecore.client.camera.hud.CameraPointerCapture;

/** Raw mouse ownership precedes Forge's event bus, so a captured sequence cannot reach business handlers. */
final class CameraInputState {

    private static final boolean UNIT_WHEEL = CameraInputState.class.getClassLoader()
        .getResource("org/lwjglx/input/Mouse.class") != null;

    private final CameraPointerState pointer = new CameraPointerState();
    private final CameraDragGesture rotation = new CameraDragGesture();
    private CameraOverlay overlay;
    private int navigating;
    private long exclusiveEpoch = Long.MIN_VALUE;
    private int lastX, lastY;
    private boolean cursorSaved, cursorWasGrabbed;
    private boolean hudHidden;
    private boolean windowActive;

    void maintain(Minecraft mc, CameraSession session, CameraFrame frame) {
        boolean activeWindow = CameraSession.windowActive();
        if (windowActive != activeWindow) {
            windowActive = activeWindow;
            if (session.valid(mc)) {
                cancel();
                KeyBinding.unPressAllKeys();
                // A held button carried back into the window cannot start a new navigation or HUD gesture.
                if (Mouse.isCreated()) {
                    for (int button = 0; button < Mouse.getButtonCount(); button++) {
                        if (Mouse.isButtonDown(button)) pointer.suppress(button);
                    }
                }
            }
        }
        if (hudHidden != mc.gameSettings.hideGUI) {
            hudHidden = mc.gameSettings.hideGUI;
            // F1 ends the old gesture; its queued release remains quarantined by the existing router.
            cancel();
        }
        if (session.interactive(mc) && session.settings()
            .input()
            .exclusiveKeyboard()) {
            long epoch = session.owner().epoch;
            if (exclusiveEpoch != epoch) {
                // Presses predating ownership must not remain held after their releases are filtered.
                KeyBinding.unPressAllKeys();
                exclusiveEpoch = epoch;
            }
        } else exclusiveEpoch = Long.MIN_VALUE;
        if (pointer.button() >= 0 && (!session.interactive(mc) || frame == null
            || !session.matches(frame, mc)
            || !pointer.matches(frame.ownerEpoch(), mc.theWorld))) cancel();
        if (session.interactive(mc) && session.settings()
            .input()
            .freeCursor()) {
            if (!cursorSaved) {
                cursorWasGrabbed = Mouse.isGrabbed();
                cursorSaved = true;
            }
            if (Mouse.isGrabbed()) Mouse.setGrabbed(false);
        } else if (!session.valid(mc) || session.settings() == null
            || !session.settings()
                .input()
                .freeCursor()) {
                    // Focus/automatic pause only suspends this owner. Preserve its original cursor restoration state.
                    restoreCursor(mc);
                }
    }

    boolean event(Minecraft mc, CameraSession session, CameraFrame frame, CameraSettings settings) {
        int eventButton = Mouse.getEventButton();
        boolean pressed = Mouse.getEventButtonState();
        int eventX = Mouse.getEventX(), eventY = Mouse.getEventY(), wheel = Mouse.getEventDWheel();
        maintain(mc, session, frame);
        if (pointer.consumeSuppressed(eventButton, pressed)) return true;
        if (WorldCameraHooks.transitioning() && mc.currentScreen == null && mc.inGameHasFocus) {
            // The mixed lens has no orthographic pointer ray. Swallow new gestures and
            // their eventual releases, but still pass a release for a pre-existing press.
            if (eventButton >= 0 && pressed) pointer.suppress(eventButton);
            return eventButton < 0 || pressed;
        }
        if (!session.interactive(mc) || frame == null || settings == null || !session.matches(frame, mc)) return false;
        CameraControls controls = session.controls();
        if (pointer.button() >= 0) {
            int capturedButton = pointer.button();
            // A button held before the capture belongs to vanilla. A suppressed press's release
            // would already have been consumed above. Do not strand a held attack or use key.
            if (eventButton >= 0 && eventButton != capturedButton && !pressed) return false;
            if (eventButton >= 0 && eventButton != capturedButton && pressed) pointer.suppress(eventButton);
            if (overlay != null) {
                int x = guiX(frame, eventX), y = guiY(frame, eventY);
                if (eventButton == capturedButton && !pressed) {
                    CameraOverlay recipient = overlay;
                    pointer.releaseSuppressed(capturedButton);
                    finish();
                    recipient.release(x, y, capturedButton);
                } else if (eventButton < 0 && wheel == 0) overlay.drag(x, y);
                return true;
            }
            if (navigating != 0) {
                if (eventButton < 0) {
                    if (navigating == 2) {
                        if (rotation.move(eventX, eventY))
                            rotate(frame, settings.navigation(), controls, rotation.deltaX(), rotation.deltaY());
                    } else {
                        double dx = -2.0 * (eventX - lastX)
                            * frame.projection()
                                .halfWidth()
                            / frame.displayWidth();
                        double dy = -2.0 * (eventY - lastY)
                            * frame.projection()
                                .halfHeight()
                            / frame.displayHeight();
                        controls.panWorld(
                            dx * frame.basis()
                                .rightX() + dy
                                    * frame.basis()
                                        .upX(),
                            dx * frame.basis()
                                .rightY() + dy
                                    * frame.basis()
                                        .upY(),
                            dx * frame.basis()
                                .rightZ() + dy
                                    * frame.basis()
                                        .upZ());
                    }
                }
            } else CameraHud.pointer(frame, settings, controls, eventX, eventY, eventButton, pressed, wheel);
            lastX = eventX;
            lastY = eventY;
            if (eventButton == capturedButton && !pressed) {
                // A release can carry the last movement even when no standalone motion event was queued.
                if (navigating == 2 && rotation.move(eventX, eventY)
                    && (rotation.deltaX() != 0 || rotation.deltaY() != 0))
                    rotate(frame, settings.navigation(), controls, rotation.deltaX(), rotation.deltaY());
                boolean click = navigating == 2 && rotation.click();
                WorldCameras.Entry clickOwner = session.owner();
                pointer.releaseSuppressed(capturedButton);
                finish();
                if (click && clickOwner.active() && session.interactive(mc))
                    clickOwner.source.rotationClick(capturedButton, eventX, eventY);
            }
            return true;
        }
        // Only an initiating press or wheel can be claimed. World gestures keep their releases.
        if (!mc.gameSettings.hideGUI && (wheel != 0 || eventButton >= 0 && pressed)) {
            CameraOverlay surface = CameraHud.settingsButton(frame, controls, guiX(frame, eventX), guiY(frame, eventY));
            if (surface == null) surface = session.owner().source.overlay();
            if (surface != null) {
                int x = guiX(frame, eventX), y = guiY(frame, eventY);
                if (surface.contains(x, y)) {
                    if (eventButton >= 0 && pressed) {
                        captureSurface(mc, session, frame, surface, eventButton, eventX, eventY);
                    } else surface.scroll(x, y, wheel);
                    return true;
                }
            }
        }
        boolean hit = CameraHud.pointer(frame, settings, controls, eventX, eventY, eventButton, pressed, wheel);
        if (hit) {
            if (eventButton >= 0 && pressed) capture(session, frame, mc, eventButton, 0, eventX, eventY);
            return true;
        }
        if (pressed && eventButton >= 0 && !mc.gameSettings.hideGUI) {
            CameraOverlay surface = session.owner().source.overlay();
            CameraOverlay handle = surface == null ? null : surface.worldGesture(eventButton);
            if (handle != null && handle.contains(guiX(frame, eventX), guiY(frame, eventY))) {
                captureSurface(mc, session, frame, handle, eventButton, eventX, eventY);
                return true;
            }
        }
        IsometricCamera standalone = session.owner().source instanceof IsometricCamera
            ? (IsometricCamera) session.owner().source
            : null;
        if (standalone != null && eventButton >= 0
            && pressed
            && (mc.gameSettings.keyBindAttack.getKeyCode() == eventButton - 100
                || eventButton != 1 && mc.gameSettings.keyBindUseItem.getKeyCode() == eventButton - 100)) {
            standalone.worldPress(mc, eventButton, eventX, eventY);
            return false;
        }
        CameraSettings.Navigation navigation = settings.navigation();
        if (pressed && eventButton >= 0
            && eventButton == navigation.rotateButton()
            && (!navigation.rotateExcludesControl() || !controlDown())
            && (navigation.rotateKey() == 0 || Keyboard.isKeyDown(navigation.rotateKey()))
            && (navigation.yaw() && controls.supports(CameraControl.YAW)
                || navigation.pitch() && controls.supports(CameraControl.PITCH))) {
            capture(session, frame, mc, eventButton, 2, eventX, eventY);
            return true;
        }
        if (eventButton >= 0 && eventButton == navigation.panButton()
            && pressed
            && (!navigation.panExcludesControl() || !controlDown())
            && settings.navigation()
                .pan()
            && controls.supports(CameraControl.PAN)) {
            capture(session, frame, mc, eventButton, 1, eventX, eventY);
            return true;
        }
        if (wheel != 0 && settings.navigation()
            .zoom() && controls.supports(CameraControl.ZOOM) && wheelZoom(navigation.wheelZoom())) {
            double current = frame.scaledWidth() / (2 * frame.projection()
                .halfWidth());
            double target = Math.max(
                settings.navigation()
                    .minScale(),
                Math.min(
                    settings.navigation()
                        .maxScale(),
                    current * CameraWheel.factor(wheel, navigation, UNIT_WHEEL)));
            controls.zoomAt(target / current, frame, eventX, eventY);
            return true;
        }
        if (pressed && eventButton >= 0 && standalone != null) standalone.worldPress(mc, eventButton, eventX, eventY);
        return false;
    }

    private void captureSurface(Minecraft mc, CameraSession session, CameraFrame frame, CameraOverlay surface,
        int button, int x, int y) {
        capture(session, frame, mc, button, 0, x, y);
        if (pointer.button() == button) {
            overlay = surface;
            surface.press(guiX(frame, x), guiY(frame, y), button);
        }
    }

    private static int guiX(CameraFrame frame, int x) {
        return (int) Math.floor(CameraPointerCapture.guiX(x, frame.displayWidth(), frame.scaledWidth()));
    }

    private static int guiY(CameraFrame frame, int y) {
        return (int) Math.floor(CameraPointerCapture.guiY(y, frame.displayHeight(), frame.scaledHeight()));
    }

    private static boolean wheelZoom(CameraSettings.Navigation.WheelZoom policy) {
        switch (policy) {
            case DIRECT:
                return true;
            case DIRECT_EXCEPT_ALT:
                return !Keyboard.isKeyDown(Keyboard.KEY_LMENU) && !Keyboard.isKeyDown(Keyboard.KEY_RMENU);
            default:
                return Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL);
        }
    }

    private static boolean controlDown() {
        return Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL);
    }

    private static void rotate(CameraFrame frame, CameraSettings.Navigation navigation, CameraControls controls, int dx,
        int dy) {
        double sensitivity = navigation.rotationDegreesPerPixel() * frame.scaledWidth() / frame.displayWidth();
        double yaw = navigation.yaw() && controls.supports(CameraControl.YAW) ? dx * sensitivity : 0;
        double pitch = 0;
        if (navigation.pitch() && controls.supports(CameraControl.PITCH)) {
            double current = frame.pose()
                .pitchDegrees();
            pitch = Math.max(navigation.minPitch(), Math.min(navigation.maxPitch(), current - dy * sensitivity))
                - current;
        }
        controls.rotate(yaw, pitch);
    }

    private void capture(CameraSession session, CameraFrame frame, Minecraft mc, int pressedButton, int mode, int x,
        int y) {
        if (!session.interactive(mc)) {
            pointer.suppress(pressedButton);
            return;
        }
        if (!pointer.capture(pressedButton, frame.ownerEpoch(), session.owner().epoch, mc.theWorld)) return;
        navigating = mode;
        if (mode == 2) rotation.begin(
            x,
            y,
            session.settings()
                .navigation()
                .rotationClickThreshold() * frame.displayWidth()
                / frame.scaledWidth());
        lastX = x;
        lastY = y;
    }

    boolean captured() {
        return pointer.captured();
    }

    void cancel() {
        CameraOverlay recipient = overlay;
        pointer.cancel();
        finish();
        CameraHud.cancel();
        if (recipient != null) recipient.cancel();
    }

    private void finish() {
        pointer.finish();
        overlay = null;
        navigating = 0;
    }

    void endTick() {
        // A window-external release may have no LWJGL event. Never reconcile before queued old releases are consumed.
        if (pointer.button() >= 0 && !Mouse.isButtonDown(pointer.button())) cancel();
        pointer.reconcile(Mouse::isButtonDown);
    }

    void restoreCursor(Minecraft mc) {
        if (!cursorSaved) return;
        cursorSaved = false;
        if (cursorWasGrabbed && mc.currentScreen == null
            && mc.inGameHasFocus
            && mc.theWorld != null
            && CameraSession.windowActive()) {
            mc.mouseHelper.grabMouseCursor();
        }
    }
}
