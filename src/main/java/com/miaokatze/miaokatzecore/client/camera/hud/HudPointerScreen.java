// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.camera.hud;

import net.minecraft.client.gui.GuiScreen;

import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.Display;

import com.miaokatze.miaokatzecore.client.camera.CameraOverlay;

/** Transparent first-person controls. Vanilla owns grabbing, key reset and GUI event dispatch. */
public abstract class HudPointerScreen extends GuiScreen {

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
