// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.hud;

import java.util.function.Predicate;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.MovementInput;

import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.Display;

import com.miaokatze.miaokatzecore.client.camera.CameraOverlay;
import com.miaokatze.miaokatzecore.client.camera.internal.HudSprintBinding;

/** Transparent first-person controls. Vanilla owns grabbing, key reset and GUI event dispatch. */
public abstract class HudPointerScreen extends GuiScreen {

    private final java.nio.FloatBuffer model = org.lwjgl.BufferUtils.createFloatBuffer(16);
    private final java.nio.FloatBuffer projection = org.lwjgl.BufferUtils.createFloatBuffer(16);
    private final java.nio.IntBuffer viewport = org.lwjgl.BufferUtils.createIntBuffer(16);
    private final java.nio.FloatBuffer near = org.lwjgl.BufferUtils.createFloatBuffer(4);
    private final java.nio.FloatBuffer far = org.lwjgl.BufferUtils.createFloatBuffer(4);

    /** Sample before entering a HUD or model-local transform. Includes view bobbing, dynamic FOV and roll. */
    protected final com.miaokatze.miaokatzecore.api.camera.CameraRay pointerRay(double x, double y, double z) {
        if (mc.currentScreen != this || !pointerFocused()) return null;
        org.lwjgl.opengl.GL11.glGetFloat(org.lwjgl.opengl.GL11.GL_MODELVIEW_MATRIX, model);
        org.lwjgl.opengl.GL11.glGetFloat(org.lwjgl.opengl.GL11.GL_PROJECTION_MATRIX, projection);
        org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL11.GL_VIEWPORT, viewport);
        float px = Mouse.getX() + .5f, py = Mouse.getY() + .5f;
        if (!org.lwjgl.util.glu.GLU.gluUnProject(px, py, 0, model, projection, viewport, near)
            || !org.lwjgl.util.glu.GLU.gluUnProject(px, py, .9f, model, projection, viewport, far)) return null;
        return new com.miaokatze.miaokatzecore.api.camera.CameraRay(
            x + near.get(0),
            y + near.get(1),
            z + near.get(2),
            far.get(0) - near.get(0),
            far.get(1) - near.get(1),
            far.get(2) - near.get(2));
    }

    private CameraOverlay captured;
    private int held = -1;
    private ExtendedKeys extended;

    protected abstract CameraOverlay overlayAt(int x, int y);

    @Override
    public final boolean doesGuiPauseGame() {
        return false;
    }

    protected final void cancelGesture() {
        CameraOverlay old = captured;
        captured = null;
        held = -1;
        if (old != null) old.cancel();
    }

    /** Opt into walking without releasing use, attack or inventory bindings to the world. */
    protected boolean walkWithPointer() {
        return false;
    }

    /** In addition to walkWithPointer, opt into rebound jump, sneak and vanilla sprint controls. */
    protected boolean extendedMovement() {
        return false;
    }

    private void releaseMovement() {
        if (extended != null) {
            extended.release();
            extended = null;
        }
    }

    public final void movement(MovementInput movement) {
        if (!walkWithPointer() || !pointerFocused() || mc.currentScreen != this) {
            releaseMovement();
            return;
        }
        GameSettings keys = mc.gameSettings;
        if (extendedMovement()) {
            if (extended == null) extended = new ExtendedKeys();
            extended.sample(movement, keys, GameSettings::isKeyDown);
            return;
        }
        releaseMovement();
        movement.moveForward = held(keys.keyBindForward) - held(keys.keyBindBack);
        movement.moveStrafe = held(keys.keyBindLeft) - held(keys.keyBindRight);
    }

    /** Only the opt-in HUD path owns these samples; no gameplay press events are synthesized. */
    static final class ExtendedKeys {

        private MovementInput sampled;
        private HudSprintBinding sprint;

        void sample(MovementInput input, GameSettings keys, Predicate<KeyBinding> down) {
            sampled = input;
            input.jump = down.test(keys.keyBindJump);
            input.sneak = down.test(keys.keyBindSneak);
            float speed = input.sneak ? .3f : 1f;
            input.moveForward = speed * axis(down, keys.keyBindForward, keys.keyBindBack);
            input.moveStrafe = speed * axis(down, keys.keyBindLeft, keys.keyBindRight);

            // EntityPlayerSP already owns sprint eligibility and cancellation. Feed only its held binding;
            // setting an entity flag or calling KeyBinding.onTick here would bypass vanilla or create a press.
            KeyBinding binding = keys.keyBindSprint;
            HudSprintBinding target = binding instanceof HudSprintBinding ? (HudSprintBinding) binding : null;
            int code = binding.getKeyCode();
            boolean wanted = target != null && target.miaokatze$isMappedSprint(code) && down.test(binding);
            if (sprint != null && (sprint != target || !wanted)) releaseSprint();
            if (wanted && !binding.getIsKeyPressed() && target.miaokatze$pressSprint(code)) sprint = target;
        }

        void release() {
            if (sampled != null) {
                sampled.moveForward = sampled.moveStrafe = 0;
                sampled.jump = sampled.sneak = false;
                sampled = null;
            }
            releaseSprint();
        }

        private void releaseSprint() {
            if (sprint != null) {
                sprint.miaokatze$releaseSprint();
                sprint = null;
            }
        }

        private static int axis(Predicate<KeyBinding> down, KeyBinding positive, KeyBinding negative) {
            return (down.test(positive) ? 1 : 0) - (down.test(negative) ? 1 : 0);
        }
    }

    private static int held(KeyBinding key) {
        int code = key.getKeyCode();
        return code > 0 && code < org.lwjgl.input.Keyboard.KEYBOARD_SIZE && org.lwjgl.input.Keyboard.isKeyDown(code) ? 1
            : 0;
    }

    protected boolean pointerFocused() {
        return Display.isActive();
    }

    @Override
    public void updateScreen() {
        if (extended != null
            && (!pointerFocused() || mc.currentScreen != this || !walkWithPointer() || !extendedMovement()))
            releaseMovement();
        if (captured != null && (!pointerFocused() || mc.currentScreen != this)) cancelGesture();
    }

    @Override
    public void initGui() {
        cancelGesture();
    }

    @Override
    public void onGuiClosed() {
        releaseMovement();
        cancelGesture();
    }

    @Override
    protected final void mouseClicked(int x, int y, int button) {
        if (mc.currentScreen != this || !pointerFocused() || captured != null && held != button) return;
        cancelGesture();
        captured = overlayAt(x, y);
        held = button;
        if (captured != null) captured.press(x, y, button);
    }

    @Override
    protected final void mouseClickMove(int x, int y, int button, long elapsed) {
        if (!pointerFocused() || mc.currentScreen != this) cancelGesture();
        if (captured != null && held == button) captured.drag(x, y);
    }

    @Override
    protected final void mouseMovedOrUp(int x, int y, int button) {
        if (button != held || captured == null) return;
        if (!pointerFocused() || mc.currentScreen != this) {
            cancelGesture();
            return;
        }
        CameraOverlay target = captured;
        captured = null;
        held = -1;
        target.release(x, y, button);
    }

    @Override
    public void handleMouseInput() {
        if (Mouse.getEventX() < 0 || Mouse.getEventY() < 0
            || Mouse.getEventX() >= mc.displayWidth
            || Mouse.getEventY() >= mc.displayHeight) {
            if (Mouse.getEventButton() == held && !Mouse.getEventButtonState()) cancelGesture();
            return;
        }
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0 || captured != null || mc.currentScreen != this || !pointerFocused()) return;
        int x = Mouse.getEventX() * width / mc.displayWidth;
        int y = height - 1 - Mouse.getEventY() * height / mc.displayHeight;
        CameraOverlay target = overlayAt(x, y);
        if (target != null) target.scroll(x, y, Integer.signum(wheel));
    }
}
