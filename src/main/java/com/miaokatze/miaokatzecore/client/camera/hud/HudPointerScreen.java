// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.camera.hud;

import net.minecraft.client.gui.GuiScreen;

import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.Display;

import com.miaokatze.miaokatzecore.client.camera.CameraOverlay;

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

    public final void movement(net.minecraft.util.MovementInput movement) {
        if (!walkWithPointer() || !pointerFocused() || mc.currentScreen != this) return;
        net.minecraft.client.settings.GameSettings keys = mc.gameSettings;
        movement.moveForward = held(keys.keyBindForward) - held(keys.keyBindBack);
        movement.moveStrafe = held(keys.keyBindLeft) - held(keys.keyBindRight);
    }

    private static int held(net.minecraft.client.settings.KeyBinding key) {
        int code = key.getKeyCode();
        return code > 0 && code < org.lwjgl.input.Keyboard.KEYBOARD_SIZE && org.lwjgl.input.Keyboard.isKeyDown(code) ? 1
            : 0;
    }

    protected boolean pointerFocused() {
        return Display.isActive();
    }

    @Override
    public void updateScreen() {
        if (captured != null && (!pointerFocused() || mc.currentScreen != this)) cancelGesture();
    }

    @Override
    public void initGui() {
        cancelGesture();
    }

    @Override
    public void onGuiClosed() {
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
