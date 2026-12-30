// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.util.StatCollector;

import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;

import com.miaokatze.miaokatzecore.api.camera.ViewportCoordinates;
import com.miaokatze.miaokatzecore.client.camera.CameraControls;
import com.miaokatze.miaokatzecore.client.camera.CameraFrame;
import com.miaokatze.miaokatzecore.client.camera.CameraOverlay;
import com.miaokatze.miaokatzecore.client.camera.CameraSettings;
import com.miaokatze.miaokatzecore.client.render.GlScope;

/** One shared icon and one release target, even on views that have no permanent camera controls. */
final class CameraSettingsGear implements CameraOverlay {

    private final MinimapBounds minimap = new MinimapBounds();
    private int width, height;
    private ViewportCoordinates map, bounds;
    private long epoch = Long.MIN_VALUE;
    private CameraControls pressed;

    private void layout(CameraFrame frame) {
        ViewportCoordinates next = minimap.sample(frame.scaledWidth(), frame.scaledHeight());
        if (bounds == null || map != next || width != frame.scaledWidth() || height != frame.scaledHeight()) {
            width = frame.scaledWidth();
            height = frame.scaledHeight();
            map = next;
            bounds = CameraHudLayout.settingsBounds(width, height, map);
        }
    }

    CameraOverlay hit(CameraFrame frame, CameraControls controls, int x, int y) {
        if (epoch != frame.ownerEpoch() || width != frame.scaledWidth()
            || height != frame.scaledHeight()
            || !controls.supportsSettings()
            || !contains(x, y)) return null;
        return this;
    }

    @Override
    public boolean contains(int x, int y) {
        return bounds != null && bounds.contains(x, y);
    }

    @Override
    public void press(int x, int y, int button) {
        pressed = button == 0 ? com.miaokatze.miaokatzecore.client.camera.WorldCameraHooks.controls() : null;
    }

    @Override
    public void release(int x, int y, int button) {
        CameraControls target = pressed;
        cancel();
        if (target != null && button == 0 && contains(x, y) && target.supportsSettings()) target.openSettings();
    }

    @Override
    public void cancel() {
        pressed = null;
    }

    void render(CameraFrame frame, CameraSettings.Hud hud, CameraControls controls) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.gameSettings.hideGUI || !controls.supportsSettings()) {
            epoch = Long.MIN_VALUE;
            return;
        }
        layout(frame);
        epoch = frame.ownerEpoch();
        boolean hover = bounds.contains(
            CameraPointerCapture.guiX(Mouse.getX(), mc.displayWidth, width),
            CameraPointerCapture.guiY(Mouse.getY(), mc.displayHeight, height));
        boolean shaders = GLContext.getCapabilities().OpenGL20;
        int program = shaders ? GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM) : 0;
        try (GlScope ignored = new GlScope()) {
            if (shaders) GL20.glUseProgram(0);
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glTranslated(bounds.x(), bounds.y(), 0);
            GL11.glScaled(bounds.width() / 24, bounds.height() / 24, 1);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            int ink = hover ? hud.accentArgb() : hud.textArgb();
            int back = hud.backgroundArgb() | 0xf0000000;
            CameraHud.rect(0, 0, 24, 24, hover ? ink : hud.backgroundArgb());
            CameraHud.rect(1, 1, 22, 22, back);
            // Eight teeth and a hollow centre without relying on the active font's symbol coverage.
            if (pressed != null && hover) GL11.glTranslated(0, 1, 0);
            CameraHud.rect(10, 4, 4, 16, ink);
            CameraHud.rect(4, 10, 16, 4, ink);
            CameraHud.rect(8, 6, 8, 12, ink);
            CameraHud.rect(6, 8, 12, 8, ink);
            for (int i = 0; i < 4; i++) {
                int x = 5 + (i & 1) * 10, y = 5 + (i >> 1) * 10;
                CameraHud.rect(x + 1, y, 2, 4, ink);
                CameraHud.rect(x, y + 1, 4, 2, ink);
            }
            CameraHud.rect(9, 10, 6, 4, back);
            CameraHud.rect(10, 9, 4, 6, back);
            if (hover) {
                String label = StatCollector.translateToLocal("miaokatzecore.camera.settings");
                int span = mc.fontRenderer.getStringWidth(label);
                CameraHud.rect(-span - 12, 3, span + 10, 18, back);
                GL11.glEnable(GL11.GL_TEXTURE_2D);
                mc.fontRenderer.drawString(label, -span - 7, 8, hud.textArgb());
            }
        } finally {
            if (shaders) GL20.glUseProgram(program);
        }
    }
}
